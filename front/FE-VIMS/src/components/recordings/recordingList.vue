<template>
  <div class="recording-list-container">
    <!-- 로딩 상태 -->
    <div v-if="loading" class="loading-container">
      <div class="loading-spinner"></div>
      <p>영상을 불러오는 중...</p>
    </div>

    <!-- 에러 상태 -->
    <div v-else-if="error" class="error-container">
      <p class="error-message">{{ error }}</p>
      <button @click="fetchRecordings" class="retry-btn">다시 시도</button>
    </div>

    <!-- 빈 상태 -->
    <div v-else-if="recordings.length === 0" class="empty-container">
      <div class="empty-icon">
        <i class="fa-solid fa-video"></i>
      </div>
      <p>아직 녹화된 영상이 없습니다.</p>
    </div>

    <!-- 영상 그리드 -->
    <div v-else class="recordings-grid">
      <div 
        v-for="recording in recordings" 
        :key="getRecordingId(recording) || JSON.stringify(recording)" 
        class="recording-card"
        @click="playVideo(recording)"
      >
        <div class="video-thumbnail">
          <video 
            :src="recording.filePath" 
            preload="metadata"
            @loadedmetadata="onVideoLoaded"
            @error="onVideoError"
            muted
          ></video>
          <div class="play-overlay">
            <span class="play-icon">▶</span>
          </div>
        </div>
        <div class="recording-info">
          <h3 class="recording-date">{{ formatDate(recording.createdAt) }}</h3>
         
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

// Props 정의
const props = defineProps({
  userId: {
    type: [String, Number],
    required: true
  }
})

// Router와 AuthStore 사용
const router = useRouter()
const authStore = useAuthStore()

// 상태 관리
const recordings = ref([])
const loading = ref(true)
const error = ref('')

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// 녹화 영상 목록 가져오기
const fetchRecordings = async () => {
  if (!props.userId) {
    error.value = '사용자 정보를 찾을 수 없습니다.'
    loading.value = false
    return
  }

  try {
    loading.value = true
    error.value = ''

    // 토큰 가져오기
    const tokens = authStore.getTokens()
    console.log('🔍 [fetchRecordings] 사용자 ID:', props.userId)
    console.log('🔍 [fetchRecordings] 토큰 존재 여부:', !!tokens.accessToken)
    
    if (!tokens.accessToken) {
      throw new Error('인증 토큰이 없습니다.')
    }

    const apiUrl = `${APPLICATION_SERVER_URL}api/recording/library/${props.userId}`
    console.log('🔍 [fetchRecordings] API URL:', apiUrl)
    console.log('🔍 [fetchRecordings] 요청 헤더:', {
      'Authorization': `Bearer ${tokens.accessToken}`,
      'Content-Type': 'application/json'
    })

    const response = await fetch(apiUrl, {
      method: 'GET',
      headers: {
        'Authorization': `Bearer ${tokens.accessToken}`,
        'Content-Type': 'application/json'
      },
      credentials: 'include'
    })

    console.log('🔍 [fetchRecordings] 응답 상태:', response.status)
    console.log('🔍 [fetchRecordings] 응답 헤더:', Object.fromEntries(response.headers.entries()))

    if (!response.ok) {
      const errorText = await response.text()
      console.error('🔍 [fetchRecordings] 에러 응답 내용:', errorText)
      throw new Error(`API 호출 실패: ${response.status} - ${errorText}`)
    }

    const data = await response.json()
    recordings.value = data || []
    console.log('녹화 영상 목록:', recordings.value)
    console.log('첫 번째 영상 객체:', recordings.value[0])
    if (recordings.value.length > 0) {
      console.log('첫 번째 영상의 모든 키:', Object.keys(recordings.value[0]))
    }

  } catch (err) {
    console.error('녹화 영상 목록 가져오기 실패:', err)
    error.value = '녹화 영상 목록을 가져오는데 실패했습니다: ' + err.message
  } finally {
    loading.value = false
  }
}

// 비디오 로드 완료 처리
const onVideoLoaded = (event) => {
  const video = event.target
  // 썸네일용으로 첫 프레임 설정
  video.currentTime = 0
}

