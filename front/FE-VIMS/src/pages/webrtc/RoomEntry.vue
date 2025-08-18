<template>
  <div class="room-entry-container">
    <!-- 로딩 중 -->
    <div v-if="loading" class="loading-container">
      <div class="loading-spinner"></div>
      <div>회의실 정보를 확인 중...</div>
    </div>

    <!-- 회의실을 찾을 수 없음 -->
    <div v-else-if="!roomInfo" class="error-container">
      <h3><i class="fa-solid fa-magnifying-glass"></i>회의실을 찾을 수 없습니다</h3>
      <p>회의실 코드가 올바르지 않거나 만료되었습니다.</p>
      <button @click="$router.push('/main')" class="btn-primary">홈으로 돌아가기</button>
    </div>

    <!-- ✅ 로그인되지 않은 사용자만 선택 화면 표시 -->
    <div v-else-if="roomInfo.isOpenToEveryone && !authStore.isAuthenticated && !authDecision" class="choice-container">
      <div class="room-info">
        <h3>{{ roomInfo.title }}</h3>
        <p>{{ roomInfo.description || '회의에 참여하세요' }}</p>
        <div class="host-info">
          주최자: {{ roomInfo.hostName }}
        </div>
        <div class="room-details">
          <div class="detail-item">
            <strong>참여 코드:</strong> {{ route.query.roomcode }}
          </div>
          <!--          <div class="detail-item">-->
          <!--            <strong>최대 참여자:</strong> {{ roomInfo.maxParticipants }}명-->
          <!--          </div>-->
        </div>
      </div>

      <div class="auth-choices">
        <h3>참여 방법을 선택하세요</h3>
        <div class="choice-buttons">
          <button @click="chooseLogin" class="btn-login">
            <i class="fa-regular fa-user"></i> 로그인하고 참여
          </button>
          <button @click="chooseGuest" class="btn-guest">
            <i class="fa-solid fa-user-plus"></i> 게스트로 참여
          </button>
        </div>
      </div>
    </div>

    <!-- 게스트 비허용 모드 - 로그인 필수 -->
    <div v-else-if="!roomInfo.isOpenToEveryone && !authStore.isAuthenticated" class="login-required-container">
      <div class="room-info">
        <h3>{{ roomInfo.title }}</h3>
        <p>{{ roomInfo.description || '회의에 참여하세요' }}</p>
        <div class="host-info">
          주최자: {{ roomInfo.hostName }}
        </div>
      </div>

      <div class="login-required">
        <h3><i class="fa-solid fa-lock"></i> 로그인이 필요합니다</h3>
        <p>이 회의실은 회원만 참여할 수 있습니다.</p>
        <button @click="redirectToLogin" class="btn-login">
          로그인하고 참여하기
        </button>
      </div>
    </div>

    <!-- 게스트 이름 입력 (로그인되지 않은 사용자가 게스트 선택한 경우) -->
    <div v-else-if="authDecision === 'guest'" class="guest-form-container">
      <div class="room-info">
        <h3>{{ roomInfo.title }}</h3>
        <p>게스트로 참여합니다</p>
        <div class="host-info">
          주최자: {{ roomInfo.hostName }}
        </div>
      </div>

      <form @submit.prevent="joinAsGuest" class="guest-form">
        <div class="form-group">
          <div class="label-with-counter">
            <label>참가자 이름 *</label>
            <span class="char-counter" :class="{ 'char-limit-warning': guestName.length >= 8, 'char-limit-error': guestName.length >= 10 }">
              {{ guestName.length }}/10
            </span>
          </div>
          <input
              v-model="guestName"
              type="text"
              required
              :disabled="isConnecting"
              placeholder="이름을 입력하세요(10자 이내)"
              maxlength="10"
          />
        </div>

        <div class="button-group">
          <button type="button" @click="goBack" class="btn-back">
            뒤로가기
          </button>
          <button type="submit" :disabled="isConnecting || !guestName.trim()" class="btn-join">
            {{ isConnecting ? '입장 중...' : '회의 참여' }}
          </button>
        </div>
      </form>
    </div>

    <!-- ✅ 로그인된 사용자 자동 입장 화면 (모든 경우) -->
    <div v-else-if="authStore.isAuthenticated && !isConnecting" class="user-join-container">
      <div class="room-info">
        <h3>{{ roomInfo.title }}</h3>
        <p>{{ roomInfo.description || '회의에 참여하세요' }}</p>
        <div class="host-info">
          주최자: {{ roomInfo.hostName }}
        </div>
        <div class="user-info">
          참가자: {{ authStore.user.username }}
        </div>
        <!-- ✅ 회의실 타입 표시 -->
        <div class="room-type-info">
          {{ roomInfo.isOpenToEveryone ? '🌐 게스트 허용 회의실' : '🔒 회원 전용 회의실' }}
        </div>
      </div>

      <div class="join-actions">
        <button @click="joinAsUser" class="btn-join" :disabled="isConnecting">
          {{ isConnecting ? '입장 중...' : '회의 참여' }}
        </button>
        <button @click="$router.push('/main')" class="btn-back">
          취소
        </button>
      </div>
    </div>

    <!-- 연결 중 로딩 화면 -->
    <div v-if="isConnecting" class="connecting-overlay">
      <div class="connecting-content">
        <div class="loading-spinner"></div>
        <h3>{{ roomInfo?.title || '회의실' }}에 입장 중입니다...</h3>
        <p>토큰을 발급받고 있습니다...</p>
      </div>
    </div>

    <!-- 에러 메시지 -->
    <div v-if="error" class="error-message">
      {{ error }}
    </div>
  </div>
