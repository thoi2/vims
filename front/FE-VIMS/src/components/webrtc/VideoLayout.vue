<script setup>
import { ref, computed, watch } from 'vue';
import { Track } from 'livekit-client';
import MainVideo from './MainVideo.vue';
import VideoGrid from './VideoGrid.vue';
import AudioComponent from './AudioComponent.vue';

const props = defineProps({
  localTrack: Object,
  remoteTracksMap: Map,
  mainVideoTrack: Object,
  mainVideoParticipant: String,
  isMainVideoLocal: Boolean,
  screenShareTrack: Object,
  screenShareParticipant: String,
  participantName: String,
  isChatOpen: Boolean,
  activeSpeakers: Set,
  allVideoTracks: Array,
  room: Object,
  layoutMode: {
    type: String,
    default: 'top-bottom'
  },
  gridPositionOverrides: {
    type: Map,
    default: () => new Map()
  },
  // ✅ 마이크 상태 prop 추가
  isMicEnabled: {
    type: Boolean,
    default: false
  }
});

const emit = defineEmits(['update-main-video', 'activate-microphone']);

const videoTracksForGrid = computed(() => {
  if (!props.allVideoTracks || props.layoutMode === 'main-only') {
    return [];
  }

  return props.allVideoTracks.filter(trackInfo => {
    // ✅ 메인 비디오에 있는 트랙은 그리드에서 제외 (SID 기반 정확한 비교)
    if (props.mainVideoTrack) {
      // SID가 있으면 SID로 비교, 없으면 트랙 객체 자체로 비교
      if (trackInfo.track?.sid && props.mainVideoTrack.sid) {
        if (trackInfo.track.sid === props.mainVideoTrack.sid) {
          console.log('🚫 [VideoLayout] Excluding main video track from grid:', trackInfo.track.sid);
          return false;
        }
      } else if (trackInfo.track === props.mainVideoTrack) {
        console.log('🚫 [VideoLayout] Excluding main video track object from grid');
        return false;
      }
    }
    // ✅ 화면공유와 화상스트림 동시 표시 허용 (같은 참가자라도)
    // ✅ 중복 방지: 같은 트랙 SID는 제외
    const isDuplicate = props.allVideoTracks.some(otherTrack => {
      if (otherTrack === trackInfo) return false;

      // 같은 트랙 SID는 중복
      if (trackInfo.track?.sid && otherTrack.track?.sid && trackInfo.track.sid === otherTrack.track.sid) {
        return true;
      }

      // 같은 트랙 객체는 중복
      if (trackInfo.track === otherTrack.track) {
        return true;
      }

      // 같은 참가자의 화면공유와 카메라는 동시 표시 허용
      if (trackInfo.participantIdentity === otherTrack.participantIdentity) {
        // 화면공유와 카메라는 다른 트랙이므로 동시 표시 가능
        return false;
      }
      return false;
    });
    return !isDuplicate;
  });
});

const isScreenSharing = computed(() => {
  return props.screenShareParticipant !== '';
});

const isMainVideoScreenShare = computed(() => {
  // Check if main video track is the same as screen share track
  const isScreenShareAsMain = props.screenShareTrack && props.mainVideoTrack === props.screenShareTrack;
  
  // Check if main video track has screen share source
  const hasScreenShareSource = props.mainVideoTrack?.source === Track.Source.ScreenShare;
  
  console.log('🔍 [VideoLayout] isMainVideoScreenShare check:', {
    isScreenShareAsMain,
    hasScreenShareSource,
    mainVideoTrack: !!props.mainVideoTrack,
    screenShareTrack: !!props.screenShareTrack,
    screenShareParticipant: props.screenShareParticipant
  });
  
  return isScreenShareAsMain || hasScreenShareSource;
});

