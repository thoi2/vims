<template>
  <div class="callback-container">
    <div class="callback-modal">
      <div class="loading-text">Google 로그인 처리 중...</div>
      <div class="sub-text">잠시만 기다려주세요</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth.js'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()
const isProcessing = ref(false)

// 개발 모드에서 목업 데이터 사용 여부 (백엔드 없이 테스트용)
const USE_MOCK_MODE = import.meta.env.DEV && false // true로 변경하면 목업 모드

const handleGoogleCallback = async () => {
  const code = route.query.code
  const error = route.query.error

  if (error) {
    console.error('Google OAuth error:', error)
    router.push('/?error=oauth_failed')
    return
  }

  if (!code) {
    console.error('인증 코드가 없습니다.')
    router.push('/?error=no_code')
    return
  }

  // 이미 처리된 코드인지 확인 (중복 실행 방지)
  const processedCode = sessionStorage.getItem('processedOAuthCode')
  if (processedCode === code) {
    console.log('이미 처리된 OAuth 코드입니다. 메인 페이지로 이동합니다.')
    router.push('/main')
    return
  }

  if (isProcessing.value) {
    console.log('이미 처리 중입니다. 중복 실행을 방지합니다.')
    return
  }
  
  isProcessing.value = true
  sessionStorage.setItem('processedOAuthCode', code)

  try {
    console.log('구글 로그인 콜백 처리 시작, 코드:', code)
    
    // 개발 모드 목업 처리
    if (USE_MOCK_MODE) {
      console.log('🔧 개발 모드: 목업 데이터 사용')
      await new Promise(resolve => setTimeout(resolve, 1000)) // 1초 대기
      
      // 목업 사용자 데이터
      const mockData = {
        user: {
          id: 'mock_user_123',
          name: 'Test User',
          email: 'test@example.com',
          picture: 'https://via.placeholder.com/100'
        }
      }
      
      const mockTokens = {
        accessToken: 'mock_access_token_' + Date.now(),
        refreshToken: 'mock_refresh_token_' + Date.now()
      }
      
      // 토큰 저장
      sessionStorage.setItem('accessToken', mockTokens.accessToken)
      sessionStorage.setItem('refreshToken', mockTokens.refreshToken)
      localStorage.setItem('user', JSON.stringify(mockData.user))
      
      // AuthStore 업데이트
      await authStore.login(mockData.user, mockTokens)
      
      console.log('🔧 목업 로그인 완료')
      
      // ✅ 목업 모드에서도 리다이렉트 URL 확인
      const redirectUrl = sessionStorage.getItem('redirectAfterLogin')
      if (redirectUrl) {
        console.log('🔄 [GoogleCallback] 목업 - 저장된 리다이렉트 URL로 이동:', redirectUrl)
        sessionStorage.removeItem('redirectAfterLogin')
        router.push(redirectUrl)
      } else {
        console.log('🏠 [GoogleCallback] 목업 - 메인 페이지로 이동')
        router.push('/main')
      }
      return
    }
    
    const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')

    // 실제 백엔드 구글 로그인 API 호출 (프록시를 통해 상대경로 사용)
    const response = await fetch(
      `${API_BASE}/api/oauth/google/login?code=${encodeURIComponent(code)}`,
      { method: 'GET', credentials: 'include' }
    )

    console.log('응답 상태:', response.status)
    console.log('응답 헤더 Content-Type:', response.headers.get('content-type'))
    console.log('응답 URL:', response.url)

    if (!response.ok) {
      // 에러 응답도 텍스트로 읽어서 확인
      const errorText = await response.text()
      console.error(`HTTP error! status: ${response.status}`)
      console.error('에러 응답 내용:', errorText)
      throw new Error(`HTTP error! status: ${response.status}`)
    }

    // Content-Type 확인
    const contentType = response.headers.get('content-type')
    if (!contentType || !contentType.includes('application/json')) {
      const responseText = await response.text()
      console.error('JSON이 아닌 응답을 받았습니다.')
      console.error('Content-Type:', contentType)
      console.error('응답 내용 (처음 500자):', responseText.substring(0, 500))
      throw new Error('서버에서 JSON 응답을 받지 못했습니다. 백엔드 API를 확인해주세요.')
    }

    const data = await response.json()
    console.log('구글 로그인 성공:', data)

    // 응답에서 토큰 확인 (JSON 응답과 헤더에서 모두 확인)
    const authHeader = response.headers.get('Authorization')
    const accessTokenFromJson = data.accessToken
    const accessToken = accessTokenFromJson || (authHeader && authHeader.startsWith('Bearer ') ? authHeader.substring(7) : null)
    
    console.log('Authorization 헤더:', authHeader)
    console.log('JSON에서 accessToken:', accessTokenFromJson)
    console.log('최종 사용할 accessToken:', accessToken)

    // 토큰 저장
    if (accessToken) {
      try {
        // 쿠키 설정 시도 (백엔드에서 이미 Set-Cookie 헤더로 설정하지만 추가로 확인)
        document.cookie = `accessToken=${accessToken}; path=/`
        console.log('accessToken을 쿠키에 설정했습니다.')
      } catch (error) {
        console.error('쿠키 설정 오류:', error)
      }
      
      // sessionStorage에도 저장 (보험용)
      sessionStorage.setItem('accessToken', accessToken)
      console.log('accessToken을 sessionStorage에 저장했습니다.')
      
      // 즉시 확인
      const savedToken = sessionStorage.getItem('accessToken')
      console.log('sessionStorage에서 즉시 확인:', savedToken ? '저장됨' : '실패')
    } else {
      console.warn('accessToken을 찾을 수 없습니다.')
    }

    // 사용자 정보 저장 및 AuthStore 업데이트
    if (data.user) {
      localStorage.setItem('user', JSON.stringify(data.user))
      console.log('사용자 정보를 localStorage에 저장했습니다.')
      console.log('저장된 사용자 정보:', data.user)
      
      // AuthStore에 로그인 상태 업데이트
      const tokens = {
        accessToken: accessToken,
        refreshToken: null // 백엔드에서 refreshToken은 별도로 제공하지 않음
      }
      
      await authStore.login(data.user, tokens)
    }

    console.log('구글 로그인 완료')
    
    // 저장된 데이터 최종 확인
    console.log('최종 확인 - sessionStorage accessToken:', sessionStorage.getItem('accessToken'))
    console.log('최종 확인 - localStorage user:', localStorage.getItem('user'))
    
    // ✅ 로그인 후 리다이렉트 URL 확인
    const redirectUrl = sessionStorage.getItem('redirectAfterLogin')
    if (redirectUrl) {
      console.log('🔄 [GoogleCallback] 저장된 리다이렉트 URL로 이동:', redirectUrl)
      sessionStorage.removeItem('redirectAfterLogin')
      router.push(redirectUrl)
    } else {
      console.log('🏠 [GoogleCallback] 메인 페이지로 이동')
      router.push('/main')
    }

  } catch (error) {
    console.error('구글 로그인 실패:', error)
    router.push('/?error=login_failed')
  }
}

