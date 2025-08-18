<template>
  <div v-if="open" class="modal-overlay" @click="closeModal">
    <div class="modal-container" @click.stop>
      <div class="modal-header">
        <h3><i class="fa-regular fa-calendar-plus"></i>  회의 참여하기</h3>
        <button @click="closeModal" class="close-button">×</button>
      </div>

      <form @submit.prevent="joinMeeting" class="modal-body">
        <div class="form-group">
          <label>회의실 코드 또는 링크</label>
          <input
              v-model="meetingInput"
              type="text"
              required
              placeholder="회의실 코드를 입력하거나 링크를 붙여넣으세요"
              :disabled="isJoining"
          />
          <small>예: ABC123 또는 https://yoursite.com/room?roomcode=ABC123</small>
        </div>

        <div class="modal-footer">
          <button type="button" @click="closeModal" class="btn-cancel">취소</button>
          <button type="submit" class="btn-join" :disabled="!meetingInput.trim() || isJoining">
            {{ isJoining ? '참여 중...' : '참여하기' }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'

const props = defineProps({ open: Boolean })
const emit = defineEmits(['close'])

const router = useRouter()
const meetingInput = ref('')
const isJoining = ref(false)

const extractRoomCode = (input) => {
  // URL에서 roomcode 파라미터 추출
  const urlMatch = input.match(/roomcode=([A-Z0-9]+)/i)
  if (urlMatch) {
    return urlMatch[1]
  }

  // 단순 코드인 경우
  return input.trim().toUpperCase()
}

const joinMeeting = () => {
  const roomCode = extractRoomCode(meetingInput.value)
  if (roomCode) {
    router.push(`/room?roomcode=${roomCode}`)
    emit('close')
  }
}

const closeModal = () => {
  meetingInput.value = ''
  emit('close')
}
</script>

<style scoped>
/* CreateRoom과 동일한 스타일 사용 */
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

.modal-container {
  background: #061E5D;
  border-radius: 16px;
  width: 90%;
  max-width: 500px;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.3);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 24px 32px;
  border-bottom: 1px solid #e5e7eb;
}

.modal-header h3 {
  margin: 0;
  color: #FFFFFF;
  font-size: 1.5rem;
  font-weight: 700;
  font-family: 'dongle',sans-serif;
}

.close-button {
  background: none;
  border: none;
  font-size: 28px;
  color: #FFFFFF;
  cursor: pointer;
}

.modal-body {
  padding: 32px;
}

.form-group {
  margin-bottom: 20px;
}

.form-group label {
  display: block;
  margin-bottom: 8px;
  color: #FFFFFF;
  font-weight: 500;
}

.form-group input {
  width: 100%;
  padding: 12px;
  border: 2px solid #e5e7eb;
  border-radius: 8px;
  font-size: 14px;
  transition: border-color 0.2s, box-shadow 0.2s;
  font-family: inherit;
  background-color: #000c2b;
  color: #FFFFFF;
}


.form-group small {
  color: #6b7280;
  font-size: 12px;
  margin-top: 4px;
  display: block;
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 32px;
}

.btn-cancel, .btn-join {
  padding: 12px 24px;
  border-radius: 8px;
  font-weight: 600;
  cursor: pointer;
  border: none;
}

.btn-cancel {
  background-color: #f3f4f6;
  color: #374151;
}

.btn-join {
  background-color: #583ED2;
  color: white;
}

.btn-join:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>

