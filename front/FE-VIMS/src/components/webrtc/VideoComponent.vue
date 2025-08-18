<script setup>
import { ref, onMounted, onUnmounted } from 'vue'

const props = defineProps({
  track: {
    type: Object,
    required: true
  },
  participantIdentity: {
    type: String,
    required: true,
    default: 'Unknown'
  },
  isLocal: {
    type: Boolean,
    default: false
  },
  isSpeaking: {
    type: Boolean,
    default: false
  },
  isMainVideo: {
    type: Boolean,
    default: false
  },
  isScreenShare: {
    type: Boolean,
    default: false
  }
})

// ✅ VideoComponent unmount 감지를 위한 emit 추가
const emit = defineEmits(['double-click', 'participant-unmounted', 'update-main-video'])
const videoElement = ref(null)
const isVideoPlaying = ref(false)

onMounted(() => {
  console.log(`🎬 [VideoComponent] ${props.isMainVideo ? 'MAIN' : 'GRID'} Mounted for:`, {
    participant: props.participantIdentity,
    isMainVideo: props.isMainVideo,
    isScreenShare: props.isScreenShare,
    hasTrack: !!props.track
  })
  attachTrack()
})

onUnmounted(() => {
  console.log('🔄 [VideoComponent] Unmounting for:', props.participantIdentity)

  // ✅ 호스트 나가기 감지를 위한 unmount 이벤트 발생
  if (!props.isLocal) {
    emit('participant-unmounted', props.participantIdentity)
  }

  detachTrack()
})

function attachTrack() {
  if (!videoElement.value) {
    console.warn('⚠️ [VideoComponent] Cannot attach track - missing element')
    return
  }

  if (!props.track) {
    console.warn('⚠️ [VideoComponent] No track provided for:', props.participantIdentity, 'isMainVideo:', props.isMainVideo)
    return
  }

  try {
    console.log(`🔧 [VideoComponent] ${props.isMainVideo ? 'MAIN' : 'GRID'} 트랙 연결 시작:`, {
      participant: props.participantIdentity,
      isScreenShare: props.isScreenShare,
      trackKind: props.track.kind,
      trackSource: props.track.source,
      trackSid: props.track.sid,
      isMainVideo: props.isMainVideo
    })
    
    const element = props.track.attach ? props.track.attach() : null

    if (element && videoElement.value) {
      videoElement.value.innerHTML = ''
      videoElement.value.appendChild(element)

      // ✅ 비디오 요소에 직접 스타일 강제 적용 (기존과 동일)
      if (element.tagName === 'VIDEO') {
        element.style.width = '100%'
        element.style.height = '100%'
        element.style.borderRadius = '8px'
        element.style.backgroundColor = '#1a1a1a'

        if (!props.isMainVideo) {
          // ✅ 그리드 비디오: contain으로 전체 모습 완전 표시
          element.style.objectFit = 'contain'
          element.style.objectPosition = 'center center'
          console.log('🔧 [VideoComponent] Applied CONTAIN (center) for grid:', props.participantIdentity)
        } else {
          // ✅ 메인 비디오: contain으로 변경하여 전체 모습 표시
          element.style.objectFit = 'contain'
          element.style.objectPosition = 'center center'
          console.log('🔧 [VideoComponent] Applied CONTAIN (center) for main:', props.participantIdentity)
        }
      }

      element.addEventListener('loadeddata', () => {
        isVideoPlaying.value = true
        console.log(`✅ [VideoComponent] ${props.isMainVideo ? 'MAIN' : 'GRID'} Video loaded:`, {
          participant: props.participantIdentity,
          trackSid: props.track?.sid,
          trackSource: props.track?.source,
          isScreenShare: props.isScreenShare
        })

        // ✅ 로드 후에도 다시 한번 강제 적용
        if (element.tagName === 'VIDEO') {
          setTimeout(() => {
            element.style.objectFit = 'contain'
            element.style.objectPosition = 'center center'
          }, 100)
        }
      })

      console.log('✅ [VideoComponent] Track attached for:', props.participantIdentity)
    }
  } catch (error) {
    console.error('❌ [VideoComponent] Error attaching track:', error)
  }
}

function detachTrack() {
  if (!props.track || !videoElement.value) return

  try {
    if (props.track.detach) {
      props.track.detach()
    }

    if (videoElement.value) {
      videoElement.value.innerHTML = ''
    }

    isVideoPlaying.value = false
    console.log('✅ [VideoComponent] Track detached for:', props.participantIdentity)
  } catch (error) {
    console.error('❌ [VideoComponent] Error detaching track:', error)
  }
}