// 비디오 로드 에러 처리
const onVideoError = (event) => {
  console.error('비디오 로드 실패:', event)
  const video = event.target
  video.style.display = 'none'
}

// ID 안전 추출 헬퍼
const getRecordingId = (rec) => rec?.id ?? rec?.recordingId ?? rec?.recording_id ?? null

// 비디오 재생 - LibraryDetail 페이지로 이동
const playVideo = (recording) => {
  console.log('=== 영상 클릭 이벤트 시작 ===')
  console.log('영상 클릭됨 - 전체 recording 객체:', recording)
  const safeId = getRecordingId(recording)
  console.log('추출된 ID:', safeId)
  console.log('ID 타입:', typeof safeId)
  
  if (!safeId) {
    console.error('ID를 추출할 수 없습니다! 사용 가능한 키들:', Object.keys(recording || {}))
    return
  }
  
  const targetPath = `/library/detail/${safeId}`
  console.log('이동할 경로:', targetPath)
  
  try {
    router.push(targetPath)
    console.log('라우터 이동 성공!')
  } catch (error) {
    console.error('라우터 이동 실패:', error)
  }
}

// 날짜 포맷팅
const formatDate = (dateString) => {
  if (!dateString) return '날짜 없음'
  const date = new Date(dateString)
  return date.toLocaleDateString('ko-KR', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).replace(/\./g, '.').replace(/\s/g, '')
}

// 컴포넌트 마운트 시 데이터 로드
onMounted(async () => {
  await fetchRecordings()
})
</script>

<style scoped>
.recording-list-container {
  min-height: 100vh;
  background-color: #1a1a1a;
  color: white;
  padding: 20px;
  overflow-y: auto;
}

/* 스크롤바 스타일링 */
.recording-list-container::-webkit-scrollbar {
  width: 8px;
}

.recording-list-container::-webkit-scrollbar-track {
  background: #2a2a2a;
  border-radius: 4px;
}

.recording-list-container::-webkit-scrollbar-thumb {
  background: #ffffff;
  border-radius: 4px;
}

.recording-list-container::-webkit-scrollbar-thumb:hover {
  background: #e0e0e0;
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
  color: white;
}

.empty-icon i {
  color: white;
}

.recordings-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 20px;
  padding: 20px 0;
}

.recording-card {
  background: linear-gradient(135deg, #2a2a2a 0%, #1a1a1a 100%);
  border-radius: 12px;
  overflow: hidden;
  box-shadow: 0 4px 6px rgba(0, 0, 0, 0.3);
  transition: transform 0.3s, box-shadow 0.3s;
  cursor: pointer;
  border: 1px solid #333;
  min-height: 300px;
}

.recording-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 25px rgba(0, 0, 0, 0.4);
  border-color: #667eea;
}

.video-thumbnail {
  position: relative;
  width: 100%;
  height: 180px;
  background: #1a1a1a;
  overflow: hidden;
}

.video-thumbnail video {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.play-overlay {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0;
  transition: opacity 0.3s;
}

.recording-card:hover .play-overlay {
  opacity: 1;
}

.play-icon {
  color: white;
  font-size: 2.5rem;
  background: rgba(0, 0, 0, 0.7);
  border-radius: 50%;
  width: 60px;
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.recording-info {
  padding: 20px;
  flex: 1;
  display: flex;
  flex-direction: column;
}

.recording-date {
  margin: 0 0 8px 0;
  font-size: 1.1rem;
  font-weight: 600;
  color: white;
  line-height: 1.3;
}

.recording-controls {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
}

.control-icon {
  font-size: 1.2rem;
  margin-right: 8px;
  opacity: 0.7;
}

.play-btn {
  background: #ff4757;
  color: white;
  border: none;
  border-radius: 50%;
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background-color 0.3s;
}

.play-btn:hover {
  background: #ff3742;
}

.play-arrow {
  font-size: 0.8rem;
}

/* 반응형 디자인 */
@media (max-width: 1200px) {
  .recordings-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}

@media (max-width: 900px) {
  .recordings-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 600px) {
  .recordings-grid {
    grid-template-columns: 1fr;
  }
}
</style>