onMounted(() => {
  handleGoogleCallback()
})

onUnmounted(() => {
  isProcessing.value = false
})
</script>

<style scoped>
.callback-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  font-size: 18px;
  background-color: #808080;
  color: white;
  font-family: 'dongle', sans-serif;
}

.callback-modal {
  background-color: #000000;
  padding: 40px;
  border-radius: 25px;
  border: 2px solid white;
  text-align: center;
  min-width: 300px;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.3);
}

.loading-text {
  margin-bottom: 20px;
  font-size: 24px;
  font-weight: bold;
}

.sub-text {
  font-size: 16px;
  opacity: 0.8;
}

/* 로딩 애니메이션 효과 */
.loading-text::after {
  content: '...';
  animation: dots 1.5s steps(4, end) infinite;
}

@keyframes dots {
  0%, 20% {
    color: rgba(255, 255, 255, 0);
    text-shadow: 
      .25em 0 0 rgba(255, 255, 255, 0),
      .5em 0 0 rgba(255, 255, 255, 0);
  }
  40% {
    color: white;
    text-shadow: 
      .25em 0 0 rgba(255, 255, 255, 0),
      .5em 0 0 rgba(255, 255, 255, 0);
  }
  60% {
    text-shadow: 
      .25em 0 0 white,
      .5em 0 0 rgba(255, 255, 255, 0);
  }
  80%, 100% {
    text-shadow: 
      .25em 0 0 white,
      .5em 0 0 white;
  }
}

/* 반응형 디자인 */
@media (max-width: 480px) {
  .callback-modal {
    min-width: 90%;
    padding: 30px 20px;
  }
  
  .loading-text {
    font-size: 20px;
  }
  
  .sub-text {
    font-size: 14px;
  }
}
</style>