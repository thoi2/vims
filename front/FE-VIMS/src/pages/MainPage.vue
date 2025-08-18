<template>
  <div class="main-page">
    <div ref="navRef">
      <NavigationBar />
    </div>

    <!-- 흰 세로선 -->
    <div
        class="vertical-divider"
        :style="{ top: navHeight + 'px' }"
    />

    <!-- 로딩 중 표시 -->
    <div v-if="authStore.loading" class="loading-container">
      <div>로딩 중...</div>
    </div>

    <!-- 메인 콘텐츠 -->
    <div v-else-if="authStore.isAuthenticated" class="main-content">
      <!-- 왼쪽 버튼 영역 -->
      <div class="menu-grid">
        <MenuButton
            title="New Meeting"
            subtitle=""
            bgColor="#FF8C12"
            @click="openCreateRoomModal"
        />
        <MenuButton
            title="Join Meeting"
            subtitle=""
            bgColor="#583ED2"
            @click="openJoinMeetingModal"
        />
      </div>

      <!-- 오른쪽 일정 영역 (원래대로 복원) -->
      <div class="schedule-section">
        <h3>{{ formatTodayDate() }}</h3>
        <div v-if="loading" class="loading-text">
          일정을 불러오는 중...
        </div>
        <div v-else-if="todaySchedules.length === 0" class="no-schedule">
          오늘 예정된 일정이 없습니다.
        </div>
        <MeetingCard
            v-for="schedule in todaySchedules"
            :key="`${schedule.course.id}-${schedule.schedule.startDatetime}`"
            :course="schedule.course"
            :schedule="schedule.schedule"
            :courseId="schedule.course.id"
            :courseTitle="schedule.course.title"
            @join="handleJoinMeeting"
        />
      </div>
    </div>

    <!-- CreateRoom Modal (기존 그대로 사용) -->
    <CreateRoom
        v-if="showCreateRoomModal"
        :open="showCreateRoomModal"
        @close="closeCreateRoomModal"
        @room-created="handleRoomCreated"
    />

    <!-- Join Meeting Modal -->
    <JoinMeetingModal
        v-if="showJoinMeetingModal"
        :open="showJoinMeetingModal"
        @close="closeJoinMeetingModal"
    />

    <!-- 알림 토스트 -->
    <div v-if="toast.show" class="toast" :class="toast.type">
      {{ toast.message }}
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUpdated, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import MenuButton from '../components/main/MenuButton.vue'
import MeetingCard from '../components/main/MeetingCard.vue'
import NavigationBar from '../components/main/NavigationBar.vue'
import CreateRoom from './rooms/CreateRoom.vue'
import JoinMeetingModal from './rooms/JoinMeetingModal.vue'

// Router & Store
const router = useRouter()
const authStore = useAuthStore()

// Local reactive data
const navRef = ref(null)
const navHeight = ref(0)
const showCreateRoomModal = ref(false)
const showJoinMeetingModal = ref(false)

// 코스 데이터 관련
const courses = ref([])
const todaySchedules = ref([])
const loading = ref(false)

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// 토스트 알림
const toast = ref({ show: false, message: '', type: 'success' })

// 인증 확인 (AuthStore에서 자동 리다이렉트 처리)
const initializeAuth = async () => {
  // AuthStore에서 인증 확인과 리다이렉트를 모두 처리
  await authStore.checkAuth(true, router)
}

// 백엔드 API에서 내가 수강 중인 코스 목록 가져오기
const fetchMyCourses = async () => {
  if (!authStore.isAuthenticated) return

  loading.value = true
  try {
    const tokens = authStore.getTokens()
    if (!tokens.accessToken) {
      throw new Error('인증 토큰이 없습니다')
    }

    const response = await fetch(`${APPLICATION_SERVER_URL}api/course/me/enrolled`, {
      method: 'GET',
      headers: {
        'Authorization': `Bearer ${tokens.accessToken}`,
        'Content-Type': 'application/json'
      }
    })

    if (!response.ok) {
      throw new Error('API 요청 실패')
    }

    const data = await response.json()
    courses.value = data
    filterTodaySchedules()
  } catch (error) {
    console.error('수강 중인 코스 데이터 가져오기 실패:', error)
    showToast('일정을 불러오는데 실패했습니다', 'error')
  } finally {
    loading.value = false
  }
}