// 오디오 트랙 수집 (원격 참가자들의 오디오만)
const audioTracksForPlayback = computed(() => {
  const audioTracks = [];
  
  console.log('🔍 [VideoLayout] Collecting audio tracks from remoteTracksMap:', props.remoteTracksMap.size, 'tracks');
  
  // 원격 참가자들의 오디오 트랙만 구독 (로컬 오디오는 제외)
  props.remoteTracksMap.forEach((trackInfo, trackSid) => {
    if (trackInfo.track && trackInfo.track.kind === 'audio') {
      console.log('👤 [VideoLayout] Found audio track in remoteTracksMap for:', trackInfo.participantIdentity);
      
      // ✅ 오디오 트랙 강제 활성화
      try {
        if (trackInfo.track.mediaStreamTrack) {
          trackInfo.track.mediaStreamTrack.enabled = true;
          console.log('✅ [VideoLayout] Audio track mediaStreamTrack.enabled set to true for:', trackInfo.participantIdentity);
        }
      } catch (error) {
        console.error('❌ [VideoLayout] Failed to enable audio track:', error);
      }
      
      audioTracks.push({
        track: trackInfo.track,
        participantIdentity: trackInfo.participantIdentity,
        key: `remote_audio_${trackSid}`
      });
      console.log('✅ [VideoLayout] Added audio track for:', trackInfo.participantIdentity, 'with SID:', trackSid);
    }
  });
  
  // 추가로 room.remoteParticipants에서도 오디오 트랙 확인
  if (props.room && props.room.remoteParticipants) {
    console.log('🔍 [VideoLayout] Also checking room.remoteParticipants:', props.room.remoteParticipants.size, 'participants');
    
    props.room.remoteParticipants.forEach((participant) => {
      console.log('👤 [VideoLayout] Checking audio tracks for participant:', participant.identity);
      
      const remoteAudioPublications = participant.audioTrackPublications;
      console.log('🔊 [VideoLayout] Participant audio publications:', remoteAudioPublications.size);
      
      remoteAudioPublications.forEach((publication) => {
        console.log('🔊 [VideoLayout] Audio publication details:', {
          sid: publication.sid,
          isSubscribed: publication.isSubscribed,
          hasAudioTrack: !!publication.audioTrack,
          trackState: publication.audioTrack?.state,
          trackKind: publication.audioTrack?.kind,
          participantIdentity: participant.identity
        });
        
        if (publication.isSubscribed && publication.audioTrack) {
          // ✅ 오디오 트랙 강제 활성화
          try {
            if (publication.audioTrack.mediaStreamTrack) {
              publication.audioTrack.mediaStreamTrack.enabled = true;
              console.log('✅ [VideoLayout] Audio track mediaStreamTrack.enabled set to true for:', participant.identity);
            }
          } catch (error) {
            console.error('❌ [VideoLayout] Failed to enable audio track:', error);
          }
          
          // 중복 체크
          const existingTrack = audioTracks.find(at => at.participantIdentity === participant.identity);
          if (!existingTrack) {
            audioTracks.push({
              track: publication.audioTrack,
              participantIdentity: participant.identity,
              key: `remote_audio_${publication.sid}`
            });
            console.log('✅ [VideoLayout] Added audio track from room.remoteParticipants for:', participant.identity, 'with SID:', publication.sid);
          }
        } else {
          console.log('❌ [VideoLayout] Audio track not added for:', participant.identity, {
            isSubscribed: publication.isSubscribed,
            hasAudioTrack: !!publication.audioTrack
          });
          
          // ✅ 구독되지 않은 오디오 트랙이라면 강제로 구독 시도
          if (!publication.isSubscribed && publication.audioTrack) {
            console.log('🔄 [VideoLayout] Attempting to subscribe to audio track for:', participant.identity);
            try {
              publication.subscribe().then(() => {
                console.log('✅ [VideoLayout] Successfully subscribed to audio track for:', participant.identity);
              }).catch((error) => {
                console.error('❌ [VideoLayout] Failed to subscribe to audio track:', error);
              });
            } catch (error) {
              console.error('❌ [VideoLayout] Error attempting to subscribe:', error);
            }
          }
        }
      });
    });
  }
  
  console.log('🔊 [VideoLayout] Total audio tracks collected:', audioTracks.length);
  console.log('🔊 [VideoLayout] Audio tracks details:', audioTracks.map(at => ({
    participant: at.participantIdentity,
    sid: at.track?.sid,
    state: at.track?.state,
    isMuted: at.track?.isMuted,
    mediaStreamTrackEnabled: at.track?.mediaStreamTrack?.enabled
  })));
  
  return audioTracks;
});

// 🔍 MainVideo 렌더링 조건 확인
watch(() => props.mainVideoTrack, (newTrack, oldTrack) => {
  console.log('🎬 [VideoLayout] mainVideoTrack changed:', {
    hasMainTrack: !!newTrack,
    trackSid: newTrack?.sid,
    trackSource: newTrack?.source,
    participant: props.mainVideoParticipant,
    isLocal: props.isMainVideoLocal,
    isScreenShare: isMainVideoScreenShare.value,
    oldTrackSid: oldTrack?.sid
  });
}, { immediate: true });

// 🔍 MainVideo props 전달 확인
watch(() => [props.mainVideoTrack, props.mainVideoParticipant, props.isMainVideoLocal], 
([track, participant, isLocal]) => {
  if (track) {
    console.log('🎬 [VideoLayout] MainVideo props:', {
      track: {
        sid: track.sid,
        source: track.source,
        kind: track.kind
      },
      participant,
      isLocal,
      isScreenShare: isMainVideoScreenShare.value
    });
  }
}, { immediate: true });

