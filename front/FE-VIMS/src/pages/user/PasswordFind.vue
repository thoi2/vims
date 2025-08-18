<template>
  <div class="password-find-page">
    <NavigationBar />
    
    <div class="password-find-container">
      <div class="password-find-card">
        <h3>비밀번호 찾기</h3>
        <p class="description">
          가입하신 이메일 주소를 입력하시면<br>
          인증 코드를 발송해드립니다.
        </p>
        
        <div class="form-section">
          <div class="form-group">
            <label for="email">이메일 주소</label>
            <input
              type="email"
              id="email"
              v-model="email"
              placeholder="이메일을 입력하세요"
              class="form-input"
            />
          </div>
          
          <div class="button-group">
            <button 
              @click="sendVerificationCode"
              :disabled="!isValidEmail || isSending"
              class="send-button"
            >
              {{ isSending ? '전송 중...' : '인증 코드 발송' }}
            </button>
          </div>
        </div>
        
        <div class="back-link">
          <router-link to="/">로그인 페이지로 돌아가기</router-link>
        </div>
      </div>
    </div>

    <!-- 비밀번호 인증 모달 -->
    <PasswordVerificationModal
      v-if="showVerificationModal"
      :email="email"
      :emailSending="isSending"
      @close="closeVerificationModal"
      @verified="handleVerificationSuccess"
    />

    <!-- 비밀번호 변경 모달 -->
    <PasswordChangeModal
      v-if="showPasswordChangeModal"
      :email="email"
      :verificationCode="verificationCode"
      @close="closePasswordChangeModal"
      @success="handlePasswordChangeSuccess"
    />
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import NavigationBar from '../../components/main/NavigationBar.vue'
import PasswordVerificationModal from '../../components/verification/PasswordVerificationModal.vue'
import PasswordChangeModal from '../../components/verification/PasswordChangeModal.vue'

const router = useRouter()

// Reactive data
const email = ref('')
const isSending = ref(false)
const showVerificationModal = ref(false)
const showPasswordChangeModal = ref(false)
const verificationCode = ref('')

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// Computed
const isValidEmail = computed(() => {
  const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
  return emailRegex.test(email.value)
})

// Methods
const sendVerificationCode = async () => {
  if (!isValidEmail.value) return
  
  isSending.value = true
  
  try {
    // 즉시 모달을 표시하고 백그라운드에서 이메일 발송
    showVerificationModal.value = true
    
    const response = await fetch(`${APPLICATION_SERVER_URL}api/users/send-code/password/change`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body: `email=${encodeURIComponent(email.value)}`
    })
    
    if (!response.ok) {
      const errorText = await response.text()
      alert(errorText || '인증 코드 발송에 실패했습니다.')
      showVerificationModal.value = false
    }
  } catch (error) {
    console.error('인증 코드 발송 오류:', error)
    alert('서버 오류가 발생했습니다.')
    showVerificationModal.value = false
  } finally {
    isSending.value = false
  }
}

const closeVerificationModal = () => {
  showVerificationModal.value = false
}

const closePasswordChangeModal = () => {
  showPasswordChangeModal.value = false
}

const handleVerificationSuccess = (verifiedEmail, code) => {
  verificationCode.value = code
  showVerificationModal.value = false
  showPasswordChangeModal.value = true
}

const handlePasswordChangeSuccess = () => {
  showPasswordChangeModal.value = false
  alert('비밀번호가 성공적으로 변경되었습니다. 로그인 페이지로 이동합니다.')
  router.push('/')
}
</script>

<style scoped>
.password-find-page {
  background-color: #1e1e1e;
  color: white;
  min-height: 100vh;
  width: 100%;
  overflow-x: hidden;
}

.password-find-container {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: calc(100vh - 80px);
  padding: 2rem;
}

.password-find-card {
  background: linear-gradient(135deg, rgba(45, 45, 45, 0.95), rgba(35, 35, 35, 0.95));
  backdrop-filter: blur(10px);
  border-radius: 15px;
  padding: 3rem;
  width: 100%;
  max-width: 500px;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.8);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.password-find-card h3 {
  font-family: 'dongle', sans-serif;
  font-size: 2.5rem;
  margin-bottom: 1rem;
  text-align: center;
  color: white;
}

.description {
  text-align: center;
  color: #aaa;
  margin-bottom: 2rem;
  line-height: 1.6;
  font-family: 'dongle', sans-serif;
  font-size: 1.2rem;
}

.form-section {
  margin-bottom: 2rem;
}

.form-group {
  margin-bottom: 1.5rem;
}

.form-group label {
  display: block;
  margin-bottom: 0.5rem;
  font-weight: bold;
  color: white;
  font-family: 'dongle', sans-serif;
  font-size: 1.2rem;
}

.form-input {
  width: 100%;
  padding: 0.8rem 1rem;
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 8px;
  font-size: 1.1rem;
  box-sizing: border-box;
  background-color: rgba(26, 26, 26, 0.8);
  color: white;
  font-family: 'dongle', sans-serif;
  transition: all 0.2s;
}

.form-input:focus {
  outline: none;
  border-color: #583ED2;
  box-shadow: 0 0 0 2px rgba(88, 62, 210, 0.2);
  transform: translateY(-1px);
}

.form-input::placeholder {
  color: #777;
}



.button-group {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.send-button {
  padding: 0.8rem 1.5rem;
  border: none;
  border-radius: 8px;
  font-weight: bold;
  cursor: pointer;
  transition: all 0.2s ease;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
  min-width: 100%;
  background: linear-gradient(135deg, #583ED2, #6B46C1);
  color: white;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.send-button:hover:not(:disabled) {
  background: linear-gradient(135deg, #6B46C1, #7C3AED);
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(88, 62, 210, 0.3);
}

.send-button:disabled {
  background: rgba(102, 102, 102, 0.8);
  color: #aaa;
  cursor: not-allowed;
  transform: none;
  box-shadow: none;
}

.back-link {
  text-align: center;
  margin-top: 2rem;
}

.back-link a {
  color: #aaa;
  text-decoration: none;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
  transition: color 0.2s;
}

.back-link a:hover {
  color: white;
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .password-find-container {
    padding: 1rem;
  }
  
  .password-find-card {
    padding: 2rem;
  }
  
  .password-find-card h2 {
    font-size: 2rem;
  }
  
  .description {
    font-size: 1.1rem;
  }
}
</style>
