<template>
  <div class="navigation-bar">
    <!-- 좌측 메뉴 -->
    <div class="nav-left">
      <h2 class="logo" @click="() => router.push('/main')">VIM's</h2>
      
      <div class="nav-item" @click="() => router.push('/calendar')">
        <i class="fa-regular fa-calendar-days"></i>
        <span>캘린더</span>
      </div>

      <div class="nav-item" @click="() => router.push('/library')">
        <i class="fa-solid fa-video"></i>
        <span>라이브러리</span>
      </div>

      <div class="nav-item" @click="() => router.push('/courses')">
        <i class="fa-solid fa-book-open"></i>
        <span>코스</span>
      </div>
    </div>

    <!-- 우측 프로필 / 로그인 -->
    <div class="nav-right">
      <div v-if="isLoggedIn && user" class="user-section">

            
        <!-- [추가] 알람 버튼 -->
        <div class="notification-container" ref="notifRef"> <!-- [추가] -->
          <i 
            class="fa-regular fa-bell notification-icon" 
            @click="toggleNotificationPanel" 
            @mouseenter="handleBellHover" 
            @mouseleave="handleBellLeave"
          ></i>
          <span v-if="hasUnread" class="notif-badge" :title="`${unreadText}개의 미읽음`">
             {{ unreadText }}
          </span>
          <!-- [추가] 알람 패널 -->
          <NotificationDropdown
            :open="showNotificationPanel"  
            :notifications = "items"
            @readOne="onReadOne"
            @readAll="onReadAll"


          />
        </div>
        <!-- [추가] 끝 -->

        <!-- 프로필 아이콘과 드롭다운 -->
        <div ref="dropdownRef" class="profile-dropdown">
          <div 
            @click="toggleDropdown"
            class="profile-avatar"
            @mouseenter="handleAvatarHover"
            @mouseleave="handleAvatarLeave"
          >
            <img 
              v-if="user.profileImageUrl" 
              :src="user.profileImageUrl + cacheBuster" 
              alt="프로필" 
              class="profile-image"
            />
            <span v-else class="profile-initial">
              {{ user.username ? user.username.charAt(0).toUpperCase() : 'U' }}
            </span>
          </div>

          <!-- 드롭다운 메뉴 -->
          <div v-if="showDropdown" class="dropdown-menu">
            <div 
              @click="goToProfile"
              class="dropdown-item"
              @mouseenter="handleItemHover"
              @mouseleave="handleItemLeave"
            >
              <i class="fas fa-user"></i>
              마이페이지
            </div>
            <div 
              @click="handleLogout"
              class="dropdown-item logout-item"
              @mouseenter="handleItemHover"
              @mouseleave="handleItemLeave"
            >
              <i class="fas fa-sign-out-alt"></i>
              로그아웃
            </div>
          </div>
        </div>
        
        <!-- 환영 메시지 -->
        <span class="welcome-message">
          {{ user.username }}님 환영합니다
        </span>
      </div>
      
      <!-- 로그인 버튼 (비로그인 시) -->
      <button v-else @click="() => router.push('/')" class="login-button">
        로그인
      </button>
    </div>
  </div>
</template>

<script setup>
// [추가] 컴포넌트 import
import NotificationDropdown from '@/components/notification/NotificationDropdown.vue'


import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'

// // 알람=============
import { storeToRefs } from 'pinia'                   // ✅ [추가]
import { useNotifStream } from '@/stores/notifStream' // ✅ [추가]

// ✅ API 유틸 (네 코스 조회 코드와 동일한 패턴)
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')
const API_PREFIX   = import.meta.env.VITE_API_PREFIX || '/api'
const apiUrl = (path) => `${API_BASE_URL}${API_PREFIX}${path}`
// ✅ 순서: stream 만들고 → storeToRefs
const stream = useNotifStream()                       // ✅ [추가]
const { items, unreadCount, isConnected } = storeToRefs(stream) // ✅ [추가]
// 알람


