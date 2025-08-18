<script setup>
import { RouterView } from 'vue-router'
import { watch } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { useNotifStream } from '@/stores/notifStream'

// 스토어
const auth = useAuthStore()
const stream = useNotifStream()

// 앱 시작 시 & 로그인/로그아웃 시 동작
watch(
  () => auth.isAuthenticated,
  (loggedIn) => {
    if (loggedIn) {
      stream.connect()       // 쿠키 세션이면 이걸로 OK
      // JWT만 쓰는 환경이면 서버에서 ?access_token 허용해야 함 (이미 반영)
    } else {
      stream.reset()
    }
  },
  { immediate: true }
)
</script>

<template>
  <RouterView />
</template>

<style>
/* 기본 브라우저 스타일 리셋 */
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
  font-family: 'dongle', sans-serif;
}

html, body {
  width: 100%;
  height: 100%;
  overflow-x: hidden; /* 가로 스크롤 방지 */
  font-family: 'dongle', sans-serif;
}

#app {
  width: 100%;
  min-height: 100vh;
}

/* 제목이나 특별한 텍스트용 */
.oleo-script {
  font-family: 'Oleo Script', cursive;
}
</style>
