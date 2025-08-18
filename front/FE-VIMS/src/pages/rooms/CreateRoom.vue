<template>
  <div v-if="open" class="modal-overlay" @click="closeModal">
    <div class="modal-container" @click.stop>
      <div class="modal-header">
        <h3><i class="fa-regular fa-calendar-minus"></i> 새 회의실 만들기</h3>
        <button @click="closeModal" class="close-button">×</button>
      </div>

      <form @submit.prevent="createRoom" class="modal-body">
        <!-- 기본 정보 -->
        <div class="section">
          <h3><i class="fas fa-edit"></i> 기본 정보</h3>

          <div class="form-group">
            <div class="label-with-counter">
              <label>회의실 제목(필수)</label>
              <span class="char-counter" :class="{ 'char-limit-warning': form.title.length >= 25, 'char-limit-error': form.title.length >= 30 }">
                {{ form.title.length }}/30
              </span>
            </div>
            <input
                v-model="form.title"
                type="text"
                required
                maxlength="30"
                placeholder="회의실 제목을 입력하세요(30자 이내)"
                :disabled="isCreating"
            />
          </div>

          <div class="form-group">
            <div class="label-with-counter">
              <label>설명</label>
              <span class="char-counter" :class="{ 'char-limit-warning': form.description.length >= 170, 'char-limit-error': form.description.length >= 200 }">
                {{ form.description.length }}/200
              </span>
            </div>
            <textarea
                v-model="form.description"
                rows="3"
                maxlength="200"
                placeholder="회의에 대한 간단한 설명을 입력하세요(200자 이내)"
                :disabled="isCreating"
            ></textarea>
          </div>
        </div>
        <h3><i class="fas fa-cog"></i> 회의실 설정</h3>
        <!-- [변경] 코스 여부 영역을 '코스 코드' 단일 입력으로 교체 -->
        <!-- [변경] 코스 코드 입력 영역을 확장: 버튼 + 스크롤 리스트 -->
        <div class="form-group">
          <label>코스 코드 (선택)</label>
          <div style="display:flex; gap:8px; align-items:center;">
            <input
              v-model.trim="form.courseCode"
              type="text"
              maxlength="7"
              placeholder="코스 코드 입력"
              :disabled="isCreating"
  
            />
            <!-- [추가] 내 코스에서 선택 버튼 (로그인 시에만 노출) -->
            <button
              type="button"
               class="btn-cancel" 
              @click="toggleCoursePicker"
              :disabled="isCreating"
              style="white-space:nowrap;"
            >
              내 코스에서 선택
            </button>
          </div>


          <!-- [추가] 코스 선택 드롭다운 -->
          <div
            v-if="showCoursePicker"
            class="course-picker"
            style="margin-top:8px; border:2px solid #e5e7eb; border-radius:8px; background:#000c2b;"
          >
            <div style="display:flex; justify-content:space-between; align-items:center; padding:8px 12px;">
              <strong style="color:#fff;">내 코스 선택</strong>
              <button type="button" class="btn-mini"  @click="showCoursePicker=false">닫기</button>
            </div>

            <!-- [추가] 상태 출력 -->
            <div v-if="isLoadingCourses" style="padding:12px; color:#9ca3af;">코스 목록을 불러오는 중…</div>
            <div v-else-if="coursesError" style="padding:12px; color:#ef4444;">{{ coursesError }}</div>
            <div
              v-else
              style="max-height:180px; overflow-y:auto; border-top:1px solid #1f2937;"
            >
              <!-- [추가] 코스 없음 메시지 -->
              <div v-if="myCourses.length === 0" style="padding:12px; color:#9ca3af;">
                내가 만든 코스가 없습니다.
              </div>

              <!-- [추가] 코스 리스트 (title만 표시, 클릭 시 선택) -->
              <div
                v-for="c in myCourses"
                :key="c.id || c.code || c.courseCode || c.title"
                @click="selectCourse(c)"
                style="padding:10px 12px; cursor:pointer; border-bottom:1px solid #1f2937; color:#fff;"
                class="course-item"
              >
                {{ c.title || '(제목 없음)' }}
              </div>
            </div>
          </div>

          <!-- [추가] 선택/초기화 도움말 -->
          <small v-if="selectedCourseTitle" style="color:#9ca3af; display:block; margin-top:6px;">
            선택된 코스: <strong>{{ selectedCourseTitle }}</strong>
          </small>
        </div>

        <!-- [변경 끝] -->

        <!-- 접근 권한 설정 -->
        <div class="section">
          <h3><i class="fas fa-users"></i> 접근 권한</h3>

          <div class="radio-group">
            <label class="radio-option">
              <input
                  v-model="form.isOpenToEveryone"
                  type="radio"
                  :value="false"
                  :disabled="isCreating"
              />
              <div class="radio-content">
                <div class="radio-title"><i class="fas fa-lock"></i> 회원 전용</div>
                <div class="radio-description">로그인한 사용자만 참여 가능</div>
              </div>
            </label>

            <label class="radio-option">
              <input
                  v-model="form.isOpenToEveryone"
                  type="radio"
                  :value="true"
                  :disabled="isCreating"
              />
              <div class="radio-content">
                <div class="radio-title"><i class="fas fa-globe"></i> 게스트 허용</div>
                <div class="radio-description">링크를 통해 게스트도 참여 가능</div>
              </div>
            </label>
          </div>
        </div>


        <!-- 일정 설정 (선택사항) -->
        <div class="section">
          <h3><i class="fas fa-calendar-alt"></i> 일정 설정 (선택사항)</h3>

          <div class="form-row">
            <div class="form-group">
              <label>시작 시간</label>
              <input
                  v-model="form.scheduledStartTime"
                  type="datetime-local"
                  :disabled="isCreating"
                  @change="updateEndTimeMin"
              />
            </div>

            <div class="form-group">
              <label>종료 시간</label>
              <input
                  v-model="form.scheduledEndTime"
                  type="datetime-local"
                  :disabled="isCreating || !form.scheduledStartTime"
                  :min="getMinEndTimeForDisplay()"
                  @change="validateEndTime"
                  @blur="validateEndTime"
                  :placeholder="form.scheduledStartTime ? '종료 시간을 선택하세요' : '먼저 시작 시간을 선택하세요'"
              />
            </div>
          </div>
        </div>

        <!-- 버튼 영역 -->
        <div class="modal-footer">
          <button type="button" @click="closeModal" class="btn-cancel" :disabled="isCreating">
            취소
          </button>
          <button type="submit" class="btn-create" :disabled="isCreating || !form.title.trim()">
            {{ isCreating ? '생성 중...' : '회의실 생성' }}
          </button>
        </div>
      </form>

      <!-- 에러 메시지 -->
      <div v-if="error" class="error-message">
        {{ error }}
      </div>
    </div>
  </div>

  <!-- ✅ 완전히 수정된 성공 모달 -->
  <div v-if="showSuccessModal" class="modal-overlay" @click="closeSuccessModal">
    <div class="success-modal" @click.stop style="background: white !important; color: #333 !important;">
      <div class="success-icon" style="opacity: 1 !important;">
        <i class="fas fa-check-circle"></i>
      </div>
      <h3 style="color: #059669 !important; opacity: 1 !important;">
        회의실이 생성되었습니다!
      </h3>

      <!-- ✅ 강제 표시 테스트 -->
      <div style="background: #000; color: #0f0; padding: 10px; font-family: monospace; font-size: 12px; margin: 10px 0;">
        <div>🔍 실시간 데이터:</div>
        <div>존재여부: {{ createdRoom ? 'YES' : 'NO' }}</div>
        <div>roomCode: {{ createdRoom && createdRoom.roomCode ? createdRoom.roomCode : 'UNDEFINED' }}</div>
        <div>title: {{ createdRoom && createdRoom.title ? createdRoom.title : 'UNDEFINED' }}</div>
      </div>

      <div class="room-info" style="background: #f8fafc !important; opacity: 1 !important; border: 2px solid #e2e8f0 !important; padding: 20px !important;">
        <div class="info-item" style="opacity: 1 !important; margin-bottom: 15px !important; padding: 10px !important; background: white !important;">
          <label style="color: #374151 !important; opacity: 1 !important; font-weight: bold !important;">회의실 제목:</label>
          <span style="color: #1f2937 !important; opacity: 1 !important; font-weight: bold !important; font-size: 16px !important;">
            {{ createdRoom && createdRoom.title ? createdRoom.title : '[제목 없음]' }}
          </span>
        </div>

        <div class="info-item" style="opacity: 1 !important; margin-bottom: 15px !important; padding: 10px !important; background: white !important;">
          <label style="color: #374151 !important; opacity: 1 !important; font-weight: bold !important;">참여 코드:</label>
          <div style="background: white !important; color: #1f2937 !important; border: 3px solid #3b82f6 !important; opacity: 1 !important; padding: 15px !important; border-radius: 8px !important; margin-top: 8px !important;">
            <span style="color: #1f2937 !important; font-weight: bold !important; font-size: 18px !important; font-family: monospace !important;">
              {{ createdRoom && createdRoom.roomCode ? createdRoom.roomCode : '[코드 없음]' }}
            </span>
            <button @click="copyRoomCode" style="background: #059669 !important; color: white !important; border: none !important; padding: 8px 12px !important; margin-left: 10px !important; border-radius: 4px !important; cursor: pointer !important;">
              <i class="fas fa-copy"></i> 복사
            </button>
          </div>
        </div>

        <div class="info-item" style="opacity: 1 !important; margin-bottom: 15px !important; padding: 10px !important; background: white !important;">
          <label style="color: #374151 !important; opacity: 1 !important; font-weight: bold !important;">참여 링크:</label>
          <div style="background: white !important; color: #1f2937 !important; border: 3px solid #3b82f6 !important; opacity: 1 !important; padding: 15px !important; border-radius: 8px !important; margin-top: 8px !important;">
            <span style="color: #1f2937 !important; font-weight: bold !important; font-size: 14px !important; word-break: break-all !important;">
              {{ generateRoomLink() }}
            </span>
            <button @click="copyRoomLink" style="background: #059669 !important; color: white !important; border: none !important; padding: 8px 12px !important; margin-left: 10px !important; border-radius: 4px !important; cursor: pointer !important;">
              <i class="fas fa-copy"></i> 복사
            </button>
          </div>
        </div>


      </div>

      <div style="display: flex !important; gap: 12px !important; justify-content: center !important; margin-top: 24px !important;">
        <button @click="closeSuccessModal" style="background: #f3f4f6 !important; color: #374151 !important; padding: 12px 24px !important; border: none !important; border-radius: 8px !important; cursor: pointer !important;">
          나중에
        </button>
        <button style="background: #059669 !important; color: white !important; padding: 12px 24px !important; border: none !important; border-radius: 8px !important; cursor: pointer !important;">
          바로 참여
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, nextTick } from 'vue'
import { useAuthStore } from '../../stores/auth.js'
import { useCoursePicker } from '../../composables/useCoursePicker.js' // [추가] 분리한 로직 임포트

