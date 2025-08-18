<template>
  <div class="auth-container">
    <div class="main-content">
      <div class="auth-left">
        <div class="auth-box">
          <form @submit="handleSubmit">
            <div class="form-group">
              <div class="input-row">
                <label class="input-label">Email</label>
                <div class="email-verification-group">
                  <input
                    type="email"
                    name="email"
                    v-model="formData.email"
                    @input="handleChange"
                    required
                  />
                  <button 
                    type="button" 
                    class="email-verify-btn"
                    @click="sendVerificationCode"
                    :disabled="emailSending"
                  >
                    {{ emailSending ? '발송중...' : '인증' }}
                  </button>
                </div>
              </div>
              <div v-if="fieldErrors.email" class="field-error">
                {{ fieldErrors.email }}
              </div>
            </div>

            <div class="form-group">
              <div class="input-row">
                <label class="input-label">Username</label>
                <input
                  type="text"
                  name="username"
                  v-model="formData.username"
                  @input="handleChange"
                  required
                  maxlength="10"
                />
              </div>
              <div v-if="fieldErrors.username" class="field-error">
                {{ fieldErrors.username }}
              </div>
            </div>

            <div class="form-group">
              <div class="input-row">
                <label class="input-label">Password</label>
                <input
                  type="password"
                  name="password"
                  v-model="formData.password"
                  @input="handleChange"
                  required
                  maxlength="20"
                />
              </div>
              <div v-if="fieldErrors.password" class="field-error">
                {{ fieldErrors.password }}
              </div>
            </div>

            <div class="form-group">
              <div class="input-row">
                <label class="input-label">Password Check</label>
                <input
                  type="password"
                  name="confirmPassword"
                  v-model="formData.confirmPassword"
                  @input="handleChange"
                  required
                  maxlength="20"
                />
              </div>
              <div v-if="fieldErrors.confirmPassword" class="field-error">
                {{ fieldErrors.confirmPassword }}
              </div>
            </div>

            <div v-if="error" class="error-message">{{ error }}</div>

            <button
              type="submit"
              class="signup-btn"
              :disabled="loading || !isEmailVerified"
            >
              {{ loading ? 'SIGNING UP...' : 'SIGN UP' }}
            </button>
          </form>

          <p class="auth-link">
            이미 계정이 있으신가요? <router-link to="/login">로그인</router-link>
          </p>
        </div>
      </div>

      <div class="auth-right">
        <div class="vims-content">
          <h1 class="vims-text">VIM's</h1>
        </div>
      </div>
    </div>

    <!-- 이메일 인증 모달 -->
    <EmailVerificationModal
      v-if="showVerificationModal"
      :email="formData.email"
      :emailSending="emailSending"
      @close="closeVerificationModal"
      @verified="handleEmailVerified"
    />
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import axios from 'axios'
import EmailVerificationModal from '@/components/verification/EmailVerificationModal.vue'
import './Signup.css'

const router = useRouter()