// const { items, unreadCount, isConnected } = storeToRefs(stream)
const router = useRouter()
const authStore = useAuthStore()

// Reactive data
const showDropdown = ref(false)
const dropdownRef = ref(null)


//[알람 관련기능 시작]

const showNotificationPanel = ref(false) // 알람 패널 열림 여부
const notifRef = ref(null) // 알람 패널 외부 클릭 감지 ref


const toggleNotificationPanel = () => { showNotificationPanel.value = !showNotificationPanel.value }  // ← 클릭 시 열림
const closeNotificationPanel = () => { showNotificationPanel.value = false }                           // ← 오버레이/닫기 버튼

// [추가] 알림 클릭 시 라우팅/행동 처리

// ✅ 배지 표시용 computed (없어서 경고 났던 부분 해결)
const hasUnread = computed(() => items.value.some(n => !n?.isRead))
const unreadText = computed(() => {
  const c = items.value.filter(n => !n?.isRead).length
  return c > 99 ? '99+' : String(c)
})

/** ✅ 자식으로부터 개별 읽음 완료 통지 */
function onReadOne(id) {
  // 원본 배열에서 id로 찾아 isRead=true (index로 삭제 금지!)
  const i = items.value.findIndex(n => String(n.id) === String(id))
  if (i !== -1) {
    items.value[i] = { ...items.value[i], isRead: true } // 불변 업데이트
  }
}

/** ✅ 자식으로부터 일괄 읽음 완료 통지
 *  - ids: 자식이 실제로 화면에서 처리했던 id 집합 (가장 신뢰)
 *  - cursor: 서버가 사용한 커서(숫자형 id). 서버 규칙 따라 추가 필터링 가능
 */
function onReadAll({ ids = [], cursor = null }) {
  const idSet = new Set(ids.map(x => String(x)))
  items.value = items.value.map(n => {
    if (idSet.has(String(n.id))) return { ...n, isRead: true }
    // (옵션) 서버가 cursor 이하만 처리한다면 아래처럼 추가 조건 적용 가능:
    // if (cursor != null && Number.isFinite(Number(n.id)) && Number(n.id) <= cursor) {
    //   return { ...n, isRead: true }
    // }
    return n
  })
}



//[알람 관련기능 끝]





// Computed properties
const isLoggedIn = computed(() => authStore.isAuthenticated)
const user = computed(() => authStore.user)

// 프로필 이미지 캐시 무효화를 위한 쿼리스트링 키
const cacheBuster = computed(() => (user.value && user.value.updatedAt) ? `?v=${new Date(user.value.updatedAt).getTime()}` : '')

// 드롭다운 외부 클릭 감지
const handleClickOutside = (event) => {
  if (dropdownRef.value && !dropdownRef.value.contains(event.target)) {
    showDropdown.value = false
  }


  // [추가] 알람 패널 외부 클릭 감지
  if (notifRef.value && !notifRef.value.contains(event.target)) {
    showNotificationPanel.value = false
  }
}

// 로그인 상태 확인 (AuthStore 위주로 간소화)
const checkLoginStatus = () => {
  // AuthStore가 관리하지 않는 경우에만 수동으로 복원
  if (!authStore.isAuthenticated) {
    // 조용히 인증 상태만 확인 (리다이렉트 없이)
    authStore.checkAuth(false)
  }
}

// 드롭다운 토글
const toggleDropdown = () => {
  showDropdown.value = !showDropdown.value
}

// 프로필 페이지로 이동
const goToProfile = () => {
  router.push('/profile')
  showDropdown.value = false
}

// 로그아웃 처리
const handleLogout = async () => {
  try {
    // 백엔드 로그아웃 API 호출 (선택사항)
    await fetch(apiUrl('/api/auth/logout'), {
      method: 'POST',
      credentials: 'include',
    })
  } catch (error) {
    console.error('로그아웃 API 호출 오류:', error)
  }

  // AuthStore를 통한 로그아웃
  await authStore.logout()
  
  showDropdown.value = false
  router.push('/')
  console.log('로그아웃되었습니다.')
}

