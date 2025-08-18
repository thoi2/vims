<template>
  <div class="modal-overlay" @click="$emit('close')">
    <div class="verification-modal" @click.stop @keydown="handleModalKeyDown" tabindex="0">
      <div class="modal-header">
        <h2 class="modal-title">vim's</h2>
        <button class="modal-close-btn" @click="$emit('close')">
          ×
        </button>
      </div>
      
      <div class="modal-content">
        <div class="verification-messages">
          <p v-if="emailSending">이메일을 전송하고 있습니다...</p>
          <template v-else>
            <p>이메일이 전송 되었습니다.</p>
            <p>계정을 보호하려면 즉각 확인이 필요합니다.</p>
            <p>계속하려면 이메일을 확인하세요</p>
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
          :disabled="loading || emailSending"
        >
          {{ loading ? '확인 중...' : emailSending ? '발송 중...' : '확인' }}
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
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import axios from 'axios'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL + '/api'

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

// Reactive data
const code = reactive(['', '', '', '', '', ''])
const loading = ref(false)
const error = ref('')
const resendCooldown = ref(0)
const inputRefs = ref([])

// 인풋 ref 설정
const setInputRef = (el, index) => {
  if (el) {
    inputRefs.value[index] = el
  }
}

// 타이머 관리
let cooldownTimer = null

// 컴포넌트 마운트 시 쿨다운만 시작 (이미 Signup에서 발송됨)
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
  resendCooldown.value = 60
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
    await axios.post(`${API_BASE_URL}/auth/send-code`, null, {
      params: { email: props.email },
      withCredentials: true
    })
    startCooldown() // 재발송 후 60초 쿨다운 재시작
  } catch (err) {
    error.value = '인증코드 발송에 실패했습니다.'
  }
}

