<template>
  <div class="profile-page">
    <NavigationBar />

    <!-- 로딩 중 표시 -->
    <div v-if="loading" class="loading-container">
      <div>로딩 중...</div>
    </div>

    <!-- 메인 콘텐츠 -->
    <div v-else-if="isAuthenticated && userInfo" class="profile-content">
      <div class="left-section">
        <h2>My Profile</h2>
        <div class="profile-card">
          <div class="profile-image">
            <img
                v-if="userInfo.profileImageUrl"
                :src="userInfo.profileImageUrl + (authStore.user && authStore.user.updatedAt ? ('?v=' + new Date(authStore.user.updatedAt).getTime()) : '')"
                alt="프로필"
            />
            <div v-else class="profile-initial">
              {{ userInfo.username ? userInfo.username.charAt(0).toUpperCase() : 'U' }}
            </div>
          </div>
          <div class="profile-info">
            <div class="profile-edit-button" @click="openEditModal">
              <i class="fas fa-edit"></i>
            </div>
            <div class="user-name">{{ userInfo.username }}</div>
            <div class="user-email">{{ userInfo.email }}</div>
          </div>
        </div>
      </div>

<!--      <div class="right-section">-->
<!--        <h2>My Video</h2>-->
<!--        <div class="video-list">-->
<!--          <div class="video-item">-->
<!--            <div class="video-thumbnail">-->
<!--              <div class="thumbnail-text">Introduction to Economics</div>-->
<!--            </div>-->
<!--            <div class="video-details">-->
<!--              <h3>First Video</h3>-->
<!--              <p class="video-date">2025-08-01</p>-->
<!--              <p class="video-description">The explanation of the first video</p>-->
<!--            </div>-->
<!--          </div>-->

<!--          <div class="video-item">-->
<!--            <div class="video-thumbnail lecture">-->
<!--              <div class="thumbnail-text">Lecture</div>-->
<!--            </div>-->
<!--            <div class="video-details">-->
<!--              <h3>Second Video</h3>-->
<!--              <p class="video-date">2025-08-01</p>-->
<!--              <p class="video-description">The explanation of the second video</p>-->
<!--            </div>-->
<!--          </div>-->
<!--        </div>-->
      </div>

    <!-- 프로필 수정 모달 -->
    <ProfileEditModal
        v-if="showEditModal"
        :isOpen="showEditModal"
        :userInfo="userInfo"
        :editFormData="editFormData"
        @close="closeEditModal"
        @input-change="handleEditInputChange"
        @save="handleSaveProfile"
    />
  </div>
</template>