function handleDoubleClick() {
  console.log('🖱️ [VideoComponent] Double click on video:', {
    participant: props.participantIdentity,
    isLocal: props.isLocal,
    isScreenShare: props.isScreenShare || props.track?.source === 'screen-share',
    isMainVideo: props.isMainVideo
  });

  // ✅ 메인 비디오가 아닌 경우에만 더블클릭 처리
  if (!props.isMainVideo) {
    // ✅ 화면공유와 화상스트림 간의 자유로운 전환 가능
    // ✅ SID 기반 중복 방지로 같은 화면이 두번 표시되지 않음
    emit('update-main-video', props.track, props.participantIdentity, props.isLocal, {
      from: 'grid',
      to: 'main',
      isScreenShare: props.isScreenShare || props.track?.source === 'screen-share'
    });
  }
}
</script>

<template>
  <div
      class="video-component"
      :class="{
        'local': isLocal,
        'speaking': isSpeaking,
        'video-playing': isVideoPlaying,
        'main-video-mode': isMainVideo,
        'screen-share': isScreenShare || track?.source === 'screen-share',
        'local-camera': isLocal && !isScreenShare && track?.source !== 'screen-share',
        'local-screen-share': isLocal && (isScreenShare || track?.source === 'screen-share'),
        'remote-camera': !isLocal && !isScreenShare && track?.source !== 'screen-share',
        'remote-screen-share': !isLocal && (isScreenShare || track?.source === 'screen-share')

      }"
      @dblclick="handleDoubleClick"
  >
    <div ref="videoElement" class="video-container"></div>

    <div class="participant-info">
      <span class="participant-name">
        {{ participantIdentity }}{{ isLocal ? ' (나)' : '' }}
      </span>
    </div>

    <div v-if="!isVideoPlaying" class="video-placeholder">
      <div class="placeholder-avatar" :class="{ 'screen-share-placeholder': isScreenShare || track?.source === 'screen-share' }">
        {{ isScreenShare || track?.source === 'screen-share' ? '화면' : participantIdentity.charAt(0) }}
      </div>
      <p class="placeholder-text">
        {{ isScreenShare || track?.source === 'screen-share' ? '화면공유 준비 중...' : '비디오 준비 중...' }}
      </p>
    </div>

    <!-- ✅ 더블클릭 힌트 (메인 비디오가 아닌 경우만) -->
    <div v-if="!isMainVideo" class="double-click-hint">
      <span class="hint-text">더블클릭하여 메인으로 이동</span>
    </div>
  </div>
</template>


<style scoped>
/* ✅ 원격 카메라 구별 스타일 */
.video-component.remote-camera {
  border-color: #6c757d;
  box-shadow: 0 0 10px rgba(108, 117, 125, 0.3);
}

/* ✅ 원격 화면공유 전용 스타일 */
.video-component.remote-screen-share {
  border-color: #667eea;
  box-shadow: 0 0 15px rgba(102, 126, 234, 0.3);
}

.video-component {
  position: relative;
  background-color: #1a1a1a;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  border: 2px solid transparent;
  transition: all 0.3s ease;
  width: 100%;
  height: 100%;
}

.video-component:hover {
  border-color: #0088aa;
}

.video-component:hover .double-click-hint {
  opacity: 1;
}

.video-component.speaking {
  border-color: #06d362;
  box-shadow: 0 0 15px rgba(6, 211, 98, 0.4);
}

.video-component.local {
  border-color: #ffc107;
}

/* ✅ 화면공유 전용 스타일 */
.video-component.screen-share {
  background-color: #000;
  border-color: #667eea;
}

.video-component.screen-share.speaking {
  border-color: #ffc107;
  box-shadow: 0 0 15px rgba(255, 193, 7, 0.4);
}

.video-component.screen-share.main-video-mode {
  padding-bottom: 2px;
  border-color: #28a745;
  box-shadow: 0 0 20px rgba(40, 167, 69, 0.3);
}

/* ✅ 로컬 카메라 구별 스타일 */
.video-component.local-camera {
  border-color: #28a745;
  box-shadow: 0 0 10px rgba(40, 167, 69, 0.3);
}

