<template>
  <div v-if="isOpen" class="modal-overlay" @click="$emit('close')">
    <div class="edit-modal" @click.stop @keydown="handleModalKeyDown" tabindex="0">
      <div class="modal-header">
        <h3>프로필 수정</h3>
        <button class="modal-close-btn" @click="$emit('close')">×</button>
      </div>

      <div class="modal-content">
        <!-- 프로필 사진 -->
        <div class="modal-profile-section">
          <div class="profile-image-container">
            <div class="modal-profile-image">
              <img
                  v-if="previewImage || userInfo.profileImageUrl"
                  :src="previewImage || userInfo.profileImageUrl"
                  alt="프로필"
              />
              <div v-else class="modal-profile-initial">
                {{ userInfo.username ? userInfo.username.charAt(0).toUpperCase() : 'U' }}
              </div>
            </div>
            <input
                type="file"
                ref="fileInput"
                @change="handleFileSelect"
                accept="image/*"
                class="hidden-file-input"
            />
            <button class="upload-btn" @click="triggerFileInput">
              <i class="fas fa-camera"></i>
              사진 변경
            </button>
          </div>
        </div>

        <!-- 입력 필드들 -->
        <div class="modal-form">
          <div class="form-group">
            <label for="username">닉네임</label>
            <input
                type="text"
                id="username"
                name="username"
                :value="editFormData.username"
                @input="handleInput('username', $event.target.value)"
                @keydown="handleInputKeyDown"
                placeholder="닉네임을 입력하세요"
            />
          </div>

          <div class="form-group">
            <label for="email">이메일</label>
            <input
                type="email"
                id="email"
                name="email"
                :value="editFormData.email"
                readonly
                class="readonly-input"
                placeholder="이메일 (변경 불가)"
            />
          </div>
        </div>

        <!-- 버튼들 -->
        <div class="modal-buttons">
          <button class="cancel-btn" @click="$emit('close')">
            취소
          </button>
          <button class="save-btn" @click="handleSave">
            저장
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'

const props = defineProps({
  isOpen: {
    type: Boolean,
    default: false
  },
  userInfo: {
    type: Object,
    required: true
  },
  editFormData: {
    type: Object,
    required: true
  }
})

const emit = defineEmits(['close', 'input-change', 'save', 'upload-image'])

const fileInput = ref(null)
const selectedFile = ref(null)
const previewImage = ref(null)

// 이미지 업로드 제한 용량 (MB)
const MAX_IMAGE_SIZE_MB = 2
const MAX_IMAGE_SIZE_BYTES = MAX_IMAGE_SIZE_MB * 1024 * 1024


const triggerFileInput = () => {
  fileInput.value.click()
}

const handleFileSelect = (event) => {
  const file = event.target.files[0]
  if (!file) return

  // 파일 크기 체크 (2MB 제한)
  if (file.size > MAX_IMAGE_SIZE_BYTES) {
    alert(`파일 크기는 ${MAX_IMAGE_SIZE_MB}MB를 초과할 수 없습니다.`)
    // 선택 취소 및 상태 초기화
    event.target.value = ''
    selectedFile.value = null
    previewImage.value = null

    return
  }

  // 이미지 파일 타입 체크
  if (!file.type.startsWith('image/')) {
    alert('이미지 파일만 업로드 가능합니다.')
    // 선택 취소 및 상태 초기화
    event.target.value = ''
    selectedFile.value = null
    previewImage.value = null

    return
  }

  selectedFile.value = file

  // 이미지 미리보기 생성
  const reader = new FileReader()
  reader.onload = (e) => {
    previewImage.value = e.target.result
  }
  reader.readAsDataURL(file)
}

const handleInput = (name, value) => {
  emit('input-change', name, value)
}

// 개별 입력 필드 키보드 이벤트 처리
const handleInputKeyDown = (e) => {
  // 엔터키로 저장 처리
  if (e.key === 'Enter') {
    e.preventDefault()
    emit('save')
    return
  }
}

// 모달 전체 키보드 이벤트 처리
const handleModalKeyDown = (e) => {
  // 엔터키로 저장 처리
  if (e.key === 'Enter') {
    e.preventDefault()
    handleSave()
    return
  }

  // ESC키로 모달 닫기
  if (e.key === 'Escape') {
    e.preventDefault()
    emit('close')
    return
  }
}

// 저장 처리
const handleSave = () => {
  // 이미지와 함께 저장
  emit('save', selectedFile.value)
}

// 모달이 열리면 포커스를 주어 키보드 이벤트가 작동하도록 함
onMounted(() => {
  setTimeout(() => {
    const modal = document.querySelector('.edit-modal')
    if (modal) {
      modal.focus()
    }
  }, 100)
})
</script>