</template>



<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const loading = ref(true)
const roomInfo = ref(null)
const authDecision = ref(null) // 'login' | 'guest' | null
const guestName = ref('')
const isConnecting = ref(false)
const error = ref('')

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

/**
 * ✅ 통합된 단일 join 토큰 요청 함수
 */
async function requestJoinToken({ roomCode, participantName, userId }) {
  if (isConnecting.value) return // 중복 호출 방지

  isConnecting.value = true
  error.value = ''

  try {
    console.log('📤 [RoomEntry] /join API 요청:', {
      roomCode, participantName, userId
    })

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/join`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      },
      body: JSON.stringify({ roomCode, participantName, userId })
    })

    if (!response.ok) {
      const errData = await response.json().catch(() => ({}))
      throw new Error(errData.message || `토큰 요청 실패: ${response.status}`)
    }

    const data = await response.json()
    console.log('✅ [RoomEntry] /join API 응답:', data)

    if (!data.token) throw new Error('토큰을 받지 못했습니다')

    // VideoRoom으로 이동 (SPA 방식)
    await router.push({
      name: 'VideoRoom',
      params: { roomCode },
      query: {
        token: data.token,
        participantName,
        roomName: roomInfo.value.title,
        isGuest: (!authStore.accessToken).toString(),
        participantId: data.participantId,
        hostName: roomInfo.value.hostName,
        maxParticipants: roomInfo.value.maxParticipants
      }
    })

  } catch (err) {
    console.error('❌ [RoomEntry] 입장 실패:', err)
    error.value = '회의실 입장에 실패했습니다: ' + err.message
  } finally {
    isConnecting.value = false
  }
}

onMounted(async () => {
  console.log('🔍 [RoomEntry] 현재 라우트 정보:', {
    fullPath: route.fullPath,
    params: route.params,
    query: route.query,
    path: route.path
  })

  // roomCode를 params와 query 모두에서 확인
  const roomCode = route.params.roomCode || route.query.roomcode
  if (!roomCode) {
    console.log('❌ [RoomEntry] roomCode를 찾을 수 없음')
    router.push('/main')
    return
  }

  console.log('✅ [RoomEntry] roomCode 확인됨:', roomCode)

  // 토큰이 있으면 바로 VideoRoom으로 리다이렉트
  const token = route.query.token
  if (token) {
    console.log('🔑 [RoomEntry] 토큰 감지 - VideoRoom으로 리다이렉트')

    const params = new URLSearchParams({ token })
    await router.push(`/room/${roomCode}?${params.toString()}`)
    return
  }

  // 인증 상태 확인
  console.log('🔍 [RoomEntry] 인증 상태 체크 시작')
  await authStore.checkAuth()
  console.log('🔍 [RoomEntry] 인증 상태 체크 완료:', {
    isAuthenticated: authStore.isAuthenticated,
    user: authStore.user?.username
  })

  await loadRoomInfo(roomCode)

  // 로그인된 사용자는 바로 자동 입장
  if (authStore.isAuthenticated && roomInfo.value) {
    console.log('✅ [RoomEntry] 로그인된 사용자 자동 입장:', authStore.user.username)

    await requestJoinToken({
      roomCode,
      participantName: authStore.user.username,
      userId: authStore.user.id
    })
  }
})

async function loadRoomInfo(roomCode) {
  try {
    console.log('🔍 [RoomEntry] 회의실 정보 로드:', roomCode)
    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/info/${roomCode}`, {
      method: 'GET',
      headers: {
        "Content-Type": "application/json",
        ...(authStore.accessToken && { "Authorization": `Bearer ${authStore.accessToken}` })
      },
      credentials: 'include'
    })

    if (!response.ok) {
      if (response.status === 404) {
        roomInfo.value = null
        return
      }
      throw new Error('회의실 정보를 가져올 수 없습니다')
    }

    roomInfo.value = await response.json()
    console.log('✅ [RoomEntry] 회의실 정보 로드 완료:', roomInfo.value)
  } catch (err) {
    console.error('❌ [RoomEntry] 회의실 정보 로드 실패:', err)
    error.value = err.message
  } finally {
    loading.value = false
  }
}

