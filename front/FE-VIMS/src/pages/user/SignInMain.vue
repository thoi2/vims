<template>
  <div class="signin-container" :style="{ backgroundImage: `linear-gradient(rgba(0, 0, 0, 0.7), rgba(0, 0, 0, 0.7)), url(${backgroundImage})` }">
    <div class="signin-modal">
      <div class="logo-section">
        <h1 class="logo-text oleo-script">VIM's</h1>
      </div>
      
      <div class="buttons-section">
        <button 
          class="signin-button email-button" 
          @click="handleEmailSignIn"
        >
          E-mail로 로그인
        </button>
        
        <button 
          class="signin-button google-button" 
          @click="handleGoogleLogin"
        >
          <img 
            src="https://upload.wikimedia.org/wikipedia/commons/thumb/c/c1/Google_%22G%22_logo.svg/120px-Google_%22G%22_logo.svg.png" 
            alt="Google" 
            class="google-logo" 
          />
          Google로 로그인
        </button>
        
        <button 
          class="signin-button signup-button" 
          @click="() => router.push('/signup')"
        >
          회원가입
        </button>
      </div>
      
      <div class="footer-text">
        회원가입 후 더 많은 서비스를 이용하세요.
      </div>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import backgroundImage from '@/assets/background.png'
import './signin.css'

const router = useRouter()

const handleEmailSignIn = () => {
  router.push('/login')
}

const handleGoogleLogin = () => {
  // 구글 OAuth 로그인 URL로 리다이렉트
  const googleClientId = '463207407168-ic3e4ved1rnl8efb4jjen83mk53nh4qk.apps.googleusercontent.com'
  const redirectUri = encodeURIComponent(`${window.location.origin}/oauth/google/callback`)
  const googleAuthUrl = `https://accounts.google.com/o/oauth2/v2/auth?client_id=${googleClientId}&redirect_uri=${redirectUri}&response_type=code&scope=email profile`
  
  console.log('구글 로그인 시작, 리다이렉트:', googleAuthUrl)
  window.location.href = googleAuthUrl
}
</script>