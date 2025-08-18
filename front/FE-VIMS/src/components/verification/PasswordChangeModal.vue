<template>
  <div class="modal-overlay" @click="$emit('close')">
    <div class="password-change-modal" @click.stop @keydown="handleModalKeyDown" tabindex="0">
      <div class="modal-header">
        <h2 class="modal-title">새 비밀번호 설정</h2>
        <button class="modal-close-btn" @click="$emit('close')">
          ×
        </button>
      </div>
      
      <div class="modal-content">
        <div class="verification-messages">
          <p>인증이 완료되었습니다.</p>
          <p>새로운 비밀번호를 입력해주세요.</p>
        </div>

        <div class="form-section">
          <div class="form-group">
            <label for="newPassword">새 비밀번호</label>
            <div class="password-input-container">
              <input
                type="password"
                id="newPassword"
                v-model="newPassword"
                placeholder="새 비밀번호를 입력하세요"
                class="form-input"
                @keydown="handleEnterKey"
              />
              <button 
                type="button" 
                class="toggle-password-btn"
                @click="togglePasswordVisibility('newPassword')"
              >
                {{ showNewPassword ? '👁️' : '👁️‍🗨️' }}
              </button>
            </div>
          </div>
          
          <div class="form-group">
            <label for="confirmPassword">비밀번호 확인</label>
            <div class="password-input-container">
              <input
                type="password"
                id="confirmPassword"
                v-model="confirmPassword"
                placeholder="비밀번호를 다시 입력하세요"
                class="form-input"
                @keydown="handleEnterKey"
              />
              <button 
                type="button" 
                class="toggle-password-btn"
                @click="togglePasswordVisibility('confirmPassword')"
              >
                {{ showConfirmPassword ? '👁️' : '👁️‍🗨️' }}
              </button>
            </div>
          </div>
        </div>

        <div v-if="error" class="error-message">{{ error }}</div>
        <div v-if="success" class="success-message">{{ success }}</div>

        <button 
          class="modal-confirm-btn" 
          @click="handlePasswordChange"
          :disabled="loading || !isFormValid"
        >
          {{ loading ? '변경 중...' : '비밀번호 변경' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'

// Props
const props = defineProps({
  email: {
    type: String,
    required: true
  },
  verificationCode: {
    type: String,
    required: true
  }
})

// Emits
const emit = defineEmits(['close', 'success'])

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// Reactive data
const newPassword = ref('')
const confirmPassword = ref('')
const loading = ref(false)
const error = ref('')
const success = ref('')
const showNewPassword = ref(false)
const showConfirmPassword = ref(false)

// Computed
const isFormValid = computed(() => {
  return newPassword.value.length >= 8 && 
         confirmPassword.value.length >= 8 && 
         newPassword.value === confirmPassword.value
})

const passwordStrength = computed(() => {
  const password = newPassword.value
  if (password.length < 8) return { level: 'weak', color: '#ff6b6b', text: '8자 이상 입력해주세요' }
  if (password.length < 10) return { level: 'medium', color: '#ffa726', text: '보통' }
  return { level: 'strong', color: '#66bb6a', text: '강함' }
})

// Methods
const togglePasswordVisibility = (field) => {
  if (field === 'newPassword') {
    showNewPassword.value = !showNewPassword.value
    const input = document.getElementById('newPassword')
    if (input) {
      input.type = showNewPassword.value ? 'text' : 'password'
    }
  } else if (field === 'confirmPassword') {
    showConfirmPassword.value = !showConfirmPassword.value
    const input = document.getElementById('confirmPassword')
    if (input) {
      input.type = showConfirmPassword.value ? 'text' : 'password'
    }
  }
}

const handleEnterKey = (e) => {
  if (e.key === 'Enter' && isFormValid.value) {
    handlePasswordChange()
  }
}

const handleModalKeyDown = (e) => {
  if (e.key === 'Escape') {
    emit('close')
  }
}

const handlePasswordChange = async () => {
  if (!isFormValid.value) {
    error.value = '비밀번호가 일치하지 않거나 8자 미만입니다.'
    return
  }

  loading.value = true
  error.value = ''

  try {
    const requestBody = {
      email: props.email,
      code: props.verificationCode,
      newPassword: newPassword.value,
      newPasswordConfirm: confirmPassword.value
    }
    
    console.log('Sending request body:', requestBody)
    console.log('Verification code:', props.verificationCode)
    
    const response = await fetch(`${APPLICATION_SERVER_URL}api/users/me/password/find`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(requestBody)
    })

    if (response.ok) {
      success.value = '비밀번호가 성공적으로 변경되었습니다.'
      setTimeout(() => {
        emit('success')
      }, 1500)
    } else {
      const errorText = await response.text()
      error.value = errorText || '비밀번호 변경에 실패했습니다.'
    }
  } catch (err) {
    error.value = '서버 오류가 발생했습니다.'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.7);
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 1000;
}

.password-change-modal {
  background: linear-gradient(135deg, rgba(45, 45, 45, 0.95), rgba(35, 35, 35, 0.95));
  backdrop-filter: blur(10px);
  border-radius: 15px;
  width: 450px;
  max-width: 90vw;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.8);
  border: 1px solid rgba(255, 255, 255, 0.1);
  outline: none;
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 1.2rem 2rem;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.modal-title {
  color: white;
  margin: 0;
  font-size: 1.4rem;
  font-family: 'dongle', sans-serif;
  font-weight: 600;
}

.modal-close-btn {
  background: none;
  border: none;
  color: #999;
  font-size: 1.5rem;
  cursor: pointer;
  padding: 0;
  width: 30px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  transition: color 0.2s, background-color 0.2s;
}

.modal-close-btn:hover {
  color: white;
  background-color: #444;
}

.modal-content {
  padding: 1.5rem 2rem;
}

.verification-messages {
  text-align: center;
  margin-bottom: 1.5rem;
}

.verification-messages p {
  color: white;
  margin: 0.5rem 0;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
  line-height: 1.4;
}

.form-section {
  margin-bottom: 1.5rem;
}

.form-group {
  margin-bottom: 1.2rem;
}

.form-group label {
  display: block;
  margin-bottom: 0.5rem;
  font-weight: bold;
  color: white;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
}

.password-input-container {
  position: relative;
  display: flex;
  align-items: center;
}

.form-input {
  width: 100%;
  padding: 0.8rem 1rem;
  padding-right: 3rem;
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

.toggle-password-btn {
  position: absolute;
  right: 0.5rem;
  background: none;
  border: none;
  color: #999;
  font-size: 1.2rem;
  cursor: pointer;
  padding: 0.5rem;
  border-radius: 4px;
  transition: color 0.2s;
}

.toggle-password-btn:hover {
  color: white;
}

.error-message {
  color: #ff6b6b;
  text-align: center;
  margin-bottom: 1rem;
  font-family: 'dongle', sans-serif;
  font-size: 1rem;
}

.success-message {
  color: #66bb6a;
  text-align: center;
  margin-bottom: 1rem;
  font-family: 'dongle', sans-serif;
  font-size: 1rem;
}

.modal-confirm-btn {
  width: 100%;
  padding: 0.8rem 1.5rem;
  border: none;
  border-radius: 8px;
  font-weight: bold;
  cursor: pointer;
  transition: all 0.2s ease;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
  background: linear-gradient(135deg, #583ED2, #6B46C1);
  color: white;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.modal-confirm-btn:hover:not(:disabled) {
  background: linear-gradient(135deg, #6B46C1, #7C3AED);
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(88, 62, 210, 0.3);
}

.modal-confirm-btn:disabled {
  background: rgba(102, 102, 102, 0.8);
  color: #aaa;
  cursor: not-allowed;
  transform: none;
  box-shadow: none;
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .password-change-modal {
    width: 95vw;
    margin: 1rem;
  }
  
  .modal-header {
    padding: 1rem 1.2rem;
  }
  
  .modal-content {
    padding: 1.2rem;
  }
}
</style>
