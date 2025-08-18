<template>
  <div class="playlist-container">
    <!-- 로딩 상태 -->
    <div v-if="loading" class="loading-container">
      <div class="loading-spinner"></div>
      <p>영상을 불러오는 중...</p>
    </div>

    <!-- 에러 상태 -->
    <div v-else-if="error" class="error-container">
      <p class="error-message">{{ error }}</p>
      <button @click="fetchRecording" class="retry-btn">다시 시도</button>
    </div>

    <!-- 비디오 재생 영역 -->
    <div v-else-if="recording" class="video-section">
      <!-- 비디오 플레이어 -->
      <div class="video-player-container">
        <video 
          ref="videoPlayer"
          :src="recording.filePath" 
          controls
          class="video-player"
          @loadedmetadata="onVideoLoaded"
          @error="onVideoError"
        ></video>
      </div>
    </div>

    <!-- 빈 상태 -->
    <div v-else class="empty-container">
      <div class="empty-icon"><i class="fa-regular fa-camera"></i></div>
      <p>영상을 선택해주세요.</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useAuthStore } from '@/stores/auth'

// Props 정의
const props = defineProps({
  recordingId: {
    type: [String, Number],
    default: null
  }
})

// Emits 정의
const emit = defineEmits(['recording-loaded'])

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// 상태 관리
const authStore = useAuthStore()
const recording = ref(null)
const loading = ref(false)
const error = ref('')
const videoPlayer = ref(null)

// 녹화 영상 상세 정보 가져오기
const fetchRecording = async () => {
  if (!props.recordingId) {
    error.value = '영상 ID가 없습니다.'
    loading.value = false
    return
  }

  try {
    loading.value = true
    error.value = ''

    // 토큰 가져오기
    const tokens = authStore.getTokens()
    if (!tokens.accessToken) {
      throw new Error('인증 토큰이 없습니다.')
    }

    const response = await fetch(`${APPLICATION_SERVER_URL}api/recording/${props.recordingId}`, {
      method: 'GET',
      headers: {
        'Authorization': `Bearer ${tokens.accessToken}`,
        'Content-Type': 'application/json'
      },
      credentials: 'include'
    })

    if (!response.ok) {
      throw new Error(`API 호출 실패: ${response.status}`)
    }

    const data = await response.json()
    // Optional<Recording> 형태 처리: {"present":true,"value":{...}} 같은 경우 대비
    if (data && typeof data === 'object' && 'value' in data) {
      recording.value = data.value
    } else if (data && typeof data === 'object' && 'recording' in data) {
      recording.value = data.recording
    } else {
      recording.value = data || null
    }
    console.log('녹화 영상 상세 정보:', recording.value)
    
    // 부모 컴포넌트에 recording 데이터 전달
    if (recording.value) {
      emit('recording-loaded', recording.value)
    }

  } catch (err) {
    console.error('녹화 영상 상세 정보 가져오기 실패:', err)
    error.value = '녹화 영상 정보를 가져오는데 실패했습니다: ' + err.message
  } finally {
    loading.value = false
  }
}

// 비디오 로드 완료 처리
const onVideoLoaded = (event) => {
  console.log('비디오 로드 완료')
}

// 비디오 로드 에러 처리
const onVideoError = (event) => {
  console.error('🔍 [PlayList] 비디오 로드 실패:', event)
  console.error('🔍 [PlayList] 비디오 src:', recording.value?.filePath)
  console.error('🔍 [PlayList] 에러 코드:', event.target.error?.code)
  console.error('🔍 [PlayList] 에러 메시지:', event.target.error?.message)
  error.value = '비디오를 로드할 수 없습니다. S3 링크를 확인해주세요.'
}

// recordingId가 변경될 때마다 데이터 다시 로드
watch(() => props.recordingId, (newId) => {
  if (newId) {
    fetchRecording()
  } else {
    recording.value = null
  }
}, { immediate: true })

// 컴포넌트 마운트 시 데이터 로드
onMounted(async () => {
  if (props.recordingId) {
    await fetchRecording()
  }
})
</script>

<style scoped>
.playlist-container {
  background-color: #2a2a2a;
  border-radius: 12px;
  color: white;
  padding: 20px;
  overflow: hidden;
}

.loading-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 60px 20px;
}

.loading-spinner {
  width: 50px;
  height: 50px;
  border: 4px solid #333;
  border-top: 4px solid #667eea;
  border-radius: 50%;
  animation: spin 1s linear infinite;
  margin-bottom: 20px;
}

@keyframes spin {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

.error-container {
  text-align: center;
  padding: 40px 20px;
}

.error-message {
  color: #ff6b6b;
  font-size: 1.1rem;
  margin-bottom: 20px;
}

.retry-btn {
  background: #667eea;
  color: white;
  border: none;
  padding: 12px 24px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 1rem;
  transition: background-color 0.3s;
}

.retry-btn:hover {
  background: #5a6fd8;
}

.empty-container {
  text-align: center;
  padding: 60px 20px;
}

.empty-icon {
  font-size: 4rem;
  margin-bottom: 20px;
  opacity: 0.5;
}

.video-section {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.video-player-container {
  position: relative;
  width: 100%;
  border-radius: 12px;
  overflow: hidden;
  background: #2a2a2a;
  box-shadow: 0 4px 6px rgba(0, 0, 0, 0.3);
}

.video-player {
  width: 100%;
  height: auto;
  max-height: 400px;
  object-fit: cover;
  border-radius: 12px;
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .playlist-container {
    padding: 15px;
  }
  
  .video-player {
    max-height: 300px;
  }
}
</style>
