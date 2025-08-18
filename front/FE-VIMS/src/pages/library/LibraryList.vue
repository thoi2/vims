
<script setup>
import { computed, onMounted } from 'vue'
import { useAuthStore } from '@/stores/auth'
import NavigationBar from '@/components/main/NavigationBar.vue'
import RecordingList from '@/components/recordings/recordingList.vue'

// AuthStore 사용
const authStore = useAuthStore()

// 사용자 ID 가져오기
const userId = computed(() => {
  return authStore.user?.userId || authStore.user?.id
})

// 컴포넌트 마운트 시 인증 확인
onMounted(async () => {
  await authStore.checkAuth(true)
})
</script>

<template>
  <div class="library-page">
    <NavigationBar />
    <RecordingList :userId="userId" />
  </div>
</template>


<style scoped>
.library-page {
  min-height: 100vh;
  background-color: #1a1a1a;
  color: white;
}
</style>