// 유틸 함수들
const validateEmail = (email) => {
  // 기본 정규식 검사
  const basicRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
  if (!basicRegex.test(email)) return false
  
  // 더 엄격한 검사
  const advancedRegex = /^[a-zA-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*$/
  if (!advancedRegex.test(email)) return false
  
  // 일반적이지 않은 도메인 차단
  const invalidDomains = [
    'test.com', 'example.com', 'sample.com', 'demo.com',
    'fake.com', 'invalid.com', 'temp.com', 'temporary.com',
    'abc.com', '123.com', 'test.test'
  ]
  
  const domain = email.split('@')[1]?.toLowerCase()
  if (invalidDomains.includes(domain)) return false
  
  // 최소 도메인 길이 체크 (2글자 이상)
  const domainParts = domain?.split('.')
  if (!domainParts || domainParts.length < 2) return false
  if (domainParts.some(part => part.length < 2)) return false
  
  return true
}

const validatePassword = (password) => password.length >= 8 && password.length <= 20
const validateUsername = (username) => username.length >= 2 && username.length <= 10

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL + '/api'

// Reactive data
const formData = reactive({
  email: '',
  password: '',
  confirmPassword: '',
  username: ''
})

const error = ref('')
const fieldErrors = reactive({
  email: '',
  username: '',
  password: '',
  confirmPassword: ''
})

const loading = ref(false)
const showVerificationModal = ref(false)
const isEmailVerified = ref(true)
const emailSending = ref(false)

// 폼 데이터 변경 처리
const handleChange = (e) => {
  const { name } = e.target
  
  // Clear field-specific error when user starts typing
  if (fieldErrors[name]) {
    fieldErrors[name] = ''
  }

  // Clear general error when user makes changes
  if (error.value) {
    error.value = ''
  }
}

// 인증코드 발송
const sendVerificationCode = async () => {
  if (!formData.email) {
    error.value = '이메일을 입력해주세요.'
    return
  }

  if (!validateEmail(formData.email)) {
    error.value = '이메일 형식이 올바르지 않습니다.'
    return
  }

  if (emailSending.value) {
    console.log('이미 발송 중입니다.')
    return
  }

  // 즉시 모달 열기 (사용자 경험 개선)
  showVerificationModal.value = true
  error.value = ''
  emailSending.value = true

  // 백그라운드에서 이메일 발송
  try {
    console.log('Sending verification code to:', formData.email)
    await axios.post(`${API_BASE_URL}/auth/send-code`, null, {
      params: { email: formData.email },
      withCredentials: true
    })
    console.log('Verification code sent successfully')
  } catch (error) {
    console.error('Verification code error:', error)
    // 발송 실패 시 모달 내에서 에러 표시하거나 모달 닫기
    error.value = '인증코드 발송에 실패했습니다.'
    showVerificationModal.value = false
  } finally {
    emailSending.value = false
  }
}

// 이메일 인증 모달 닫기
const closeVerificationModal = () => {
  showVerificationModal.value = false
  error.value = ''
}

// 이메일 인증 완료 처리
const handleEmailVerified = () => {
  isEmailVerified.value = true
  showVerificationModal.value = false
  error.value = ''
  // TODO: 성공 메시지 표시 (alert 대신)
  console.log('이메일 인증이 완료되었습니다!')
}

// 회원가입 폼 제출
const handleSubmit = async (e) => {
  e.preventDefault()
  
  // Clear previous errors
  error.value = ''
  Object.keys(fieldErrors).forEach(key => {
    fieldErrors[key] = ''
  })

  // Validation checks
  let hasErrors = false
  const newFieldErrors = {
    email: '',
    username: '',
    password: '',
    confirmPassword: ''
  }

  if (!formData.email) {
    newFieldErrors.email = '이메일을 입력해주세요.'
    hasErrors = true
  } else if (!validateEmail(formData.email)) {
    newFieldErrors.email = '이메일 형식이 올바르지 않습니다.'
    hasErrors = true
  }

  if (!formData.username) {
    newFieldErrors.username = '사용자명을 입력해주세요.'
    hasErrors = true
  } else if (!validateUsername(formData.username)) {
    newFieldErrors.username = '사용자명은 2-10자 사이여야 합니다.'
    hasErrors = true
  }

  if (!formData.password) {
    newFieldErrors.password = '비밀번호를 입력해주세요.'
    hasErrors = true
  } else if (!validatePassword(formData.password)) {
    newFieldErrors.password = '비밀번호는 8-20자 사이여야 합니다.'
    hasErrors = true
  }

  if (!formData.confirmPassword) {
    newFieldErrors.confirmPassword = '비밀번호 확인을 입력해주세요.'
    hasErrors = true
  } else if (formData.password !== formData.confirmPassword) {
    newFieldErrors.confirmPassword = '비밀번호가 일치하지 않습니다.'
    hasErrors = true
  }

  if (hasErrors) {
    Object.assign(fieldErrors, newFieldErrors)
    return
  }

  if (!isEmailVerified.value) {
    error.value = '이메일 인증을 완료해주세요.'
    return
  }

  loading.value = true
  error.value = ''

  try {
    await axios.post(`${API_BASE_URL}/auth/signup`, {
      email: formData.email,
      password: formData.password,
      username: formData.username,
      confirmPassword: formData.confirmPassword
    }, { withCredentials: true })
    
    // TODO: alert 대신 toast 알림 사용
    alert('회원가입이 완료되었습니다!')
    router.push('/login') // 회원가입 성공 시 로그인 페이지로 이동
  } catch (err) {
    console.error('회원가입 에러:', err)
    
    // 백엔드에서 반환하는 구체적인 에러 메시지 처리
    if (err.response) {
      // HTTP 응답이 있는 경우
      const status = err.response.status
      const responseData = err.response.data
      
      if (status === 400) {
        // BadRequest - 백엔드에서 보낸 구체적인 메시지 사용
        if (typeof responseData === 'string') {
          const errorMessage = responseData
          
          // 필드별 에러 메시지를 해당 필드에 표시
          if (errorMessage.includes('이미 사용 중인 이메일')) {
            fieldErrors.email = errorMessage
          } else if (errorMessage.includes('이미 사용 중인 사용자명')) {
            fieldErrors.username = errorMessage
          } else if (errorMessage.includes('비밀번호가 일치하지 않습니다')) {
            fieldErrors.confirmPassword = errorMessage
          } else {
            // 기타 에러는 전체 에러 메시지로 표시
            error.value = errorMessage
          }
        } else {
          error.value = '입력 정보를 확인해주세요.'
        }
      } else if (status === 403) {
        // Forbidden - 이메일 인증 미완료
        error.value = '이메일 인증이 완료되지 않았습니다.'
      } else {
        error.value = '회원가입에 실패했습니다. 다시 시도해주세요.'
      }
    } else if (err.request) {
      // 네트워크 오류
      error.value = '네트워크 연결을 확인해주세요.'
    } else {
      // 기타 오류
      error.value = '회원가입에 실패했습니다.'
    }
  } finally {
    loading.value = false
  }
}
</script>