<script setup>
import { ref, onMounted, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth.js'
import NavigationBar from '@/components/main/NavigationBar.vue'
import ProfileEditModal from '@/components/profile/ProfileEditModal.vue'
import './Profile.css'

// 이미지 업로드 제한 용량 (MB)
const MAX_IMAGE_SIZE_MB = 2
const MAX_IMAGE_SIZE_BYTES = MAX_IMAGE_SIZE_MB * 1024 * 1024


const router = useRouter()
const authStore = useAuthStore()

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// Reactive data
const isAuthenticated = ref(false)
const loading = ref(true)
const userInfo = ref(null)
const showEditModal = ref(false)
const editFormData = ref({
  username: '',
  email: ''
})

// store의 user 상태를 구독
const storeUser = computed(() => authStore.user)

// store의 user 상태가 변경될 때마다 userInfo 업데이트
watch(storeUser, (newUser) => {
  if (newUser && userInfo.value) {
    userInfo.value = { ...newUser }
  }
}, { deep: true })

// 쿠키에서 값을 읽는 헬퍼 함수
const getCookie = (name) => {
  const value = `; ${document.cookie}`
  const parts = value.split(`; ${name}=`)
  if (parts.length === 2) return parts.pop().split(';').shift()
  return null
}

// 토큰 검증 및 유저 정보 가져오기
const checkAuthAndGetUserInfo = async () => {
  // AuthStore에서 인증 상태 확인
  const isValid = await authStore.checkAuth(true, router)

  if (!isValid) {
    return
  }

  try {
    // 토큰 가져오기
    let accessToken = getCookie('accessToken')
    if (!accessToken) {
      accessToken = sessionStorage.getItem('accessToken')
    }

    if (!accessToken) {
      console.log('토큰이 없습니다. 로그인 페이지로 이동합니다.')
      await authStore.logout()
      router.push('/')
      return
    }

    isAuthenticated.value = true

    // 유저 정보 가져오기
    const response = await fetch(`${APPLICATION_SERVER_URL}api/users/me/info`, {
      headers: {
        'Authorization': `Bearer ${accessToken}`
      },
      credentials: 'include'
    })

    if (response.ok) {
      const data = await response.json()
      // 최신 유저 정보를 store에도 반영하여 전역(네비게이션 등) 동기화
      authStore.updateUserInfo(data)
      userInfo.value = data
    } else {
      throw new Error('Failed to fetch user info')
    }
  } catch (error) {
    console.error('인증 또는 유저 정보 조회 오류:', error)
    await authStore.logout()
    router.push('/')
  } finally {
    loading.value = false
  }
}

// 프로필 수정 모달 열기
const openEditModal = () => {
  editFormData.value = {
    username: userInfo.value.username || '',
    email: userInfo.value.email || ''
  }
  showEditModal.value = true
}

// 프로필 수정 모달 닫기
const closeEditModal = () => {
  showEditModal.value = false
  editFormData.value = {
    username: '',
    email: ''
  }
}

// 폼 데이터 변경 핸들러
const handleEditInputChange = (name, value) => {
  editFormData.value[name] = value
}

// 프로필 수정 저장
const handleSaveProfile = async (selectedFile) => {
  try {
    // 토큰 가져오기
    let accessToken = getCookie('accessToken')
    if (!accessToken) {
      accessToken = sessionStorage.getItem('accessToken')
    }

    if (!accessToken) {
      alert('로그인이 필요합니다.')
      router.push('/')
      return
    }

    let hasChanges = false
    let updatedUserInfo = { ...userInfo.value }

    // 닉네임 변경 처리
    if (editFormData.value.username !== userInfo.value.username) {
      // 닉네임 유효성 검사
      if (!editFormData.value.username.trim()) {
        alert('닉네임을 입력해주세요.')
        return
      }

      // API 호출 (OAuth 사용자용 - 비밀번호 없이)
      const response = await fetch(`${APPLICATION_SERVER_URL}api/users/me/username/change`, {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${accessToken}`
        },
        credentials: 'include',
        body: JSON.stringify({
          userName: editFormData.value.username
        })
      })

      if (response.ok) {
        updatedUserInfo.username = editFormData.value.username
        // 변경 시각 기록 (이미지 캐시 무효화 등 용도)
        updatedUserInfo.updatedAt = new Date().toISOString()
        hasChanges = true
      } else {
        const errorText = await response.text()
        alert(errorText || '닉네임 변경에 실패했습니다.')
        return
      }
    }

    // 프로필 이미지 변경 처리
    if (selectedFile) {
      // 업로드 전 서버 전송 직전에도 파일 크기 재검증 (이중 방어)
      if (selectedFile.size > MAX_IMAGE_SIZE_BYTES) {
        alert(`파일 크기는 ${MAX_IMAGE_SIZE_MB}MB를 초과할 수 없습니다.`)
        return
      }

      const formData = new FormData()
      formData.append('file', selectedFile)

      const imageResponse = await fetch(`${APPLICATION_SERVER_URL}api/users/me/profile/change`, {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${accessToken}`
        },
        credentials: 'include',
        body: formData
      })

      if (imageResponse.ok) {
        const imageData = await imageResponse.json()
        console.log('이미지 업로드 응답:', imageData)

        // 응답 구조에 따라 이미지 URL 설정
        const imageUrl = imageData.imageUrl || imageData.url || imageData.profileImageUrl
        if (imageUrl) {
          updatedUserInfo.profileImageUrl = imageUrl
          // 변경 시각 기록 (이미지 캐시 무효화 등 용도)
          updatedUserInfo.updatedAt = new Date().toISOString()
          hasChanges = true
          console.log('업데이트된 userInfo:', updatedUserInfo)
        } else {
          console.error('이미지 URL을 찾을 수 없습니다:', imageData)
          alert('이미지 URL을 받지 못했습니다.')
          return
        }
      } else {
        const errorText = await imageResponse.text()
        alert(errorText || '프로필 이미지 변경에 실패했습니다.')
        return
      }
    }

    if (hasChanges) {
      // store 업데이트
      authStore.updateUserInfo(updatedUserInfo)

      // userInfo도 직접 업데이트
      userInfo.value = { ...updatedUserInfo }

      console.log('최종 업데이트된 userInfo:', userInfo.value)
      console.log('Store의 user 상태:', authStore.user)

      showEditModal.value = false
    } else {
      alert('변경사항이 없습니다.')
    }
  } catch (error) {
    console.error('프로필 업데이트 오류:', error)
    alert('서버 오류가 발생했습니다.')
  }
}

// Lifecycle
onMounted(() => {
  checkAuthAndGetUserInfo()
})
</script>