function chooseLogin() {
  authDecision.value = 'login'
  redirectToLogin()
}

function chooseGuest() {
  authDecision.value = 'guest'
}

function goBack() {
  authDecision.value = null
}

function redirectToLogin() {
  // 로그인 후 이 페이지로 돌아올 수 있도록 sessionStorage에 저장
  sessionStorage.setItem('redirectAfterLogin', route.fullPath)
  console.log('🔄 [RoomEntry] 로그인 후 리다이렉트 URL 저장:', route.fullPath)
  router.push('/')
}

async function joinAsGuest() {
  if (!guestName.value.trim()) {
    error.value = '이름을 입력해주세요'
    return
  }

  await requestJoinToken({
    roomCode: route.query.roomcode,
    participantName: guestName.value.trim(),
    userId: null
  })
}

async function joinAsUser() {
  if (!authStore.user) {
    error.value = '로그인 정보를 찾을 수 없습니다'
    return
  }

  console.log('🚀 [RoomEntry] 로그인된 사용자로 참여 시도:', {
    username: authStore.user.username,
    roomCode: route.query.roomcode,
    roomType: roomInfo.value.isOpenToEveryone ? 'guest-allowed' : 'members-only'
  })

  await requestJoinToken({
    roomCode: route.query.roomcode,
    participantName: authStore.user.username,
    userId: authStore.user.id
  })
}
</script>

<style scoped>
.room-entry-container {
  min-height: 100vh;
  background: #19181b;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
  position: relative;
}

.loading-container, .error-container, .choice-container,
.login-required-container, .guest-form-container, .user-join-container {
  background: #333;
  padding: 2rem;
  border-radius: 16px;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.2);
  max-width: 500px;
  width: 100%;
  text-align: center;
  position: relative;
  z-index: 10;
}

.loading-spinner {
  width: 40px;
  height: 40px;
  border: 4px solid #f3f3f3;
  border-top: 4px solid #667eea;
  border-radius: 50%;
  animation: spin 1s linear infinite;
  margin: 0 auto 20px;
}