const props = defineProps({
  open: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['close', 'room-created'])

const authStore = useAuthStore()
const isCreating = ref(false)
const error = ref('')
const showSuccessModal = ref(false)
const createdRoom = ref(null)
const responseData = ref(null) // ✅ 백엔드 응답 데이터 저장용
const selectedCourseId = ref(null) 
const form = reactive({
  title: '',
  description: '',
  courseCode: '',
  isOpenToEveryone: false,
  maxParticipants: 100,
  isRecordingEnabled: false,
  scheduledStartTime: '',
  scheduledEndTime: ''
})

// 시작 시간이 변경될 때 종료 시간의 최소값 업데이트
const updateEndTimeMin = () => {
  if (form.scheduledStartTime) {
    // 시작 시간보다 최소 1분 후로 설정
    const startTime = new Date(form.scheduledStartTime)
    startTime.setMinutes(startTime.getMinutes() + 1)
    
    const minEndTime = startTime.toISOString().slice(0, 16)
    
    // 현재 종료 시간이 시작 시간보다 빠르면 초기화
    if (form.scheduledEndTime && form.scheduledEndTime <= form.scheduledStartTime) {
      form.scheduledEndTime = ''
    }
    
    return minEndTime
  }
  return ''
}

// 더 정확한 종료 시간 최소값 (초 단위까지 포함)
const getMinEndTimeForDisplay = () => {
  if (form.scheduledStartTime) {
    const startTime = new Date(form.scheduledStartTime)
    startTime.setMinutes(startTime.getMinutes() + 1)
    
    // YYYY-MM-DDTHH:MM 형식으로 반환
    const year = startTime.getFullYear()
    const month = String(startTime.getMonth() + 1).padStart(2, '0')
    const day = String(startTime.getDate()).padStart(2, '0')
    const hours = String(startTime.getHours()).padStart(2, '0')
    const minutes = String(startTime.getMinutes()).padStart(2, '0')
    
    return `${year}-${month}-${day}T${hours}:${minutes}`
  }
  return ''
}

// 종료 시간 실시간 검증
const validateEndTime = () => {
  if (form.scheduledStartTime && form.scheduledEndTime) {
    const startTime = new Date(form.scheduledStartTime)
    const endTime = new Date(form.scheduledEndTime)
    
    if (endTime <= startTime) {
      alert('⚠️ 종료 시간은 시작 시간보다 늦어야 합니다.')
      form.scheduledEndTime = ''
      return false
    }
  }
  return true
}

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

const selectedCourseTitle = ref('')
// [추가] 분리된 Composable 사용
const {
  showCoursePicker,
  isLoadingCourses,
  coursesError,
  myCourses,
  toggleCoursePicker,
  selectCourse
} = useCoursePicker({
  getToken: () => authStore.accessToken,       // [추가] 액세스 토큰 전달
  baseUrl: APPLICATION_SERVER_URL,             // [추가] API Base URL 전달
  onPick: (code, course) => {             // [변경] course도 받아서 제목 저장
    form.courseCode = code
    selectedCourseTitle.value = course?.title || '(제목 없음)'
    selectedCourseId.value = course?.id ?? course?.courseId ?? null // [추가]
  } // [추가] 선택 시 폼에 반영
})





// ✅ computed 대신 함수로 변경
function generateRoomLink() {
  if (!createdRoom.value) {
    return `${window.location.origin}/room?roomcode=NO_ROOM`
  }

  const roomCode = createdRoom.value.roomCode
  if (!roomCode) {
    return `${window.location.origin}/room?roomcode=NO_CODE`
  }

  return `${window.location.origin}/room/${roomCode}`
}


// 🎯 클립보드 공유 (Web Share API)
const shareViaClipboard = async () => {
  if (navigator.share) {
    try {
      await navigator.share({
        title: `회의 초대: ${createdRoom.value?.title}`,
        text: `참여 코드: ${createdRoom.value?.roomCode}`,
        url: generateRoomLink()
      })
    } catch (error) {
      if (error.name !== 'AbortError') {
        console.error('공유 실패:', error)
        copyRoomLink()
      }
    }
  } else {
    copyRoomLink()
  }
}



// ✅ 강화된 createRoom 함수
async function createRoom() {
  if (!authStore.user) {
    error.value = '로그인이 필요합니다'
    return
  }

  // 공백만으로 30자를 채운 경우 체크
  if (form.title.length === 30 && form.title.trim() === '') {
    alert('회의실 제목은 공백만으로 이루어질 수 없습니다.')
    return
  }

  if (form.scheduledStartTime && form.scheduledEndTime) {
    const startTime = new Date(form.scheduledStartTime)
    const endTime = new Date(form.scheduledEndTime)

    if (endTime <= startTime) {
      alert('종료 시간은 시작 시간보다 늦어야 합니다.')
      return
    }
  }

  isCreating.value = true
  error.value = ''

  try {
    const requestBody = {
      title: form.title.trim(),
      description: form.description.trim() || null,
      courseCode: form.courseCode?.trim() ? form.courseCode.trim() : null, //추가
      hostUserId: authStore.user.id,
      participantName: authStore.user.username, // 참가자 이름 추가
      maxParticipants: form.maxParticipants,
      courseId: selectedCourseId.value ?? null, // [추가] 선택된 코스 ID 동봉
      isRecordingEnabled: form.isRecordingEnabled,
      isOpenToEveryone: form.isOpenToEveryone,
      scheduledStartTime: form.scheduledStartTime || null,
      scheduledEndTime: form.scheduledEndTime || null,
      profileImageUrl: authStore.user.profileImageUrl || null // 프로필 이미지 URL 추가
    }

    console.log('📤 [CreateRoom] 요청 전송:', requestBody)

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/create`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      },
      body: JSON.stringify(requestBody)
    })

    console.log('📥 [CreateRoom] 응답 상태:', response.status)

    if (!response.ok) {
      const errorData = await response.json()
      console.error('❌ [CreateRoom] 서버 응답 에러:', errorData)
      throw new Error(errorData.message || '회의실 생성에 실패했습니다')
    }

    const serverResponse = await response.json()
    console.log('🎉 [CreateRoom] 서버 응답:', serverResponse)

    // ✅ 백엔드 응답 구조에 맞게 처리
    // serverResponse = { room: {...}, token: "...", profileImageUrl: "..." }
    const roomData = serverResponse.room || serverResponse
    const token = serverResponse.token
    const profileImageUrl = serverResponse.profileImageUrl
    
    // ✅ 컴포넌트 레벨에 저장
    responseData.value = serverResponse
    
    console.log('🏠 [CreateRoom] 추출된 방 정보:', roomData)
    console.log('🔑 [CreateRoom] LiveKit 토큰:', token)
    console.log('🖼️ [CreateRoom] 프로필 이미지 URL:', profileImageUrl)

    // ✅ 방 정보 설정
    createdRoom.value = roomData

    // ✅ 다음 틱에서 모달 표시
    await nextTick()
    console.log('🔍 [CreateRoom] 모달 표시 전 데이터 확인:', createdRoom.value)

    showSuccessModal.value = true

    // ✅ 한번 더 확인
    setTimeout(() => {
      console.log('🔍 [CreateRoom] 모달 표시 후 데이터 확인:', createdRoom.value)
    }, 100)

    resetForm()
    // ✅ 토큰과 프로필 이미지 URL을 포함하여 전달
    emit('room-created', {
      room: roomData,
      token: token,
      profileImageUrl: profileImageUrl
    })

    // ✅ MainPage에서 자동 이동을 처리하므로 여기서는 emit만 호출
    console.log('✅ [CreateRoom] 방 생성 완료 - MainPage에서 이동 처리')

  } catch (err) {
    console.error('❌ [CreateRoom] 에러:', err)
    error.value = err.message
  } finally {
    isCreating.value = false
  }
}

function resetForm() {
  Object.assign(form, {
    title: '',
    description: '',
    isOpenToEveryone: false,
    maxParticipants: 10,
    isRecordingEnabled: false,
    scheduledStartTime: '',
    scheduledEndTime: '',
    
  })
  selectedCourseId.value = null     // [추가]
  selectedCourseTitle.value = ''
}

function closeModal() {
  if (!isCreating.value) {
    emit('close')
    error.value = ''
    resetForm()
  }
}

function closeSuccessModal() {
  showSuccessModal.value = false
  createdRoom.value = null
  responseData.value = null // ✅ 응답 데이터도 초기화
  emit('close')
}

// ✅ 안전한 복사 함수들
async function copyRoomCode() {
  const roomCode = createdRoom.value?.roomCode
  if (roomCode) {
    try {
      await navigator.clipboard.writeText(roomCode)
      alert(`회의실 코드 "${roomCode}"가 복사되었습니다!`)
    } catch (err) {
      console.error('복사 실패:', err)
      alert('복사에 실패했습니다')
    }
  } else {
    alert('복사할 코드가 없습니다')
  }
}

async function copyRoomLink() {
  const link = generateRoomLink()
  try {
    await navigator.clipboard.writeText(link)
    alert('참여 링크가 복사되었습니다!')
  } catch (err) {
    console.error('복사 실패:', err)
    alert('복사에 실패했습니다')
  }
}

</script>

<style scoped>
/* ✅ 최강력 투명도 해제 */
.success-modal,
.success-modal *,
.success-modal *::before,
.success-modal *::after,
.room-info,
.room-info *,
.info-item,
.info-item *,
.quick-share-section,
.quick-share-section * {
  opacity: 1 !important;
  visibility: visible !important;
}

/* 🎨 커스텀 스크롤바 디자인 */
.modal-container::-webkit-scrollbar {
  width: 8px;
}

.modal-container::-webkit-scrollbar-track {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 10px;
}

.modal-container::-webkit-scrollbar-thumb {
  background: #000C2B;
  border-radius: 10px;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.modal-container::-webkit-scrollbar-thumb:hover {
  background: #1a2b4d;
  box-shadow: 0 0 8px rgba(0, 12, 43, 0.5);
}

.success-modal::-webkit-scrollbar {
  width: 6px;
}

.success-modal::-webkit-scrollbar-track {
  background: #f1f5f9;
  border-radius: 8px;
}

.success-modal::-webkit-scrollbar-thumb {
  background: #000C2B;
  border-radius: 8px;
  border: 1px solid rgba(0, 12, 43, 0.3);
}

.success-modal::-webkit-scrollbar-thumb:hover {
  background: #1a2b4d;
  box-shadow: 0 0 6px rgba(0, 12, 43, 0.4);
}

/* 텍스트 영역 스크롤바 */
.form-group textarea::-webkit-scrollbar {
  width: 6px;
}

.form-group textarea::-webkit-scrollbar-track {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 6px;
}

.form-group textarea::-webkit-scrollbar-thumb {
  background: #000C2B;
  border-radius: 6px;
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.form-group textarea::-webkit-scrollbar-thumb:hover {
  background: #1a2b4d;
  box-shadow: 0 0 4px rgba(0, 12, 43, 0.3);
}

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
  max-width: 600px;
  max-height: 90vh;
  overflow-y: auto;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.3);
}

.success-modal {
  background: #ffffff !important;
  color: #1f2937 !important;
  border-radius: 16px;
  padding: 32px;
  text-align: center;
  min-width: 450px;
  max-width: 550px;
  max-height: 80vh;
  overflow-y: auto;
  z-index: 9999 !important;
  position: relative !important;
}

.modal-header {
  position: relative;
  display: flex;
  justify-content: flex-end;
  align-items: center;
  padding: 24px 32px;
  border-bottom: 1px solid #e5e7eb;
}

.modal-header h3 {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  margin: 0;
  color: #FFFFFF;
  font-size: 1.5rem;
  font-weight: 400;
  font-family: 'dongle',sans-serif;
}

.close-button {
  background: none;
  border: none;
  font-size: 28px;
  color: #6b7280;
  cursor: pointer;
  padding: 4px;
  line-height: 1;
}

.close-button:hover {
  color: #374151;
}

.modal-body {
  padding: 32px;
}

.section {
  margin-bottom: 32px;
}

.section h3 {
  margin: 0 0 16px 0;
  color: #FFFFFF;
  font-size: 1.1rem;
  font-weight: 600;
}

.section h3 i {
  color: #FFFFFF;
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

.label-with-counter {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}

.char-counter {
  font-size: 0.875rem;
  color: #9ca3af;
  font-weight: 400;
  transition: color 0.2s;
}

.char-counter.char-limit-warning {
  color: #f59e0b;
}

.char-counter.char-limit-error {
  color: #ef4444;
  font-weight: 600;
}

.form-group input,
.form-group textarea,
.form-group select {
  width: 100%;
  padding: 12px;
  border: 2px solid #e5e7eb;
  border-radius: 8px;
  font-size: 14px;
  transition: border-color 0.2s, box-shadow 0.2s;
  font-family: inherit;
  background-color: #000c2b;
  color: #FFFFFF;
  color-scheme: dark;
}

.form-group input:focus,
.form-group textarea:focus,
.form-group select:focus {
  outline: none;
  border-color: #3b82f6;
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.1);
}

.form-group input:disabled {
  opacity: 0.6;
  cursor: not-allowed;
  background-color: #1a1a1a;
  border-color: #444;
}

.form-group input:disabled::placeholder {
  color: #666;
}

/* Placeholder 텍스트 색상 설정 */
.form-group input::placeholder,
.form-group textarea::placeholder {
  color: #FFFFFF;
  opacity: 0.7;
}

/* Select 옵션 텍스트 색상 설정 */
.form-group select option {
  background-color: #000c2b;
  color: #FFFFFF;
}

/* datetime-local input 달력 아이콘 색상 설정 */
.form-group input[type="datetime-local"] {
  color-scheme: dark;
}

.form-group input[type="datetime-local"]::-webkit-calendar-picker-indicator {
  cursor: pointer !important;
  opacity: 1 !important;
  background-image: url("data:image/svg+xml,%3csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 20 20' fill='white'%3e%3cpath fill-rule='evenodd' d='M6 2a1 1 0 00-1 1v1H4a2 2 0 00-2 2v10a2 2 0 002 2h12a2 2 0 002-2V6a2 2 0 00-2-2h-1V3a1 1 0 10-2 0v1H7V3a1 1 0 00-1-1zm0 5a1 1 0 000 2h8a1 1 0 100-2H6z' clip-rule='evenodd'/%3e%3c/svg%3e") !important;
  background-size: 16px 16px !important;
  background-repeat: no-repeat !important;
  background-position: center !important;
  width: 20px !important;
  height: 20px !important;
  border-radius: 4px !important;
  margin-left: 8px !important;
  border: none !important;
}

.form-group input[type="date"]::-webkit-calendar-picker-indicator {
  cursor: pointer !important;
  opacity: 1 !important;
  background-image: url("data:image/svg+xml,%3csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 20 20' fill='white'%3e%3cpath fill-rule='evenodd' d='M6 2a1 1 0 00-1 1v1H4a2 2 0 00-2 2v10a2 2 0 002 2h12a2 2 0 002-2V6a2 2 0 00-2-2h-1V3a1 1 0 10-2 0v1H7V3a1 1 0 00-1-1zm0 5a1 1 0 000 2h8a1 1 0 100-2H6z' clip-rule='evenodd'/%3e%3c/svg%3e") !important;
  background-size: 16px 16px !important;
  background-repeat: no-repeat !important;
  background-position: center !important;
  width: 20px !important;
  height: 20px !important;
  border-radius: 4px !important;
  margin-left: 8px !important;
  border: none !important;
}

/* Firefox용 */
.form-group input[type="datetime-local"],
.form-group input[type="date"] {
  color-scheme: light;
}

/* 달력 피커 전체 스타일링 */
.form-group input[type="datetime-local"]::-webkit-datetime-edit {
  color: #FFFFFF;
}

.form-group input[type="datetime-local"]::-webkit-datetime-edit-fields-wrapper {
  background: transparent;
}

.form-group input[type="datetime-local"]::-webkit-datetime-edit-text {
  color: #FFFFFF;
  padding: 0 1px;
}

.form-group input[type="datetime-local"]::-webkit-datetime-edit-month-field,
.form-group input[type="datetime-local"]::-webkit-datetime-edit-day-field,
.form-group input[type="datetime-local"]::-webkit-datetime-edit-year-field,
.form-group input[type="datetime-local"]::-webkit-datetime-edit-hour-field,
.form-group input[type="datetime-local"]::-webkit-datetime-edit-minute-field {
  color: #FFFFFF;
  background: transparent;
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
}

.radio-group {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.radio-option {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  border: 2px solid transparent;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.2s;
  backdrop-filter: none;
  filter: none;
}

.radio-option:hover {
  border-color: #3b82f6;
  background-color: #1e568d;
}

.radio-option input[type="radio"] {
  width: 20px;
  height: 20px;
  margin: 0;
  accent-color: #3b82f6;
}

.radio-option input[type="radio"]:checked + .radio-content .radio-title {
  color: #FFFFFF;
  font-weight: 700;
}

.radio-option input[type="radio"]:checked + .radio-content .radio-description {
  color: #e5e7eb;
}

.radio-option:has(input[type="radio"]:checked) {
  border-color: #FFFFFF;
  background-color: #1e568d;
  backdrop-filter: none;
  filter: none;
}

.radio-option input[type="radio"]:focus {
  outline: none;
  box-shadow: none;
}

.radio-content {
  flex: 1;
}

.radio-title {
  font-weight: 700;
  margin-bottom: 4px;
  color: #FFFFFF;
  font-size: 1rem;
}

.radio-description {
  font-size: 0.875rem;
  color: #d1d5db;
  font-weight: 400;
}

.checkbox-group {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.checkbox-option {
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
  font-weight: 500;
}

.checkbox-option input[type="checkbox"] {
  width: 18px;
  height: 18px;
  accent-color: #3b82f6;
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 32px;
}

.btn-cancel, .btn-create {
  padding: 12px 24px;
  border-radius: 8px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s;
  border: none;
}

.btn-cancel {
  background-color: #f3f4f6;
  color: #374151;
}

.btn-cancel:hover:not(:disabled) {
  background-color: #e5e7eb;
}

.btn-create {
  background-color: #3b82f6;
  color: white;
}

.btn-create:hover:not(:disabled) {
  background-color: #2563eb;
}

.btn-create:disabled, .btn-cancel:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.error-message {
  color: #dc2626;
  background-color: #fef2f2;
  padding: 12px;
  border-radius: 8px;
  margin: 16px 32px;
  text-align: center;
  font-weight: 500;
}

.success-icon {
  font-size: 4rem;
  margin-bottom: 16px;
  color: #059669;
}

.success-icon i {
  color: #059669 !important;
}



@media (max-width: 768px) {
  .modal-container {
    width: 95%;
    margin: 20px;
  }

  .modal-body {
    padding: 20px;
  }

  .form-row {
    grid-template-columns: 1fr;
  }

  .success-modal {
    min-width: auto;
    width: 90%;
  }
}

.btn-mini {
  padding: 4px 8px;
  font-size: 12px;
  line-height: 1.1;
  border-radius: 6px;
  background-color: #334155; /* slate-700 */
  color: #ffffff;
  border: none;
  cursor: pointer;
}
.btn-mini:hover { filter: brightness(1.1); }

/* (선택) 코스 아이템 호버 강조 */
.course-item:hover { background: #1e568d; }
</style>