<style scoped>
/* 모달 오버레이 */
.modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
}

/* 모달 컨테이너 */
.edit-modal {
  background: linear-gradient(135deg, rgba(45, 45, 45, 0.95), rgba(35, 35, 35, 0.95));
  backdrop-filter: blur(10px);
  border-radius: 15px;
  width: 450px;
  max-width: 90vw;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.8);
  border: 1px solid rgba(255, 255, 255, 0.1);
  outline: none; /* 포커스 시 outline 제거 */
}

/* 모달 헤더 */
.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 1.2rem 2rem;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.modal-header h3 {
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

/* 모달 콘텐츠 */
.modal-content {
  padding: 1.5rem 2rem;
}

/* 프로필 사진 섹션 */
.modal-profile-section {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-bottom: 1.5rem;
}

.profile-image-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1rem;
  margin-bottom: 0.5rem;
}

.hidden-file-input {
  display: none;
}

.upload-btn {
  background: linear-gradient(135deg, #583ED2, #6B46C1);
  color: white;
  border: none;
  padding: 0.6rem 1rem;
  border-radius: 8px;
  cursor: pointer;
  font-family: 'dongle', sans-serif;
  font-size: 1.1rem;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  transition: all 0.2s;
}

.upload-btn:hover {
  background: linear-gradient(135deg, #6B46C1, #7C3AED);
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(88, 62, 210, 0.3);
}

.selected-file-name {
  color: #aaa;
  font-size: 0.9rem;
  margin-top: 0.5rem;
  font-family: 'dongle', sans-serif;
}

.modal-profile-image {
  width: 160px;
  height: 160px;
  border-radius: 50%;
  overflow: hidden;
  background: linear-gradient(135deg, #583ED2, #6B46C1);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 0;
  cursor: pointer;
  transition: transform 0.2s;
  border: 2px solid rgba(255, 255, 255, 0.2);
}

.modal-profile-image:hover {
  transform: scale(1.05);
}

.modal-profile-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.modal-profile-initial {
  font-size: 2.4rem;
  color: white;
  font-weight: 700;
  font-family: 'dongle', sans-serif;
}

.profile-image-hint {
  color: #aaa;
  font-size: 1rem;
  text-align: center;
  font-family: 'dongle', sans-serif;
}

/* 폼 스타일 */
.modal-form {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  margin-bottom: 1.5rem;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
}

.form-group label {
  color: white;
  font-weight: 700;
  font-size: 1.2rem;
  font-family: 'dongle', sans-serif;
}

.form-group input {
  padding: 0.8rem 1rem;
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 8px;
  background: rgba(26, 26, 26, 0.8);
  color: white;
  font-size: 1.1rem;
  font-family: 'dongle', sans-serif;
  transition: all 0.2s;
  backdrop-filter: blur(5px);
  width: 100%;
  box-sizing: border-box;
}

.form-group input:focus {
  outline: none;
  border-color: #583ED2;
  box-shadow: 0 0 0 2px rgba(88, 62, 210, 0.2);
  transform: translateY(-1px);
}

.form-group input.readonly-input {
  background: rgba(51, 51, 51, 0.6);
  color: #aaa;
  cursor: not-allowed;
  border-color: rgba(255, 255, 255, 0.1);
}

.form-group input::placeholder {
  color: #777;
}

/* 모달 버튼들 */
.modal-buttons {
  display: flex;
  gap: 1rem;
  justify-content: flex-end;
}

.modal-buttons button {
  padding: 0.8rem 1.5rem;
  border: none;
  border-radius: 8px;
  font-size: 1.1rem;
  font-family: 'dongle', sans-serif;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s;
  min-width: 85px;
}

.cancel-btn {
  background: rgba(102, 102, 102, 0.8);
  color: white;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.cancel-btn:hover {
  background: rgba(119, 119, 119, 0.9);
  transform: translateY(-1px);
}

.save-btn {
  background: linear-gradient(135deg, #583ED2, #6B46C1);
  color: white;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.save-btn:hover {
  background: linear-gradient(135deg, #6B46C1, #7C3AED);
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(88, 62, 210, 0.3);
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .edit-modal {
    width: 95vw;
    margin: 1rem;
  }

  .modal-header {
    padding: 1rem 1.2rem;
  }

  .modal-content {
    padding: 1.2rem;
  }

  .modal-profile-image {
    width: 130px;
    height: 130px;
  }

  .modal-profile-initial {
    font-size: 2rem;
  }

  .modal-buttons {
    flex-direction: column;
    gap: 0.8rem;
  }

  .modal-buttons button {
    width: 100%;
  }
}
</style>
