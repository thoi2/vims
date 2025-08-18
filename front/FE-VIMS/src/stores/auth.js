import { ref, computed } from 'vue'
import { defineStore } from 'pinia'

export const useAuthStore = defineStore('auth', () => {
  // 상태
  const user = ref(null)
  const isAuthenticated = ref(false)
  const loading = ref(true)
  const accessToken = ref(null)
  const refreshToken = ref(null)

  // Computed
  const isLoggedIn = computed(() => isAuthenticated.value && accessToken.value)

  // 쿠키에서 값을 읽는 헬퍼 함수
  const getCookie = (name) => {
    const value = `; ${document.cookie}`
    const parts = value.split(`; ${name}=`)
    if (parts.length === 2) return parts.pop().split(';').shift()
    return null
  }

  // 토큰 가져오기
  const getTokens = () => {
    // 쿠키에서 먼저 확인
    let token = getCookie('accessToken')
    
    if (!token) {
      // sessionStorage에서 확인
      token = sessionStorage.getItem('accessToken')
    }
    
    const refresh = sessionStorage.getItem('refreshToken')
    
    return { accessToken: token, refreshToken: refresh }
  }

  // 토큰 저장
  const setTokens = (access, refresh) => {
    accessToken.value = access
    refreshToken.value = refresh
    
    if (access) {
      sessionStorage.setItem('accessToken', access)
    }
    if (refresh) {
      sessionStorage.setItem('refreshToken', refresh)
    }
  }



  // 인증 상태 확인
  const checkAuth = async (autoRedirect = false, router = null) => {
    loading.value = true
    
    try {
      console.log('인증 상태 확인 중...')
      
      const tokens = getTokens()
      console.log('가져온 토큰:', tokens)
      
      if (!tokens.accessToken) {
        console.log('토큰이 없습니다.')
        await logout()
        
        // 자동 리다이렉트 옵션이 켜져 있으면 로그인 페이지로 이동
        if (autoRedirect && router) {
          console.log('자동 리다이렉트: 로그인 페이지로 이동')
          router.push('/')
        }
        
        return false
      }

      // JWT 형식 검증 (간단한 형식 체크)
      if (tokens.accessToken.split('.').length === 3) {
        console.log('토큰이 유효한 형식입니다.')
        
        // 토큰과 인증 상태 설정
        setTokens(tokens.accessToken, tokens.refreshToken)
        isAuthenticated.value = true
        
        // 사용자 정보 복원 (localStorage에서)
        const userData = localStorage.getItem('user')
        if (userData) {
          user.value = JSON.parse(userData)
        }
        
        return true
      } else {
        console.log('토큰 형식이 올바르지 않습니다.')
        await logout()
        
        // 자동 리다이렉트 옵션이 켜져 있으면 로그인 페이지로 이동
        if (autoRedirect && router) {
          console.log('자동 리다이렉트: 로그인 페이지로 이동')
          router.push('/')
        }
        
        return false
      }
      
    } catch (error) {
      console.error('인증 확인 오류:', error)
      await logout()
      
      // 자동 리다이렉트 옵션이 켜져 있으면 로그인 페이지로 이동
      if (autoRedirect && router) {
        console.log('자동 리다이렉트: 로그인 페이지로 이동')
        router.push('/')
        }
      
      return false
    } finally {
      loading.value = false
    }
  }

  // 로그인
  const login = async (userData, tokens) => {
    try {
      user.value = userData
      setTokens(tokens.accessToken, tokens.refreshToken)
      isAuthenticated.value = true
      
      // 사용자 정보 저장
      localStorage.setItem('user', JSON.stringify(userData))
      
      console.log('로그인 성공:', userData)
      return true
    } catch (error) {
      console.error('로그인 오류:', error)
      return false
    }
  }

  // 로그아웃
  const logout = async () => {
    try {
      console.log('로그아웃 처리 중...')
      
      // 상태 초기화
      user.value = null
      accessToken.value = null
      refreshToken.value = null
      isAuthenticated.value = false
      
      // 저장된 데이터 모두 삭제
      localStorage.removeItem('user')
      sessionStorage.removeItem('accessToken')
      sessionStorage.removeItem('refreshToken')
      sessionStorage.removeItem('processedOAuthCode')
      
      // 쿠키 삭제 (만료 날짜를 과거로 설정)
      document.cookie = 'accessToken=; expires=Thu, 01 Jan 1970 00:00:00 UTC; path=/;'
      
      console.log('로그아웃 완료')
      return true
    } catch (error) {
      console.error('로그아웃 오류:', error)
      return false
    }
  }

  // 토큰 갱신
  const refreshAccessToken = async () => {
    try {
      if (!refreshToken.value) {
        throw new Error('리프레시 토큰이 없습니다.')
      }
      
      // TODO: API 호출로 토큰 갱신
      // const response = await api.refreshToken(refreshToken.value)
      // setTokens(response.accessToken, response.refreshToken)
      
      return true
    } catch (error) {
      console.error('토큰 갱신 실패:', error)
      await logout()
      return false
    }
  }

  // 사용자 정보 업데이트
  const updateUserInfo = (updatedInfo) => {
    user.value = updatedInfo
    localStorage.setItem('user', JSON.stringify(updatedInfo))
  }

  return {
    // 상태
    user,
    isAuthenticated,
    loading,
    accessToken,
    refreshToken,
    
    // Computed
    isLoggedIn,
    
    // 메서드
    checkAuth,
    login,
    logout,
    refreshAccessToken,
    setTokens,
    getTokens,
    updateUserInfo
  }
})