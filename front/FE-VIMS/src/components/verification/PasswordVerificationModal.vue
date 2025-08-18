<template>
  <div class="modal-overlay" @click="$emit('close')">
    <div class="verification-modal" @click.stop @keydown="handleModalKeyDown" tabindex="0">
      <div class="modal-header">
        <h2 class="modal-title">비밀번호 찾기</h2>
        <button class="modal-close-btn" @click="$emit('close')">
          ×
        </button>
      </div>
      
      <div class="modal-content">
        <div class="verification-messages">
          <p v-if="emailSending">이메일을 전송하고 있습니다...</p>
          <template v-else>
            <p>비밀번호 재설정을 위한 인증 코드가 전송되었습니다.</p>
            <p>이메일을 확인하여 8자리 인증 코드를 입력해주세요.</p>
          </template>
        </div>

        <div class="email-display">
          {{ email }}
        </div>

        <div class="verification-code-inputs">
          <input
            v-for="(digit, index) in code"
            :key="index"
            :ref="el => setInputRef(el, index)"
            type="text"
            :class="`verification-input ${digit ? 'filled' : ''}`"
            :value="digit"
            @input="e => handleCodeChange(index, e.target.value)"
            @keydown="e => handleKeyDown(index, e)"
            @paste="e => handlePaste(e, index)"
            maxlength="1"
            :autofocus="index === 0"
          />
        </div>

        <div v-if="error" class="error-message">{{ error }}</div>

        <button 
          class="modal-confirm-btn" 
          @click="handleVerify"
          :disabled="loading || emailSending || !isCodeComplete"
        >
          {{ loading ? '확인 중...' : emailSending ? '발송 중...' : '인증 확인' }}
        </button>

        <button 
          class="modal-resend-btn"
          @click="sendVerificationCode"
          :disabled="resendCooldown > 0"
        >
          {{ resendCooldown > 0 ? `다시 보내기 (${resendCooldown}초)` : '다시 보내기' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'

// Props
const props = defineProps({
  email: {
    type: String,
    required: true
  },
  emailSending: {
    type: Boolean,
    default: false
  }
})

// Emits
const emit = defineEmits(['close', 'verified'])

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// Reactive data
const code = reactive(['', '', '', '', '', '', '', '']) // 8자리로 변경
const loading = ref(false)
const error = ref('')
const resendCooldown = ref(0)
const inputRefs = ref([])

// Computed
const isCodeComplete = computed(() => {
  return code.every(digit => digit !== '')
})

// 인풋 ref 설정
const setInputRef = (el, index) => {
  if (el) {
    inputRefs.value[index] = el
  }
}

// 타이머 관리
let cooldownTimer = null

// 컴포넌트 마운트 시 쿨다운만 시작 (이미 PasswordFind에서 발송됨)
onMounted(() => {
  startCooldown() // 60초 쿨다운 시작
  
  // 모달에 포커스를 주어 키보드 이벤트가 작동하도록 함
  setTimeout(() => {
    const modal = document.querySelector('.verification-modal')
    if (modal) {
      modal.focus()
    }
  }, 100)
})

// 컴포넌트 언마운트 시 타이머 정리
onUnmounted(() => {
  if (cooldownTimer) {
    clearInterval(cooldownTimer)
  }
})

// 재발송 쿨다운 시작
const startCooldown = () => {
  resendCooldown.value = 300 // 5분(300초)으로 증가
  cooldownTimer = setInterval(() => {
    resendCooldown.value--
    if (resendCooldown.value <= 0) {
      clearInterval(cooldownTimer)
      cooldownTimer = null
    }
  }, 1000)
}

// 인증코드 재발송
const sendVerificationCode = async () => {
  try {
    error.value = ''
    const response = await fetch(`${APPLICATION_SERVER_URL}api/users/send-code/password/change`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body: `email=${encodeURIComponent(props.email)}`
    })
    
    if (response.ok) {
      startCooldown() // 재발송 후 60초 쿨다운 재시작
    } else {
      error.value = '인증코드 발송에 실패했습니다.'
    }
  } catch (err) {
    error.value = '인증코드 발송에 실패했습니다.'
  }
}

// 코드 입력 처리
const handleCodeChange = (index, value) => {
  // 빈 값이면 그대로 처리
  if (!value) {
    code[index] = ''
    return
  }

  // 첫 번째 문자만 취하고 대문자로 변환 (특수문자 포함)
  const validChar = value.charAt(0).toUpperCase()
  
  if (validChar) {
    code[index] = validChar

    // 자동으로 다음 입력창으로 이동
    if (index < 7) { // 8자리이므로 7까지만
      inputRefs.value[index + 1]?.focus()
    }
  }
}

// 키보드 이벤트 처리
const handleKeyDown = (index, e) => {
  if (e.key === 'Backspace' && !code[index] && index > 0) {
    // 현재 입력창이 비어있고 백스페이스를 누르면 이전 입력창으로 이동
    inputRefs.value[index - 1]?.focus()
  } else if (e.key === 'Enter') {
    // 엔터키로 인증 확인
    handleVerify()
  }
}

// 복사-붙여넣기 처리
const handlePaste = (e, startIndex) => {
  e.preventDefault()
  
  // 클립보드에서 텍스트 가져오기
  const pastedText = e.clipboardData.getData('text')
  
  // 모든 문자를 대문자로 변환 (특수문자 포함)
  const validChars = pastedText
    .toUpperCase()
    .split('')
    .slice(0, 8) // 최대 8자리만
  
  // 코드 배열 초기화
  code.forEach((_, index) => {
    code[index] = ''
  })
  
  // 붙여넣은 문자들을 순서대로 배치
  validChars.forEach((char, index) => {
    if (index < 8) {
      code[index] = char
    }
  })
  
  // 마지막 입력된 위치 + 1로 포커스 이동 (또는 마지막 입력창)
  const nextFocusIndex = Math.min(validChars.length, 7)
  if (inputRefs.value[nextFocusIndex]) {
    inputRefs.value[nextFocusIndex].focus()
  }
}

// 모달 키보드 이벤트 처리
const handleModalKeyDown = (e) => {
  if (e.key === 'Escape') {
    emit('close')
  }
}

// 인증 확인
const handleVerify = async () => {
  if (!isCodeComplete.value) {
    error.value = '8자리 인증 코드를 모두 입력해주세요.'
    return
  }

  loading.value = true
  error.value = ''

  try {
    const codeString = code.join('')
    const response = await fetch(`${APPLICATION_SERVER_URL}api/users/verify-code/password/change`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body: `email=${encodeURIComponent(props.email)}&code=${encodeURIComponent(codeString)}`
    })

    if (response.ok) {
      console.log('Verification successful, emitting code:', codeString)
      emit('verified', props.email, codeString)
    } else {
      const errorText = await response.text()
      error.value = errorText || '인증 코드가 올바르지 않습니다.'
    }
  } catch (err) {
    error.value = '인증 확인 중 오류가 발생했습니다.'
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

.verification-modal {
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

.email-display {
  background: rgba(88, 62, 210, 0.2);
  border: 1px solid rgba(88, 62, 210, 0.3);
  border-radius: 8px;
  padding: 0.8rem;
  text-align: center;
  margin-bottom: 1.5rem;
  color: #583ED2;
  font-weight: bold;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
}

.verification-code-inputs {
  display: flex;
  justify-content: center;
  gap: 0.5rem;
  margin-bottom: 1.5rem;
}

.verification-input {
  width: 45px;
  height: 45px;
  border: 2px solid rgba(255, 255, 255, 0.2);
  border-radius: 8px;
  text-align: center;
  font-size: 1.2rem;
  font-weight: bold;
  background: rgba(26, 26, 26, 0.8);
  color: white;
  font-family: 'dongle', sans-serif;
  transition: all 0.2s;
}

.verification-input:focus {
  outline: none;
  border-color: #583ED2;
  box-shadow: 0 0 0 2px rgba(88, 62, 210, 0.2);
  transform: translateY(-1px);
}

.verification-input.filled {
  border-color: #583ED2;
  background: rgba(88, 62, 210, 0.1);
}

.error-message {
  color: #ff6b6b;
  text-align: center;
  margin-bottom: 1rem;
  font-family: 'dongle', sans-serif;
  font-size: 1rem;
}

.modal-confirm-btn,
.modal-resend-btn {
  width: 100%;
  padding: 0.8rem 1.5rem;
  border: none;
  border-radius: 8px;
  font-weight: bold;
  cursor: pointer;
  transition: all 0.2s ease;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
  margin-bottom: 0.8rem;
}

.modal-confirm-btn {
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

.modal-resend-btn {
  background: rgba(102, 102, 102, 0.8);
  color: white;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.modal-resend-btn:hover:not(:disabled) {
  background: rgba(119, 119, 119, 0.9);
  transform: translateY(-1px);
}

.modal-resend-btn:disabled {
  background: rgba(51, 51, 51, 0.6);
  color: #666;
  cursor: not-allowed;
  transform: none;
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .verification-modal {
    width: 95vw;
    margin: 1rem;
  }
  
  .modal-header {
    padding: 1rem 1.2rem;
  }
  
  .modal-content {
    padding: 1.2rem;
  }
  
  .verification-input {
    width: 40px;
    height: 40px;
    font-size: 1.1rem;
  }
  
  .verification-code-inputs {
    gap: 0.3rem;
  }
}
</style>
