<template>
  <div class="signin-email-container" :style="{ backgroundImage: `linear-gradient(rgba(0, 0, 0, 0.7), rgba(0, 0, 0, 0.7)), url(${backgroundImage})` }">
    <div class="signin-email-modal">
      <div class="logo-section">
        <h1 class="logo-text oleo-script">VIM's</h1>
      </div>
      
      <form @submit="handleSubmit" class="signin-form">
        <div class="input-group">
          <label for="email" class="input-label">E-mail</label>
          <input
            type="email"
            id="email"
            v-model="email"
            class="signin-input"
            required
          />
        </div>
        
        <div class="input-group">
          <label for="password" class="input-label">Password</label>
          <input
            type="password"
            id="password"
            v-model="password"
            class="signin-input"
            required
          />
        </div>
        
        <!-- 비밀번호 찾기 링크 -->
        <div class="forgot-password-link">
          <router-link to="/password/find" class="link-text">
            비밀번호를 잊으셨나요?
          </router-link>
        </div>
        
        <div v-if="error" class="error-message">{{ error }}</div>
        
        <button type="submit" class="signin-submit-button" :disabled="loading">
          {{ loading ? '로그인 중...' : 'Sign in' }}
        </button>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth.js'
import backgroundImage from '@/assets/background.png'
import './signin.css'

const router = useRouter()
const authStore = useAuthStore()

// Reactive data
const email = ref('')
const password = ref('')
const loading = ref(false)
const error = ref('')
const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

const handleSubmit = async (e) => {
  e.preventDefault()
  loading.value = true
  error.value = ''

  try {
    // 프록시를 통해 백엔드 API 호출 (상대경로 사용)
    const response = await fetch(`${APPLICATION_SERVER_URL}api/auth/login`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      credentials: 'include', // 쿠키 포함
      body: JSON.stringify({
        email: email.value,
        password: password.value
      }),
    })

    if (response.ok) {
      const data = await response.json()
      console.log('로그인 성공:', data)
      
      // 로그인 후 쿠키 확인
      console.log('로그인 후 쿠키:', document.cookie)
      
      // 응답 헤더에서 토큰 확인
      const authHeader = response.headers.get('Authorization')
      const refreshHeader = response.headers.get('X-Refresh-Token')
      const accessTokenFromJson = data.accessToken
      
      console.log('Authorization 헤더:', authHeader)
      console.log('X-Refresh-Token 헤더:', refreshHeader)
      console.log('JSON에서 accessToken:', accessTokenFromJson)
      
      // 토큰 우선순위: JSON 응답 → Authorization 헤더
      const accessToken = accessTokenFromJson || (authHeader && authHeader.startsWith('Bearer ') ? authHeader.substring(7) : null)
      
      // 백엔드 쿠키 설정이 안되는 경우 임시로 직접 쿠키 설정
      if (accessToken) {
        try {
          // 방법 1: 가장 간단한 쿠키 설정
          document.cookie = `accessToken=${accessToken}; path=/`
          console.log('accessToken을 간단한 방식으로 쿠키에 설정했습니다.')
          
          // 즉시 확인
          console.log('즉시 쿠키 확인:', document.cookie)
          
          // 방법 2: 더 명시적인 설정
          document.cookie = `accessToken=${accessToken}; path=/; domain=localhost`
          console.log('accessToken을 domain 포함해서 설정했습니다.')
          
        } catch (error) {
          console.error('쿠키 설정 오류:', error)
        }
      }
      
      if (refreshHeader) {
        try {
          // 간단한 방식으로 refreshToken 설정
          document.cookie = `refreshToken=${refreshHeader}; path=/`
          console.log('refreshToken을 간단한 방식으로 쿠키에 설정했습니다.')
        } catch (error) {
          console.error('refreshToken 쿠키 설정 오류:', error)
        }
      }
      
      // 사용자 정보만 localStorage에 저장 (토큰은 쿠키 사용)
      if (data.user) {
        localStorage.setItem('user', JSON.stringify(data.user))
        console.log('사용자 정보를 localStorage에 저장했습니다.')
        console.log('저장된 사용자 정보:', data.user)
      }
      
      // 쿠키 설정 후 확인 및 fallback 처리
      setTimeout(() => {
        console.log('쿠키 설정 후:', document.cookie)
        
        // 쿠키 설정이 실패했는지 확인
        const cookieCheck = document.cookie.includes('accessToken=')
        console.log('쿠키에 accessToken 있는지 확인:', cookieCheck)
        
        if (!cookieCheck && accessToken) {
          // 쿠키 설정 실패 시 sessionStorage 사용
          console.log('쿠키 설정 실패. sessionStorage로 fallback 처리합니다.')
          sessionStorage.setItem('accessToken', accessToken)
          if (refreshHeader) {
            sessionStorage.setItem('refreshToken', refreshHeader)
          }
          console.log('토큰을 sessionStorage에 저장했습니다.')
        }
        
        // AuthStore 업데이트
        if (data.user && accessToken) {
          const tokens = {
            accessToken: accessToken,
            refreshToken: refreshHeader || null
          }
          authStore.login(data.user, tokens)
        }
        
        router.push('/main')
      }, 100)
    } else if (response.status === 401) {
      error.value = '이메일 또는 비밀번호가 올바르지 않습니다.'
    } else {
      error.value = '로그인 중 오류가 발생했습니다.'
    }
  } catch (err) {
    console.error('로그인 에러:', err)
    error.value = '네트워크 오류가 발생했습니다.'
  } finally {
    loading.value = false
  }
}
</script>