// 오늘 날짜에 해당하는 스케줄만 필터링
const filterTodaySchedules = () => {
  const today = new Date()
  // 로컬 시간대 기준으로 오늘 날짜 계산
  const todayString = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`

  const filtered = []

  courses.value.forEach((course) => {
    if (course.schedules && course.schedules.length > 0) {
      course.schedules.forEach((schedule) => {
        // 시간대 문제 해결: 로컬 시간대 기준으로 날짜 추출
        const scheduleDate = new Date(schedule.startDatetime)
        const scheduleDateString = `${scheduleDate.getFullYear()}-${String(scheduleDate.getMonth() + 1).padStart(2, '0')}-${String(scheduleDate.getDate()).padStart(2, '0')}`

        if (scheduleDateString === todayString) {
          filtered.push({
            course: course,
            schedule: schedule
          })
        }
      })
    }
  })

  // 시작 시간 순으로 정렬
  filtered.sort((a, b) => {
    const timeA = new Date(a.schedule.startDatetime)
    const timeB = new Date(b.schedule.startDatetime)
    return timeA - timeB
  })

  todaySchedules.value = filtered
}

// 오늘 날짜 포맷팅
const formatTodayDate = () => {
  const today = new Date()
  const year = today.getFullYear()
  const month = String(today.getMonth() + 1).padStart(2, '0')
  const day = String(today.getDate()).padStart(2, '0')
  return `${year}.${month}.${day}`
}

// 회의 참여 처리
const handleJoinMeeting = (joinData) => {
  console.log('회의 참여:', joinData)

  // roomCode가 있으면 회의실로 이동
  if (joinData.roomCode) {
    console.log('🎬 [MainPage] MeetingCard에서 회의실 이동:', {
      roomCode: joinData.roomCode,
      courseTitle: joinData.courseTitle
    })

    // RoomEntry 페이지로 이동 (roomCode를 쿼리 파라미터로 전달)
    router.push(`/room?roomcode=${joinData.roomCode}`)

    showToast(`${joinData.courseTitle} 회의에 참여합니다`, 'success')
  } else {
    console.error('❌ [MainPage] roomCode가 없습니다:', joinData)
    showToast('회의실 정보를 찾을 수 없습니다', 'error')
  }
}

// Modal 관리
const openCreateRoomModal = () => {
  showCreateRoomModal.value = true
}

const closeCreateRoomModal = () => {
  showCreateRoomModal.value = false
}

const openJoinMeetingModal = () => {
  showJoinMeetingModal.value = true
}

const closeJoinMeetingModal = () => {
  showJoinMeetingModal.value = false
}

const showComingSoonToast = () => {
  showToast('해당 기능은 준비 중입니다', 'info')
}

// ✅ 수정: 회의실 생성 완료 후 바로 해당 방으로 이동
const handleRoomCreated = (roomData) => {
  console.log('회의실 생성 완료:', roomData)

  // 토스트 메시지 표시 (선택사항)
  showToast(`회의실 "${roomData.room.title}"이 생성되었습니다`, 'success')

  // 모달 닫기
  closeCreateRoomModal()

  // ✅ 바로 생성된 회의실로 호스트 토큰과 함께 이동
  if (roomData.room && roomData.room.roomCode && roomData.token) {
    console.log('🎬 [MainPage] 호스트 토큰으로 VideoRoom 이동:', {
      roomCode: roomData.room.roomCode,
      hasToken: !!roomData.token
    })
    // 호스트 토큰과 함께 VideoRoom으로 바로 이동
    router.push(`/room/${roomData.room.roomCode}?token=${roomData.token}`)
  } else {
    // roomCode나 token이 없는 경우 fallback
    console.error('roomCode 또는 token이 없습니다:', roomData)
    showToast('회의실 정보가 불완전합니다', 'error')
  }
}

// 토스트 메시지 표시
const showToast = (message, type = 'success') => {
  toast.value = { show: true, message, type }
  setTimeout(() => {
    toast.value.show = false
  }, 3000)
}

// Navigation height 계산
const updateNavHeight = () => {
  if (navRef.value) {
    const height = navRef.value.getBoundingClientRect().height
    navHeight.value = height
  }
}

// Lifecycle hooks
onMounted(async () => {
  await initializeAuth()
  if (authStore.isAuthenticated) {
    await fetchMyCourses()
  }
  nextTick(() => {
    updateNavHeight()
  })
})

onUpdated(() => {
  updateNavHeight()
})
</script>


<style scoped>
.main-page {
  min-height: 100vh;
  background-color: #19181b;
  color: white;
  font-family: 'dongle', sans-serif;
  width: 100%;
  overflow-x: hidden; /* 가로 스크롤 방지 */
}

.loading-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #f5f5f5;
  color: #333;
}

.vertical-divider {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  width: 1px;
  height: calc(100vh - 80px);
  background-color: #444;
  z-index: 1;
}

.main-content {
  display: flex;
  padding: 1rem 2rem 2rem;
  gap: 2rem;
  min-height: calc(100vh - 80px);
  box-sizing: border-box;
}

.menu-grid {
  flex: 1;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1rem;
  align-content: start;
  justify-content: center;
  padding: 2rem;
}

.schedule-section {
  flex: 1;
  padding: 2rem;
  max-height: calc(100vh - 200px);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: white #2a2a2a;
}

.schedule-section::-webkit-scrollbar {
  width: 8px;
}

.schedule-section::-webkit-scrollbar-track {
  background: #2a2a2a;
  border-radius: 4px;
}

.schedule-section::-webkit-scrollbar-thumb {
  background: white;
  border-radius: 4px;
}

.schedule-section::-webkit-scrollbar-thumb:hover {
  background: #e0e0e0;
}

.schedule-section h3 {
  font-size: 1.5rem;
  margin-bottom: 1rem;
  color: #fff;
}

.loading-text {
  text-align: center;
  color: #ccc;
  padding: 2rem;
  font-size: 1.1rem;
}

.no-schedule {
  text-align: center;
  color: #999;
  padding: 2rem;
  font-size: 1.1rem;
  background-color: #3a3a3a;
  border-radius: 8px;
  margin-bottom: 1rem;
}

/* 토스트 메시지 */
.toast {
  position: fixed;
  top: 20px;
  right: 20px;
  padding: 12px 24px;
  border-radius: 8px;
  color: white;
  font-weight: bold;
  z-index: 1001;
  animation: slideIn 0.3s ease;
}

.toast.success {
  background-color: #10b981;
}

.toast.error {
  background-color: #ef4444;
}

.toast.info {
  background-color: #3b82f6;
}

@keyframes slideIn {
  from {
    transform: translateX(100%);
    opacity: 0;
  }
  to {
    transform: translateX(0);
    opacity: 1;
  }
}

/* 반응형 디자인 */
@media (max-height: 900px) {
  /* 작은 높이 화면 (노트북) 대응 */
  .main-content {
    padding: 0.5rem 1.5rem 1.5rem;
    gap: 1.5rem;
    min-height: calc(100vh - 70px);
  }

  .menu-grid {
    padding: 1rem;
    gap: 0.8rem;
    justify-content: center;
  }

  .schedule-section {
    padding: 1rem;
    max-height: calc(100vh - 180px);
    overflow-y: auto;
    scrollbar-width: thin;
    scrollbar-color: white #2a2a2a;
  }
}

@media (max-width: 768px) {
  .main-content {
    flex-direction: column;
    padding: 1rem;
    min-height: calc(100vh - 60px);
  }

  .menu-grid {
    grid-template-columns: 1fr 1fr;
    padding: 1rem;
    gap: 0.8rem;
    justify-content: center;
  }

  .schedule-section {
    padding: 1rem;
    max-height: calc(100vh - 160px);
    overflow-y: auto;
    scrollbar-width: thin;
    scrollbar-color: white #2a2a2a;
  }
}

@media (max-width: 480px) {
  .main-content {
    padding: 0.5rem;
    gap: 1rem;
  }

  .menu-grid {
    padding: 0.5rem;
    gap: 0.5rem;
    justify-content: center;
  }

  .schedule-section {
    padding: 0.5rem;
    max-height: calc(100vh - 140px);
    overflow-y: auto;
    scrollbar-width: thin;
    scrollbar-color: white #2a2a2a;
  }

  .toast {
    right: 10px;
    left: 10px;
    top: 10px;
  }
}
</style>