function handleUpdateMainVideo(track, participant, isLocal, positionInfo) {
  emit('update-main-video', track, participant, isLocal, positionInfo);
}
</script>

<template>
  <div id="video-layout">
    <!-- ✅ 동적 레이아웃 - 높이 배분 완전 최적화 -->
    <div :class="['layout-container', `layout-${layoutMode}`]">
      <!-- 메인 비디오 영역 -->
      <div class="main-video-container">
        <MainVideo
            v-if="mainVideoTrack"
            :track="mainVideoTrack"
            :participantIdentity="mainVideoParticipant"
            :isLocal="isMainVideoLocal"
            :activeSpeakers="activeSpeakers"
            :isScreenShare="isMainVideoScreenShare"
            @update-main-video="handleUpdateMainVideo"
        />

        <!-- 메인 비디오 플레이스홀더 -->
        <div v-else class="main-video-placeholder">
          <div class="placeholder-content">
            <div class="placeholder-avatar"><i class="fa-regular fa-camera"></i></div>
            <p>비디오를 준비하는 중...</p>
            <p class="subtitle">참가자: {{ participantName }}</p>
          </div>
        </div>
      </div>

      <!-- 비디오 그리드 (main-only 모드에서는 숨김) -->
      <div v-if="layoutMode !== 'main-only'" class="video-grid-container">
        <VideoGrid
            :videoTracks="videoTracksForGrid"
            :activeSpeakers="activeSpeakers || new Set()"
            :room="room"
            :participantName="participantName"
            :remoteTracksMap="remoteTracksMap || new Map()"
            :allVideoTracks="allVideoTracks || []"
            :layoutMode="layoutMode"
            :gridPositionOverrides="gridPositionOverrides"
            @update-main-video="handleUpdateMainVideo"
        />
      </div>
    </div>

    <!-- ✅ 오디오 컴포넌트 추가 -->
    <div class="audio-components">
      <AudioComponent
          v-for="audioTrack in audioTracksForPlayback"
          :key="`audio_${audioTrack.key}_${audioTrack.participantIdentity}`"
          :track="audioTrack.track"
          :participantIdentity="audioTrack.participantIdentity"
      />

      <!-- 🆕 오디오 상태 디버깅 표시 (개발용) -->
      <div v-if="false" class="audio-debug-info">
        <h4>오디오 트랙 정보:</h4>
        <div v-for="audio in audioTracksForPlayback" :key="audio.key" class="audio-debug-item">
          <span>{{ audio.participantIdentity }}: {{ audio.track?.sid || 'No SID' }}</span>
        </div>
        <div>총 오디오 트랙 수: {{ audioTracksForPlayback.length }}</div>
      </div>
    </div>

    <!-- ✅ 추가: 레이아웃 상태 디버깅 (개발용) -->
    <div v-if="false" class="layout-debug-info">
      <h4>레이아웃 디버깅:</h4>
      <div>레이아웃 모드: {{ layoutMode }}</div>
      <div>메인 비디오: {{ mainVideoParticipant || '없음' }}</div>
      <div>화면공유: {{ screenShareParticipant || '없음' }}</div>
      <div>그리드 트랙 수: {{ videoTracksForGrid.length }}</div>
      <div>전체 트랙 수: {{ allVideoTracks?.length || 0 }}</div>
    </div>
  </div>
</template>
<style scoped>
/* 기존 스타일 유지 */
#video-layout {
  flex: 1;
  display: flex;
  flex-direction: column;
  background-color: #1a1a1a;
  height: 100%;
  width: 100%;
  overflow: hidden;
  margin: 1px;
  position: relative;
}

.layout-container {
  flex: 1;
  display: flex;
  padding: 0px;
  height: 100%;
  gap: 0px;
  overflow: hidden;
  padding-bottom: 80px;
  background-color: #1a1a1a;
}

.layout-top-bottom {
  flex-direction: column;
  background-color: #1a1a1a;
  padding-bottom: 0px !important;
  margin-bottom: 75px !important;
}

.layout-bottom-top {
  flex-direction: column-reverse;
  background-color: #1a1a1a;
  margin-top: -5px !important;
}

.layout-left-right {
  flex-direction: row;
  background-color: #1a1a1a;
}

.layout-main-only {
  flex-direction: column;
  background-color: #1a1a1a;
}

