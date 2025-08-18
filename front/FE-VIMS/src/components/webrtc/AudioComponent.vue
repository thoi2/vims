<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'

const props = defineProps({
  track: {
    type: Object,
    required: true
  },
  participantIdentity: {
    type: String,
    required: true
  }
})

const audioElement = ref(null)
const audioLevel = ref(0)
const isPlaying = ref(false)

onMounted(() => {
  attachAudioTrack()
})

onUnmounted(() => {
  detachAudioTrack()
})

function attachAudioTrack() {
  if (!props.track || !audioElement.value) {
    console.log('❌ [AudioComponent] Cannot attach audio track:', {
      hasTrack: !!props.track,
      hasAudioElement: !!audioElement.value,
      participantIdentity: props.participantIdentity
    });
    return;
  }

  try {
    console.log('🔊 [AudioComponent] Attaching audio track for:', props.participantIdentity, {
      trackSid: props.track.sid,
      trackState: props.track.state,
      trackKind: props.track.kind,
      isMuted: props.track.isMuted
    });

    // ✅ 오디오 트랙 강제 활성화
    try {
      if (props.track.mediaStreamTrack) {
        props.track.mediaStreamTrack.enabled = true;
        console.log('✅ [AudioComponent] Audio track mediaStreamTrack.enabled set to true for:', props.participantIdentity);
      }
    } catch (error) {
      console.error('❌ [AudioComponent] Failed to enable audio track:', error);
    }

    // LiveKit audio track attach
    const element = props.track.attach();
    if (element) {
      console.log('✅ [AudioComponent] Track attached successfully, element:', element.tagName);
      
      // 기존 오디오 요소 제거
      audioElement.value.innerHTML = '';
      
      // 새 오디오 요소 추가
      audioElement.value.appendChild(element);

      // 오디오 설정 - 자동 재생 방지
      if (element.tagName === 'AUDIO') {
        element.autoplay = false  // 자동 재생 비활성화
        element.muted = false
        element.volume = 1.0
        
        // ✅ 오디오 요소 강제 활성화
        try {
          element.play().then(() => {
            console.log('✅ [AudioComponent] Audio element play() successful for:', props.participantIdentity);
          }).catch((error) => {
            console.log('🔇 [AudioComponent] Audio element play() failed (expected for autoplay policy):', error.message);
          });
        } catch (error) {
          console.log('🔇 [AudioComponent] Audio element play() error:', error.message);
        }
        
        // 오디오 요소 상태 모니터링
        element.addEventListener('loadedmetadata', () => {
          console.log('🔊 [AudioComponent] Audio metadata loaded for:', props.participantIdentity);
        });
        
        element.addEventListener('canplay', () => {
          console.log('🔊 [AudioComponent] Audio can play for:', props.participantIdentity);
        });
        
        element.addEventListener('error', (error) => {
          console.error('❌ [AudioComponent] Audio element error for:', props.participantIdentity, error);
        });
        
        // 사용자 상호작용이 있을 때만 재생 시도
        // 브라우저 정책에 따라 자동 재생이 차단될 수 있음
        console.log('🔇 [AudioComponent] Audio element ready for:', props.participantIdentity);
      }

      // 오디오 레벨 모니터링
      if (props.track.on) {
        props.track.on('audioLevel', (level) => {
          audioLevel.value = level;
          if (level > 0.01) {
            console.log('🔊 [AudioComponent] Audio level for', props.participantIdentity, ':', level);
          }
        });
      }

      isPlaying.value = true
      console.log('✅ [AudioComponent] Audio attached for:', props.participantIdentity);
    } else {
      console.error('❌ [AudioComponent] Failed to attach track - no element returned');
    }
  } catch (error) {
    console.error('❌ [AudioComponent] Error attaching audio:', error);
  }
}

function detachAudioTrack() {
  if (audioElement.value) {
    audioElement.value.innerHTML = ''
  }
  isPlaying.value = false
  audioLevel.value = 0
}

// 오디오 레벨을 백분율로 변환
const audioLevelPercentage = computed(() => {
  return Math.round(audioLevel.value * 100)
})
</script>

<template>
  <div class="audio-component" :class="{ 'playing': isPlaying }">
    <!-- 실제 오디오 요소는 숨기되 재생은 가능하도록 -->
    <div ref="audioElement" style="position: absolute; top: -9999px; left: -9999px; width: 1px; height: 1px; overflow: hidden;"></div>

    <!-- 오디오 시각화 표시 -->
    <div class="audio-visualizer">
      <div class="audio-info">
        <span class="participant-name">🎵 {{ participantIdentity }}</span>
      </div>

      <!-- 오디오 레벨 미터 -->
      <div class="audio-meter">
        <div
            class="audio-level-bar"
            :style="{ width: audioLevelPercentage + '%' }"
            :class="{ 'active': audioLevel > 0.1 }"
        ></div>
      </div>

      <!-- 상태 표시 -->
      <div class="audio-status">
        <span v-if="isPlaying" class="status-icon playing">🔊</span>
        <span v-else class="status-icon muted">🔇</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.audio-component {
  background-color: #2a2a2a;
  border-radius: 8px;
  padding: 10px;
  margin: 5px;
  min-width: 200px;
  border: 2px solid #444;
  transition: border-color 0.3s ease;
}

.audio-component.playing {
  border-color: #28a745;
}

.audio-visualizer {
  display: flex;
  align-items: center;
  gap: 10px;
}

.audio-info {
  flex: 1;
}

.participant-name {
  color: white;
  font-size: 14px;
  font-weight: bold;
}

.audio-meter {
  width: 60px;
  height: 4px;
  background-color: #444;
  border-radius: 2px;
  overflow: hidden;
}

.audio-level-bar {
  height: 100%;
  background: linear-gradient(to right, #4CAF50, #FFC107, #FF5722);
  transition: width 0.1s ease;
}

.audio-level-bar.active {
  animation: pulse-audio 0.5s ease-in-out;
}

.audio-status {
  width: 20px;
  text-align: center;
}

.status-icon {
  font-size: 16px;
}

.status-icon.playing {
  animation: speaker-pulse 2s infinite;
}

@keyframes pulse-audio {
  0% { opacity: 0.7; }
  50% { opacity: 1; }
  100% { opacity: 0.7; }
}

@keyframes speaker-pulse {
  0%, 100% { transform: scale(1); }
  50% { transform: scale(1.1); }
}
</style>