// 호버 이벤트 핸들러들
const handleAvatarHover = (e) => {
  e.target.style.transform = 'scale(1.1)'
}

const handleAvatarLeave = (e) => {
  e.target.style.transform = 'scale(1)'
}

const handleItemHover = (e) => {
  e.target.style.backgroundColor = '#404040'
}

const handleItemLeave = (e) => {
  e.target.style.backgroundColor = 'transparent'
}
// [추가] 알람 아이콘 호버 효과
const handleBellHover = (e) => {
  e.target.style.color = '#FFD700'
}
const handleBellLeave = (e) => {
  e.target.style.color = ''
}
// Lifecycle hooks
onMounted(() => {
  checkLoginStatus()
  document.addEventListener('mousedown', handleClickOutside)
})

onUnmounted(() => {
  document.removeEventListener('mousedown', handleClickOutside)
})
</script>

<style scoped>
.navigation-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0.75rem 2rem;
  background-color: #19181B;
  border-bottom: 1px solid #444;
  color: white;
}

.nav-left {
  display: flex;
  gap: 2rem;
  align-items: center;
}
.notif-badge { width: 10px; min-width: 10px; height: 10px; padding: 0; font-size: 0; }
.logo {
  font-family: 'Oleo Script', cursive;
  color: white;
  font-size: 1.75rem;
  margin: 0;
  cursor: pointer;
  font-weight: normal;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  color: white;
  cursor: pointer;
  padding: 0.25rem;
}

.nav-item i {
  font-size: 1.2rem;
}

.nav-right {
  display: flex;
  align-items: center;
  gap: 1rem;
}

.user-section {
  display: flex;
  align-items: center;
  gap: 1rem;
}

.profile-dropdown {
  position: relative;
}

.profile-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background-color: #4a5568;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  border: none;
  transition: transform 0.2s;
}

.profile-image {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.profile-initial {
  color: white;
  font-size: 16px;
  font-weight: bold;
}

.dropdown-menu {
  position: absolute;
  top: 120%;
  left: 0;
  background-color: #2d2d2d;
  border-radius: 8px;
  padding: 0.5rem;
  min-width: 150px;
  box-shadow: 0 2px 10px rgba(0,0,0,0.3);
  z-index: 1000;
}

.dropdown-item {
  padding: 0.5rem 1rem;
  color: white;
  cursor: pointer;
  transition: background-color 0.2s;
  border-radius: 4px;
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.dropdown-item i {
  font-size: 0.9rem;
}

.logout-item {
  color: #ef4444;
}

.welcome-message {
  color: white;
  font-size: 0.95rem;
  margin-left: 0.5rem;
  margin-right: 0.5rem;
}

.login-button {
  background-color: #3b82f6;
  color: white;
  border: none;
  border-radius: 5px;
  padding: 0.5rem 1rem;
  cursor: pointer;
  transition: background-color 0.2s;
}

.login-button:hover {
  background-color: #2563eb;
}


/* [추가] 알람 스타일 */
.notification-container {
  position: relative;
  margin-right: 16px;
  cursor: pointer;
  display: inline-block;
}
.notification-icon {
  font-size: 20px;
  transition: color 0.2s ease;
}

.notification-panel h4 {
  margin: 0 0 10px;
  color: #fff;
}


.logo, .nav-item, .profile-avatar, .notification-container {
  user-select: none;
  -webkit-user-select: none;
  caret-color: transparent;
}
/* ✅ 숫자 배지 (예: 1, 2, ..., 99+) */
.notif-badge {
  position: absolute;
  top: -4px;
  right: -6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 6px;
  background: #ff3b30;      /* 빨간색 */
  color: #fff;
  border-radius: 9999px;
  font-size: 11px;
  line-height: 18px;
  font-weight: 700;
 box-shadow: 0 0 0 2px #19181B; /* 네비 바 배경색으로 외곽선 */
  pointer-events: none;      /* 아이콘 클릭에 방해 안 되게 */
  z-index: 2;
}
</style>