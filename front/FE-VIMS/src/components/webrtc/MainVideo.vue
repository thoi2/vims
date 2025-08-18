<script setup>
import { computed, watch, onMounted } from 'vue';
import VideoComponent from './VideoComponent.vue';

onMounted(() => {
  console.log('🎬 [MainVideo] Component mounted for:', props.participantIdentity);
});

const props = defineProps({
  track: Object,
  participantIdentity: String,
  isLocal: Boolean,
  isScreenShare: {
    type: Boolean,
    default: false
  },
  activeSpeakers: {
    type: Set,
    default: () => new Set()
  }
});

const emit = defineEmits(['update-main-video']);

const isActiveSpeaker = computed(() => {
  return props.activeSpeakers.has(props.participantIdentity)
});

const hasValidTrack = computed(() => {
  const result = !!(props.track && props.track.sid);
  console.log('🎬 [MainVideo] hasValidTrack computed:', {
    hasTrack: !!props.track,
    hasSid: props.track?.sid,
    result,
    participant: props.participantIdentity
  });
  return result;
});

// 📺 MainVideo props 변화 감지
watch(() => props.track, (newTrack, oldTrack) => {
  console.log('🎬 [MainVideo] Track changed:', {
    participant: props.participantIdentity,
    isScreenShare: props.isScreenShare,
    trackKind: newTrack?.kind,
    trackSource: newTrack?.source,
    trackSid: newTrack?.sid,
    isLocal: props.isLocal,
    oldTrackSid: oldTrack?.sid,
    hasTrack: !!newTrack
  });
}, { immediate: true });

// 📺 모든 props 변화 감지
watch(() => [props.track, props.participantIdentity, props.isScreenShare], ([track, participant, isScreenShare]) => {
  console.log('🎬 [MainVideo] Props update:', {
    hasTrack: !!track,
    participant,
    isScreenShare,
    trackExists: track ? 'YES' : 'NO'
  });
}, { immediate: true });

function handleDoubleClick() {
  console.log('🖱️ [MainVideo] Double click detected on main video - allowing video change');
  // Allow switching even from main video during screen sharing
  emit('update-main-video', null, null, false);
}
</script>

<template>
  <div class="main-video" :class="{ 'speaking': isActiveSpeaker , 'screen-share': isScreenShare}">
    <!-- ✅ VideoComponent 재사용 + isMainVideo: true로 전달 -->
    <VideoComponent
        :key="`main-${participantIdentity}-${track?.sid || 'no-track'}`"
        :track="track"
        :participantIdentity="participantIdentity"
        :isLocal="isLocal"
        :isScreenShare="isScreenShare"
        :isSpeaking="isActiveSpeaker"
        :isMainVideo="true"
        @double-click="handleDoubleClick"
        class="main-video-component"
    />

    <!-- 비디오가 없을 때 플레이스홀더 -->
    <div v-if="!hasValidTrack" class="main-video-placeholder">
      <!-- 🔍 디버깅: track이 없는 이유 확인 -->
      <div style="position: absolute; top: 10px; left: 10px; background: rgba(255,0,0,0.8); color: white; padding: 5px; font-size: 12px; z-index: 1000;">
        DEBUG: NO TRACK - {{ participantIdentity }}
      </div>
      <div class="placeholder-content">
        <div class="placeholder-avatar"><i class="fa-regular fa-camera"></i></div>
        <p>비디오를 준비하는 중...</p>
        <p class="subtitle">참가자: {{ participantIdentity }}</p>
      </div>
    </div>

    <!-- 화면 공유 배지 -->
    <div v-if="isScreenShare" class="screen-share-badge">
      <span class="screen-share-icon"><i class="fa-solid fa-tv"></i></span>
      <span class="screen-share-text">화면 공유</span>
    </div>

    <!-- 발화 중 배지 (메인 비디오 전용) -->
    <div v-else-if="isActiveSpeaker" class="speaking-badge">
      <span class="speaking-icon"><i class="fa-solid fa-microphone"></i></span>
      <span class="speaking-text">발화 중</span>
    </div>
  </div>
</template>

<style scoped>
.main-video {
  width: 100%;
  height: 99%;
  position: relative;
  border-radius: 12px;
  overflow: hidden;
  background-color: #1a1a1a;
  transition: all 0.3s ease;
  padding-bottom: -10px;
}

.main-video.speaking {
  border: 3px solid #ffd700;
  box-shadow: 0 0 20px rgba(255, 215, 0, 0.6);
  background-color: #1a1a1a;
}

.main-video.screen-share {
  background-color: #000;
  border: 3px solid #667eea;
}

.main-video-component {
  width: 100%;
  height: 99%;
}

.main-video-component :deep(.video-container video) {
  object-fit: cover;
}

.main-video-placeholder {
  width: 100%;
  height: 99%;
  display: flex;
  justify-content: center;
  align-items: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 12px;
  color: white;
  padding-top: 10px;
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

.screen-share-main-info {
  position: absolute;
  top: 20px;
  left: 20px;
  background: rgba(102, 126, 234, 0.9);
  color: white;
  padding: 8px 16px;
  border-radius: 20px;
  font-size: 13px;
  font-weight: bold;
  display: flex;
  align-items: center;
  gap: 8px;
  z-index: 5;
}

.info-icon {
  font-size: 16px;
}

.info-text {
  font-size: 12px;
}

/* 화면 공유 배지 */
.screen-share-badge {
  position: absolute;
  top: 20px;
  right: 20px;
  background: rgba(0, 123, 255, 0.95);
  color: white;
  padding: 10px 16px;
  border-radius: 25px;
  font-size: 14px;
  font-weight: bold;
  display: flex;
  align-items: center;
  gap: 6px;
  box-shadow: 0 4px 12px rgba(0, 123, 255, 0.4);
  z-index: 3;
}

.screen-share-icon {
  font-size: 16px;
}

/* 메인 비디오 전용 발화 배지 */
.speaking-badge {
  position: absolute;
  top: 20px;
  right: 20px;
  background: rgba(255, 215, 0, 0.95);
  color: #000;
  padding: 10px 16px;
  border-radius: 25px;
  font-size: 14px;
  font-weight: bold;
  display: flex;
  align-items: center;
  gap: 6px;
  animation: speaking-pulse 1.5s infinite;
  box-shadow: 0 4px 12px rgba(255, 215, 0, 0.4);
  z-index: 3;
}

.speaking-icon {
  font-size: 16px;
}

@keyframes speaking-pulse {
  0% {
    transform: scale(1);
    opacity: 0.9;
  }
  50% {
    transform: scale(1.05);
    opacity: 1;
  }
  100% {
    transform: scale(1);
    opacity: 0.9;
  }
}
</style>