/* ✅ 로컬 화면공유 전용 스타일 */
.video-component.local-screen-share {
  border-color: #20c997;
  box-shadow: 0 0 15px rgba(32, 201, 151, 0.3);
}

.video-component.local-screen-share.main-video-mode {
  border-color: #17a2b8;
  box-shadow: 0 0 25px rgba(23, 162, 184, 0.4);
}

.video-container {
  width: 100%;
  height: 100%;
  display: flex;
  justify-content: center;
  align-items: center;
  background-color: #1a1a1a;
  padding-top: 1px;

}

/* ✅ 화면공유 비디오 컨테이너 */
.video-component.screen-share .video-container {
  background-color: #000;
}

/* ✅ 모든 비디오 스타일 - 화면 비율 유지 */
.video-container video {
  width: 100% !important;
  height: 100% !important;
  object-fit: contain !important; /* cover → contain으로 변경하여 화면 비율 유지 */
  object-position: center center !important; /* 중앙 기준으로 배치 */
  background-color: transparent !important; /* 검은색 배경 제거 */
  border-radius: 8px !important;
  max-height: 100vh !important; /* 최대 높이를 뷰포트 높이로 설정 */
}

/* ✅ 화면공유 비디오 전용 스타일 */
.video-component.screen-share .video-container video {
  background-color: #000 !important;
}

/* ✅ 참가자 정보 개선 */
.participant-info {
  position: absolute;
  bottom: 8px;
  left: 8px;
  background: rgba(0, 0, 0, 0.8);
  color: white;
  padding: 6px 10px;
  border-radius: 6px;
  font-size: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-weight: bold;
  z-index: 2;
  min-width: 120px;
}

.video-component.screen-share .participant-info {
  background: rgba(102, 126, 234, 0.9);
}

.video-component.local-screen-share .participant-info {
  background: rgba(32, 201, 151, 0.9);
}

.video-component.local-camera .participant-info {
  background: rgba(40, 167, 69, 0.9);
}

.participant-name {
  display: flex;
  align-items: center;
  gap: 4px;
}

.local-screen-icon, .local-camera-icon {
  background: linear-gradient(45deg, #007bff, #28a745);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  font-size: 16px;
}

.remote-screen-icon, .remote-camera-icon {
  color: #6c757d;
  font-size: 16px;
}

.stream-type {
  font-weight: bold;
  margin-left: 4px;
}

.local-screen-text {
  color: #17a2b8;
}

.remote-screen-text {
  color: #667eea;
}

.local-camera-text {
  color: #28a745;
}

.remote-camera-text {
  color: #fff;
}

.speaking-indicator {
  font-size: 10px;
  background-color: #06d362;
  color: white;
  padding: 2px 6px;
  border-radius: 10px;
  animation: pulse 1.5s infinite;
}

/* ✅ 더블클릭 힌트 개선 */
.double-click-hint {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  background-color: rgba(0, 0, 0, 0.9);
  color: white;
  padding: 8px 16px;
  border-radius: 20px;
  font-size: 12px;
  font-weight: bold;
  opacity: 0;
  transition: opacity 0.3s ease;
  pointer-events: none;
  text-align: center;
}

/* ✅ 비디오 플레이스홀더 개선 */
.video-placeholder {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  background-color: #1a1a1a;
  gap: 0;
}

.video-component.screen-share .video-placeholder {
  background-color: #000;
}

.placeholder-avatar {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  background-color: #0088aa;
  color: white;
  display: flex;
  justify-content: center;
  align-items: center;
  font-size: 24px;
  font-weight: bold;
  text-transform: uppercase;
}

.placeholder-avatar.screen-share-placeholder {
  background-color: #667eea;
  font-size: 20px;
}

.placeholder-text {
  color: white;
  font-size: 14px;
  text-align: center;
  margin: 0;
}

/* ✅ 더블클릭 힌트 */
.double-click-hint {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  background: rgba(0, 0, 0, 0.8);
  color: white;
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 11px;
  font-weight: bold;
  text-align: center;
  opacity: 0;
  transition: opacity 0.3s ease;
  z-index: 10;
  pointer-events: none;
  .video-component:hover .double-click-hint {
    opacity: 1;
}

@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.7; }
}

  /* 반응형 디자인 */
  @media (max-width: 768px) {
    .participant-info {
      font-size: 10px;
      padding: 6px 12px;
    }
}

@media (max-width: 480px) {
    height: 50px;
    font-size: 20px;
  }
}
</style>