.layout-bottom-top .main-video-container {
  flex: 4; /* 4:1 비율로 높이 증가 */
  width: 100%;
  min-height: 400px; /* 최소 높이 증가 */
  position: relative;
  margin-bottom: -85px; /* bottom-top 레이아웃에서 그리드와의 간격 */
  background-color: #1a1a1a;

}

.layout-top-bottom .main-video-container {
  flex: 4; /* 4:1 비율로 높이 증가 */
  width: 100%;
  min-height: 400px; /* 최소 높이 증가 */
  position: relative;
  background-color: #1a1a1a;
}

.layout-left-right .main-video-container {
  flex: 2.2;
  width: auto;
  height: 100%;
  min-height: 100%;
  position: relative;
  background-color: #1a1a1a;
}

.layout-main-only .main-video-container {
  flex: 1;
  width: 100%;
  height: 100%;
  min-height: 100%;
  position: relative;
  background-color: #1a1a1a;
}

.main-video-container {
  border-radius: 0px;
  overflow: hidden;
  background-color: #1a1a1a;
  margin: 0;
  padding: 0;
}

.main-video-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  justify-content: center;
  align-items: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 0px;
  color: white;
}

.placeholder-content {
  text-align: center;
}

.placeholder-avatar {
  width: 80px;
  height: 80px;
  background-color: rgba(255, 255, 255, 0.2);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 32px;
  margin: 0 auto 20px;
}

.subtitle {
  font-size: 14px;
  opacity: 0.8;
  margin-top: 10px;
}

.layout-top-bottom {
  flex: 1.5; /* 3:1 비율을 위해 flex: 1 유지 */
  min-height: 200px; /* 최소 높이 조정 */
  max-height: none;
  width: 100%;
  margin-bottom: 90px; /* control-panel과의 간격 확보 */
  margin-top: 10px; /* 메인 영역과의 간격 추가 */
}

.video-grid-container {
  flex: 1; /* 3:1 비율을 위해 flex: 1 유지 */
  min-height: 200px; /* 최소 높이 조정 */
  max-height: none;
  width: 100%;
  margin-bottom: 100px; /* control-panel과의 간격 확보 */
  margin-top: 0px; /* 메인 영역과의 간격 추가 */
  padding-bottom: 10px;
  background-color: #1a1a1a;
}


.layout-bottom-top {
  flex: 1; /* 3:1 비율을 위해 flex: 1 유지 */
  min-height: 200px; /* 최소 높이 조정 */
  max-height: none;
  width: 100%;
  margin-bottom: 90px; /* control-panel과의 간격 확보 */
  margin-top: 10px; /* 메인 영역과의 간격 추가 */
}


.video-grid-container {
  flex: 1; /* 3:1 비율을 위해 flex: 1 유지 */
  min-height: 160px; /* 최소 높이 조정 */
  max-height: none;
  width: 100%;
  margin-bottom: 90px; /* control-panel과의 간격 확보 */
  margin-top: 10px; /* 메인 영역과의 간격 추가 */
}

.layout-left-right .video-grid-container {
  flex: 1;
  width: auto;
  height: 100%;
  min-height: 100%;
}

.video-grid-container {
  overflow: hidden;
  background-color: #333;
  border-radius: 0px;
  padding: 0px;
  margin: 0px;
  border: none;
  position: relative;
}

/* ✅ 오디오 컴포넌트 스타일 */
.audio-components {
  position: fixed;
  top: 0;
  left: 0;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
  z-index: -1;
  overflow: hidden;
}

.audio-debug-info {
  position: fixed;
  top: 10px;
  right: 10px;
  background: rgba(0, 0, 0, 0.8);
  color: white;
  padding: 10px;
  border-radius: 5px;
  font-size: 12px;
  z-index: 1000;
  max-width: 300px;
}

.audio-debug-item {
  margin: 2px 0;
  font-family: monospace;
}

.layout-debug-info {
  position: fixed;
  top: 120px;
  right: 10px;
  background: rgba(0, 0, 0, 0.8);
  color: white;
  padding: 10px;
  border-radius: 5px;
  font-size: 12px;
  z-index: 1000;
  max-width: 300px;
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .global-mute-indicator {
    top: 15px;
    right: 15px;
    padding: 10px 14px;
  }
  
  .mute-icon {
    font-size: 18px;
  }
  
  .mute-text {
    font-size: 12px;
  }
  
  .mute-subtext {
    font-size: 9px;
  }
  
  .audio-debug-info,
  .layout-debug-info {
    top: 10px;
    right: 5px;
    font-size: 11px;
    max-width: 250px;
  }
}

@media (max-width: 600px) {
  .layout-container {
    padding-bottom: 60px;
  }
  
  .video-grid-container {
    margin-bottom: 70px;
  }
}
</style>