// 코드 입력 처리 (개선된 버전)
const handleCodeChange = (index, value) => {
  // 빈 값이면 그대로 처리
  if (!value) {
    code[index] = ''
    return
  }

  // 첫 번째 유효한 문자만 취하고 대문자로 변환
  const validChar = value.replace(/[^a-zA-Z0-9!@#$%^&*()_+\-=\[\]{}|;':",./<>?`~]/g, '').charAt(0).toUpperCase()
  
  if (validChar) {
    code[index] = validChar

    // 자동으로 다음 입력창으로 이동
    if (index < 5) {
      inputRefs.value[index + 1]?.focus()
    }
  }
}

// 복사-붙여넣기 처리
const handlePaste = (e, startIndex) => {
  e.preventDefault()
  
  // 클립보드에서 텍스트 가져오기
  const pastedText = e.clipboardData.getData('text')
  
  // 유효한 문자만 필터링하고 대문자로 변환
  const validChars = pastedText
    .replace(/[^a-zA-Z0-9!@#$%^&*()_+\-=\[\]{}|;':",./<>?`~]/g, '')
    .toUpperCase()
    .split('')
    .slice(0, 6) // 최대 6자리만
  
  // 코드 배열 초기화
  code.forEach((_, index) => {
    code[index] = ''
  })
  
  // 붙여넣은 문자들을 순서대로 배치
  validChars.forEach((char, index) => {
    if (index < 6) {
      code[index] = char
    }
  })
  
  // 마지막 입력된 위치 + 1로 포커스 이동 (또는 마지막 입력창)
  const nextFocusIndex = Math.min(validChars.length, 5)
  if (inputRefs.value[nextFocusIndex]) {
    inputRefs.value[nextFocusIndex].focus()
  }
}

// 개별 입력창 키보드 이벤트 처리
const handleKeyDown = (index, e) => {
  // 엔터키로 확인 처리
  if (e.key === 'Enter') {
    e.preventDefault()
    handleVerify()
    return
  }
  
  // 백스페이스로 이전 입력창으로 이동
  if (e.key === 'Backspace' && !code[index] && index > 0) {
    inputRefs.value[index - 1]?.focus()
  }
}

// 모달 전체 키보드 이벤트 처리
const handleModalKeyDown = (e) => {
  // 엔터키로 확인 처리
  if (e.key === 'Enter') {
    e.preventDefault()
    handleVerify()
    return
  }
  
  // ESC키로 모달 닫기
  if (e.key === 'Escape') {
    e.preventDefault()
    emit('close')
    return
  }
}

// 인증 처리
const handleVerify = async () => {
  const verificationCode = code.join('')
  if (verificationCode.length !== 6) {
    error.value = '인증코드 6자리를 모두 입력해주세요.'
    return
  }

  loading.value = true
  error.value = ''

  try {
    await axios.post(`${API_BASE_URL}/auth/verify-code`, null, {
      params: { 
        email: props.email,
        code: verificationCode 
      },
      withCredentials: true
    })
    
    emit('verified') // 인증 성공 콜백
  } catch (err) {
    error.value = '인증코드가 일치하지 않습니다.'
    // 코드 초기화
    code.forEach((_, index) => {
      code[index] = ''
    })
    inputRefs.value[0]?.focus() // 첫 번째 입력창으로 포커스
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
/* 모달 스타일은 부모 컴포넌트의 CSS에서 상속 */
.modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.7);
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 1000;
}

.verification-modal {
  background: linear-gradient(145deg, #1a1a1a 0%, #0d0d0d 100%);
  border-radius: 20px;
  padding: 0;
  width: 450px;
  max-width: 95vw;
  color: white;
  box-shadow: 
    0 0 30px rgba(122, 68, 255, 0.3),
    0 8px 32px rgba(0, 0, 0, 0.9);
  border: 1px solid rgba(122, 68, 255, 0.3);
  position: relative;
  overflow: hidden;
  outline: none; /* 포커스 시 outline 제거 */
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20px 25px 15px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.modal-title {
  font-family: 'Oleo Script', cursive;
  font-size: 2rem;
  color: white;
  margin: 0;
  font-weight: 400;
}

.modal-close-btn {
  background: none;
  border: none;
  color: #aaa;
  font-size: 24px;
  cursor: pointer;
  padding: 0;
  width: 30px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  transition: all 0.3s ease;
}

.modal-close-btn:hover {
  background: rgba(255, 255, 255, 0.1);
  color: white;
}

.modal-content {
  padding: 20px 30px 30px;
  box-sizing: border-box;
}

.verification-messages {
  text-align: center;
  margin-bottom: 20px;
}

.verification-messages p {
  margin: 5px 0;
  color: #ccc;
  font-size: 14px;
  line-height: 1.4;
}

.email-display {
  text-align: center;
  color: white;
  font-weight: 500;
  margin-bottom: 25px;
  padding: 10px;
  background: rgba(122, 68, 255, 0.1);
  border-radius: 8px;
  border: 1px solid rgba(122, 68, 255, 0.2);
}

.verification-code-inputs {
  display: flex;
  gap: 8px;
  justify-content: center;
  margin: 20px 0;
  padding: 0 10px;
  box-sizing: border-box;
}

.verification-input {
  width: 55%;
  height: 65px;
  text-align: center;
  font-size: 22px;
  font-weight: bold;
  border: 2px solid #333;
  border-radius: 10px;
  background-color: #333;
  color: white;
  transition: all 0.3s ease;
  box-sizing: border-box;
}

.verification-input:focus {
  border-color: #7a44ff;
  background-color: #444;
  outline: none;
}

.verification-input.filled {
  border-color: #7a44ff;
  background-color: #444;
}

.error-message {
  color: #ff5050;
  font-size: 13px;
  margin: 10px 0;
  text-align: center;
}

.modal-confirm-btn {
  width: 100%;
  padding: 15px;
  background: linear-gradient(145deg, #7a44ff, #682ee3);
  border: none;
  border-radius: 12px;
  color: white;
  font-size: 16px;
  font-weight: bold;
  cursor: pointer;
  margin-bottom: 15px;
  transition: all 0.3s ease;
}

.modal-confirm-btn:hover {
  background: linear-gradient(145deg, #682ee3, #5a2bc7);
  transform: translateY(-1px);
}

.modal-confirm-btn:disabled {
  background: linear-gradient(145deg, #666, #555);
  cursor: not-allowed;
  transform: none;
}

.modal-resend-btn {
  width: 100%;
  background: none;
  border: none;
  color: #7a44ff;
  cursor: pointer;
  font-size: 14px;
  text-decoration: underline;
  padding: 10px;
  transition: color 0.3s ease;
}

.modal-resend-btn:hover {
  color: #682ee3;
}

.modal-resend-btn:disabled {
  color: #666;
  cursor: not-allowed;
  text-decoration: none;
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .verification-modal {
    width: 95vw;
    max-width: 400px;
    margin: 20px;
  }
  
  .modal-header {
    padding: 15px 20px 12px;
  }
  
  .modal-title {
    font-size: 1.6rem;
  }
  
  .modal-content {
    padding: 15px 20px 25px;
  }
  
  .verification-code-inputs {
    gap: 6px;
    padding: 0 5px;
  }
  
  .verification-input {
    width: 44px;
    height: 54px;
    font-size: 20px;
  }
  
  .verification-messages p {
    font-size: 13px;
  }
}

@media (max-width: 480px) {
  .verification-modal {
    width: 90vw;
    margin: 15px;
  }
  
  .verification-code-inputs {
    gap: 4px;
    padding: 0;
  }
  
  .verification-input {
    width: 38px;
    height: 48px;
    font-size: 18px;
  }
}
</style>