@keyframes spin {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

.room-info {
  margin-bottom: 2rem;
  padding-bottom: 1rem;
  border-bottom: 2px solid #f0f0f0;
}

.room-info h3 {
  color: #ffffff;
  margin-bottom: 0.5rem;
  font-size: 1.8rem;
  font-family: 'dongle', sans-serif;
}

.room-info p {
  color: #ffffff;
  margin-bottom: 1rem;
}

.host-info, .user-info, .room-type-info {
  color: #ffffff;
  font-size: 0.9rem;
  background: #19181b;
  padding: 8px 12px;
  border-radius: 8px;
  margin: 0.5rem 0;
}

/* ✅ 회의실 타입 정보 스타일 */
.room-type-info {
  background: #e6f3ff;
  color: #0066cc;
  font-weight: 500;
}

.room-details {
  margin-top: 1rem;
}

.detail-item {
  display: flex;
  justify-content: space-between;
  color: #ffffff;
  align-items: center;
  padding: 0.5rem 0;
  font-size: 0.9rem;
  border-bottom: 1px solid #f0f0f0;
}

.detail-item:last-child {
  border-bottom: none;
}

.auth-choices h3, .login-required h3 {
  color: #ffffff;
  margin-bottom: 1.5rem;
}

.choice-buttons {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.join-actions {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.btn-primary, .btn-login, .btn-guest, .btn-join, .btn-back {
  padding: 12px 24px;
  border: none;
  border-radius: 8px;
  color: #ffffff;
  font-size: 1rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.3s;
}

.btn-primary, .btn-login {
  background: #667eea;
  color: white;
}

.btn-primary:hover, .btn-login:hover {
  background: #5a67d8;
  transform: translateY(-2px);
}

.btn-guest {
  background: #48bb78;
  color: white;
}

.btn-guest:hover {
  background: #38a169;
  transform: translateY(-2px);
}

.btn-join {
  background: #667eea;
  color: white;
  font-size: 1.1rem;
  padding: 14px 28px;
}

.btn-join:hover:not(:disabled) {
  background: #5a67d8;
  transform: translateY(-2px);
  box-shadow: 0 4px 15px rgba(102, 126, 234, 0.3);
}

.btn-join:disabled {
  background: #cbd5e0;
  cursor: not-allowed;
  transform: none;
}

.btn-back {
  background: #e2e8f0;
  color: #4a5568;
}

.btn-back:hover {
  background: #cbd5e0;
  transform: translateY(-2px);
}

.guest-form {
  text-align: left;
}

.form-group {
  margin-bottom: 1.5rem;
}

.label-with-counter {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.5rem;
}

.form-group label {
  font-weight: 600;
  color: #4a5568;
  margin: 0;
}

.char-counter {
  font-size: 0.8rem;
  color: #718096;
  font-weight: 500;
}

.char-limit-warning {
  color: #f59e0b;
}

.char-limit-error {
  color: #ef4444;
}

.form-group input {
  width: 100%;
  padding: 12px;
  border: 2px solid #e2e8f0;
  border-radius: 8px;
  font-size: 1rem;
  transition: border-color 0.3s;
  box-sizing: border-box;
}

.form-group input:focus {
  outline: none;
  border-color: #667eea;
  box-shadow: 0 0 0 3px rgba(102, 126, 234, 0.1);
}

.button-group {
  display: flex;
  gap: 1rem;
  justify-content: flex-end;
}

.connecting-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.8);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 2000;
}

.connecting-content {
  text-align: center;
  color: white;
}

.connecting-content h3 {
  margin: 1rem 0 0.5rem 0;
  font-size: 1.5rem;
  font-family: 'dongle', sans-serif;
}

.connecting-content p {
  opacity: 0.8;
  font-size: 1rem;
}

.error-message {
  color: #e53e3e;
  background: #fed7d7;
  padding: 12px;
  border-radius: 8px;
  margin-top: 1rem;
  text-align: center;
  position: absolute;
  bottom: -80px;
  left: 0;
  right: 0;
}

@media (max-width: 768px) {
  .room-entry-container {
    padding: 10px;
  }

  .loading-container, .error-container, .choice-container,
  .login-required-container, .guest-form-container, .user-join-container {
    padding: 1.5rem;
  }

  .button-group {
    flex-direction: column;
  }

  .join-actions {
    gap: 0.75rem;
  }

  .detail-item {
    flex-direction: column;
    align-items: flex-start;
    gap: 0.25rem;
  }
}
</style>


