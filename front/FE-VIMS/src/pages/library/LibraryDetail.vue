<template>
  <div class="library-detail-page">
    <NavigationBar />
    <div class="detail-content">
      <!-- 메인 콘텐츠 영역 (영상 + 미리보기) -->
      <div class="main-content">
        <!-- 영상 재생 컴포넌트 -->
        <div class="video-section">
          <PlayList :recordingId="recordingId" @recording-loaded="onRecordingLoaded" />
        </div>
        
        <!-- 날짜와 즐겨찾기 -->
        <div class="video-info">
          <div class="date-section">
            <span class="date">{{ currentDate }}</span>
          </div>
          <div class="favorite-section">
            <button class="favorite-btn" @click="toggleFavorite">
              <!-- <span v-if="isFavorite" class="star filled">★</span>
              <span v-else class="star">☆</span> -->
            </button>
          </div>
        </div>
        
        <!-- 미리보기 컴포넌트 -->
        <div class="preview-section">
          <SummaryPreview :recordingId="Number(recordingId)" />
        </div>
      </div>
      
      <!-- 세로 구분선 -->
      <div class="divider"></div>
      
      <!-- 오른쪽 댓글 영역 -->
      <div class="comment-section">
        <Comment :recordingId="Number(recordingId)" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import NavigationBar from '@/components/main/NavigationBar.vue'
import PlayList from '@/components/recordings/PlayList.vue'
import Comment from '@/components/Comment/Comment.vue'
import SummaryPreview from '@/components/Summary/SummaryPreview.vue'

// Router와 AuthStore 사용
const route = useRoute()
const authStore = useAuthStore()

// URL 파라미터에서 recordingId 가져오기
const recordingId = computed(() => {
  console.log('LibraryDetail - route.params:', route.params)
  console.log('LibraryDetail - route.query:', route.query)
  console.log('LibraryDetail - recordingId:', route.params.recordingId || route.query.recordingId)
  return route.params.recordingId || route.query.recordingId
})

// 녹화 영상 데이터
const recordingData = ref(null)

// 즐겨찾기 상태
const isFavorite = ref(false)

// 녹화 영상 로드 완료 처리
const onRecordingLoaded = (recording) => {
  recordingData.value = recording
  console.log('LibraryDetail - 녹화 영상 데이터 로드됨:', recording)
}

// 날짜 표시 (createdAt 사용)
const currentDate = computed(() => {
  if (!recordingData.value?.createdAt) {
    return '날짜 없음'
  }
  
  const date = new Date(recordingData.value.createdAt)
  return `${date.getFullYear()}.${String(date.getMonth() + 1).padStart(2, '0')}.${String(date.getDate()).padStart(2, '0')}`
})

// 즐겨찾기 토글
const toggleFavorite = () => {
  isFavorite.value = !isFavorite.value
  // TODO: 백엔드 API 호출하여 즐겨찾기 상태 저장
}

// 컴포넌트 마운트 시 인증 확인
onMounted(async () => {
  await authStore.checkAuth(true)
})
</script>

<style>
/* 전역 스타일 - HTML과 body의 기본 여백 제거 */
html, body {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
  height: 100%;
  overflow-x: hidden;
}

*, *::before, *::after {
  box-sizing: border-box;
}
</style>

<style scoped>
.library-detail-page {
  min-height: 100vh;
  background-color: #1a1a1a;
  color: white;
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

.detail-content {
  display: flex;
  gap: 20px;
  padding: 20px;
  width: 100%;
  min-height: calc(100vh - 80px); /* 네비게이션 바 높이 제외한 전체 높이 */
  box-sizing: border-box;
}

/* 메인 콘텐츠 영역 (영상 + 미리보기) */
.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-width: 0; /* flex 아이템이 부모를 넘지 않도록 */
}

.video-section {
  background-color: #2a2a2a;
  border-radius: 8px;
  overflow: hidden;
  width: 100%;
  flex: 3; /* 영상 영역을 더욱 크게 */
}

.video-info {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 15px;
  background-color: transparent;
  border-radius: 8px;
  height: 50px;
  margin-top: 10px;
  width: 100%;
}

.date-section {
  flex: 1;
  display: flex;
  justify-content: flex-start;
  align-items: center;
}

.favorite-section {
  flex: 0;
  display: flex;
  justify-content: flex-end;
  align-items: center;
}

.date {
  font-size: 24px;
  color: white;
  font-weight: 500;
}

.favorite-btn {
  background: none;
  border: none;
  cursor: pointer;
  padding: 8px;
  border-radius: 50%;
  transition: background-color 0.2s;
}

.favorite-btn:hover {
  background-color: rgba(255, 255, 255, 0.1);
}

.star {
  font-size: 20px;
  color: white;
}

.star.filled {
  color: #ffd700;
}

.preview-section {
  flex: 0.5; /* 미리보기 영역을 더욱 작게 */
  min-height: 120px;
  max-height: 200px;
  width: 100%;
}

/* 세로 구분선 */
.divider {
  width: 1px; /* 구분선의 너비 */
  background-color: #333; /* 구분선의 색상 */
  margin: 0 20px; /* 구분선 주변 여백 */
}

/* 오른쪽 댓글 영역 */
.comment-section {
  width: 400px;
  min-width: 350px;
  max-width: 450px;
  border-radius: 8px;
  max-height: calc(100vh - 120px);
  overflow-y: auto;
}

/* 반응형 디자인 */
@media (max-width: 1200px) {
  .comment-section {
    width: 300px;
    min-width: 250px;
  }
}

@media (max-width: 768px) {
  .detail-content {
    flex-direction: column;
    padding: 10px;
  }
  
  .video-section {
    flex: 2; /* 모바일에서도 영상을 크게 */
  }
  
  .preview-section {
  flex: 0 0 auto;      /* 내용 높이만큼 알아서 늘어나게 */
  min-height: 120px;
  width: 100%;
  }
  
  .comment-section {
    width: 100%;
    max-width: none;
    max-height: 350px; /* 댓글 영역 최대 높이 설정 */
  }
  
  .video-info {
    padding: 0 15px;
  }
}
</style>