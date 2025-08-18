<script setup>
import ShareModal from './ShareModal.vue'
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../../stores/auth.js'

// Props 정의 - 🆕 녹화 관련 props 추가
const props = defineProps({
  room: Object,
  participantName: String,
  roomName: String,
  remoteParticipantsCount: Number,
  // ✅ 마이크 상태 prop 추가
  isMicEnabled: {
    type: Boolean,
    default: false
  },
  // 🆕 녹화 관련 props
  isRecording: {
    type: Boolean,
    default: false
  },
  recordingError: {
    type: String,
    default: ''
  },
  isHost: {
    type: Boolean,
    default: false
  },
  isScreenSharing: {
    type: Boolean,
    default: false
  },
  isChatOpen: {
    type: Boolean,
    default: false
  }
})

// Events 정의 - 🆕 녹화 이벤트 추가
const emit = defineEmits([
  'leave-room',
  'toggle-chat',
  'toggle-screen-share',
  'layout-changed',
  'toggle-recording',  // 🆕 녹화 토글 이벤트
  'mic-state-changed'  // ✅ 마이크 상태 변경 이벤트 추가
])

// 기본 변수들
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
// ✅ 마이크 상태 관리 (기본값을 true로 변경)
const isMicEnabled = ref(true);
const isCameraEnabled = ref(true)
const currentLayout = ref('top-bottom')

// ✅ 마이크 상태 prop 동기화
watch(() => props.isMicEnabled, (newValue) => {
  isMicEnabled.value = newValue;
});
const showShareModal = ref(false)
const isLeavingRoom = ref(false) // ✅ 나가기 진행 상태 추가
const hasNewChatMessage = ref(false) // ✅ 새 채팅 메시지 알림 상태

const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// 레이아웃 옵션들
const layoutOptions = [
  {
    id: 'top-bottom',
    name: '기본 레이아웃',
    icon: 'fas fa-bars', // 📱 → 모바일/세로 레이아웃
    description: '주발표자 위쪽'
  },
  {
    id: 'bottom-top',
    name: '역순 레이아웃',
    icon: 'fas fa-sync-alt', // 🔄 → 교환/역순
    description: '주발표자 아래쪽'
  },
  {
    id: 'left-right',
    name: '가로 레이아웃',
    icon: 'fas fa-columns', // 📺 → TV/가로 화면
    description: '주발표자 왼쪽'
  },
  {
    id: 'main-only',
    name: '집중 모드',
    icon: 'fas fa-compress-arrows-alt', // 🎯 → 타겟/집중
    description: '주발표자만'
  }
]

// ========== 유틸리티 함수들 ==========
function getCurrentRoomCode() {
  const code = route.query.roomcode || route.params.roomCode
  return code || '[코드 없음]'
}

function getRoomLink() {
  const code = getCurrentRoomCode()
  if (code === '[코드 없음]') {
    return '[링크 생성 불가]'
  }
  return `${window.location.origin}/room?roomcode=${code}`
}

// ========== 🆕 녹화 관련 함수들 ==========
function handleToggleRecording() {
  if (!props.isHost) {
    alert('녹화는 방장만 시작/중지할 수 있습니다.')
    return
  }
  
  if (props.recordingError) {
    alert('녹화 오류가 발생했습니다. 잠시 후 다시 시도해주세요.')
    return
  }
  
  console.log('🎬 [ControlPanel] 녹화 토글 요청:', props.isRecording ? '중지' : '시작')
  emit('toggle-recording')
}

// ========== 공유 기능들 ==========
const shareRoom = () => {
  showShareModal.value = true
}

const closeShareModal = () => {
  showShareModal.value = false
}

const copyRoomLink = async () => {
  try {
    const link = getRoomLink()
    if (link !== '[링크 생성 불가]') {
      await navigator.clipboard.writeText(link)
      alert('회의실 링크가 복사되었습니다!')
    } else {
      alert('링크를 생성할 수 없습니다')
    }
  } catch (error) {
    console.error('링크 복사 실패:', error)
    alert('복사에 실패했습니다')
  }
}

const copyRoomCode = async () => {
  try {
    const code = getCurrentRoomCode()
    if (code !== '[코드 없음]') {
      await navigator.clipboard.writeText(code)
      alert('회의실 코드가 복사되었습니다!')
    } else {
      alert('복사할 코드가 없습니다')
    }
  } catch (error) {
    console.error('코드 복사 실패:', error)
    alert('복사에 실패했습니다')
  }
}

const shareViaEmail = () => {
  const code = getCurrentRoomCode()
  const link = getRoomLink()

  if (code === '[코드 없음]') {
    alert('공유할 정보가 없습니다')
    return
  }

  const subject = encodeURIComponent(`회의 초대: ${props.roomName}`)
  const body = encodeURIComponent(`
회의에 초대되었습니다!

회의실: ${props.roomName}
참여 코드: ${code}
참여 링크: ${link}

링크를 클릭하거나 코드를 입력하여 참여하세요.
  `)

  window.open(`mailto:?subject=${subject}&body=${body}`)
}

const shareViaWebShare = async () => {
  const code = getCurrentRoomCode()
  const link = getRoomLink()

  if (code === '[코드 없음]') {
    alert('공유할 정보가 없습니다')
    return
  }

  if (navigator.share) {
    try {
      await navigator.share({
        title: `회의 초대: ${props.roomName}`,
        text: `참여 코드: ${code}`,
        url: link
      })
    } catch (error) {
      if (error.name !== 'AbortError') {
        copyRoomLink()
      }
    }
  } else {
    copyRoomLink()
  }
}

// ========== 미디어 컨트롤 기능들 ==========
async function toggleMicrophone() {
  if (!props.room?.localParticipant) return

  try {
    if (isMicEnabled.value) {
      // 마이크 비활성화 - LiveKit의 setMicrophoneEnabled만 사용
      await props.room.localParticipant.setMicrophoneEnabled(false)
      console.log('🔇 [ControlPanel] 마이크 비활성화됨');
    } else {
      // 마이크 활성화 - LiveKit의 setMicrophoneEnabled만 사용
      await props.room.localParticipant.setMicrophoneEnabled(true)
      console.log('🔊 [ControlPanel] 마이크 활성화됨');
    }
    isMicEnabled.value = !isMicEnabled.value
    emit('mic-state-changed', isMicEnabled.value) // 마이크 상태 변경 이벤트 발생
  } catch (error) {
    console.error('❌ [ControlPanel] 마이크 토글 오류:', error)
  }
}

async function toggleCamera() {
  if (!props.room?.localParticipant) return

  try {
    if (isCameraEnabled.value) {
      await props.room.localParticipant.setCameraEnabled(false)
    } else {
      await props.room.localParticipant.setCameraEnabled(true)
    }
    isCameraEnabled.value = !isCameraEnabled.value
  } catch (error) {
    console.error('카메라 토글 오류:', error)
  }
}

function handleScreenShare() {
  emit('toggle-screen-share')
}

function handleChat() {
  // 채팅을 열면 알림 상태 초기화
  hasNewChatMessage.value = false
  emit('toggle-chat')
}

function changeLayout(layoutId) {
  currentLayout.value = layoutId
  emit('layout-changed', layoutId)
}

// ========== 나가기 기능 ==========
async function handleLeaveRoom() {
  if (isLeavingRoom.value) return

  console.log('👋 [ControlPanel] 회의실 나가기 시작...')
  isLeavingRoom.value = true

  try {
    if (showShareModal.value) {
      showShareModal.value = false
    }

    window.isLeavingRoom = true
    emit('leave-room')

  } catch (error) {
    console.error('❌ [ControlPanel] 나가기 처리 오류:', error)
    
    // 에러 발생 시에도 강제 리다이렉트
    window.location.href = '/main'
  }
}

// ✅ 호스트 여부 확인 (LiveKit 토큰의 video.roomCreate 권한 확인)
async function checkIfCurrentUserIsHost() {
  try {
    // URL에서 LiveKit 토큰 추출
    const urlParams = new URLSearchParams(window.location.search)
    const livekitToken = urlParams.get('token')
    
    if (!livekitToken) return false

    // LiveKit 토큰 디코딩 (JWT 형식)
    const tokenParts = livekitToken.split('.')
    if (tokenParts.length !== 3) return false
    
    const payload = JSON.parse(atob(tokenParts[1]))
    
    // video.roomCreate 권한 확인
    if (payload.video && payload.video.roomCreate === true) {
      console.log('✅ [ControlPanel] LiveKit 토큰에서 호스트 권한 확인됨')
      return true
    }
    
    return false
  } catch (error) {
    console.error('❌ [ControlPanel] LiveKit 토큰에서 호스트 권한 확인 실패:', error)
    return false
  }
}

// ✅ 호스트로 방 삭제 (REST API)
async function deleteRoomAsHost() {
  try {
    const headers = {
      'Content-Type': 'application/json',
      'Authorization': `Bearer ${authStore.accessToken}`
    }

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/room/${getCurrentRoomCode()}`, {
      method: 'DELETE',
      headers: headers
    })

    if (response.ok) {
      console.log('✅ [ControlPanel] 호스트 방 삭제 완료')
    } else {
      console.error('❌ [ControlPanel] 방 삭제 실패:', response.status)
    }
  } catch (error) {
    console.error('❌ [ControlPanel] 방 삭제 API 호출 실패:', error)
  }
}

// ✅ 일반 참가자 나가기 (REST API)
async function callLeaveRoomAPI() {
  try {
    console.log('📝 [ControlPanel] 참가자 나가기 기록 중...')

    const headers = {
      'Content-Type': 'application/json'
    }

    if (authStore.accessToken) {
      headers.Authorization = `Bearer ${authStore.accessToken}`
    }

    const requestBody = {
      roomCode: getCurrentRoomCode(),
      participantName: props.participantName
    }

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/leave`, {
      method: 'POST',
      headers: headers,
      body: JSON.stringify(requestBody)
    })

    if (response.ok) {
      const result = await response.json()
      console.log('✅ [ControlPanel] 나가기 기록 완료:', result)
    } else {
      console.warn('⚠️ [ControlPanel] 나가기 기록 실패:', response.status)
    }
  } catch (error) {
    console.warn('⚠️ [ControlPanel] 나가기 기록 오류:', error)
  }
}

// ✅ 완전한 스트림 정리 (LiveKit Room 연결 해제)
async function performCompleteStreamCleanup() {
  try {
    if (!props.room) return

    console.log('🧹 [ControlPanel] 완전한 스트림 정리 시작...')

    // ✅ 1. 로컬 참가자 트랙 모든 정리
    if (props.room.localParticipant) {
      const allTracks = [
        ...Array.from(props.room.localParticipant.videoTracks.values()),
        ...Array.from(props.room.localParticipant.audioTracks.values()),
        ...Array.from(props.room.localParticipant.screenShareTracks || [])
      ]

      console.log(`📹 [ControlPanel] 정리할 트랙 수: ${allTracks.length}`)

      // 각 트랙 개별 정리
      for (const publication of allTracks) {
        if (publication.track) {
          try {
            console.log(`🛑 [ControlPanel] 트랙 정리: ${publication.track.kind}`)

            // 트랙 중지
            publication.track.stop()

            // Room이 연결된 상태라면 unpublish
            if (props.room.state === 'connected') {
              await props.room.localParticipant.unpublishTrack(publication.track)
            }

            // MediaStreamTrack도 완전히 중지
            if (publication.track.mediaStreamTrack) {
              publication.track.mediaStreamTrack.stop()
            }

          } catch (trackError) {
            console.warn(`⚠️ [ControlPanel] 개별 트랙 정리 오류:`, trackError)
          }
        }
      }

      // ✅ 2. DOM의 모든 미디어 요소 정리
      const mediaElements = document.querySelectorAll('video, audio')
      mediaElements.forEach((element, index) => {
        if (element.srcObject) {
          const stream = element.srcObject
          if (stream && stream.getTracks) {
            stream.getTracks().forEach(track => {
              console.log(`🔇 [ControlPanel] DOM 트랙 정지: ${track.kind}`)
              track.stop()
            })
          }
          element.srcObject = null
          element.load() // 요소 리로드
        }
      })

      console.log(`✅ [ControlPanel] ${mediaElements.length}개 DOM 미디어 요소 정리 완료`)
    }

    // ✅ 3. Room 연결 완전 해제
    if (props.room.state === 'connected') {
      console.log('🔌 [ControlPanel] LiveKit Room 연결 해제...')
      await props.room.disconnect()
      console.log('✅ [ControlPanel] LiveKit 연결 해제 완료')
    }

  } catch (error) {
    console.error('❌ [ControlPanel] 스트림 정리 중 오류:', error)
  }
}

// ✅ 채팅 메시지 감지 및 알림 처리
function setupChatNotifications() {
  if (!props.room) return

  // LiveKit 데이터 수신 이벤트 리스너
  props.room.on('dataReceived', (payload, participant) => {
    try {
      const decoder = new TextDecoder()
      const dataString = decoder.decode(payload)
      const data = JSON.parse(dataString)

      // 자신이 보낸 메시지가 아니고, 채팅 메시지이며, 채팅창이 닫혀있을 때만 알림
      if (participant.identity !== props.room.localParticipant.identity && 
          (data.type === 'public_chat' || data.type === 'private_chat') &&
          !props.isChatOpen) {
        hasNewChatMessage.value = true
        console.log('💬 [ControlPanel] 새 채팅 메시지 알림 활성화')
      }
    } catch (error) {
      // 채팅이 아닌 다른 데이터일 수 있으므로 에러를 조용히 처리
    }
  })
}

// ✅ 채팅창이 열렸을 때 알림 초기화
function resetChatNotification() {
  if (props.isChatOpen) {
    hasNewChatMessage.value = false
  }
}

onMounted(() => {
  setupChatNotifications()
})

// ✅ isChatOpen prop 변화 감지
watch(() => props.isChatOpen, (newVal) => {
  if (newVal) {
    hasNewChatMessage.value = false
  }
})
</script>

<template>
  <div class="control-panel">
    <!-- 나가기 진행 중 오버레이 -->
    <div v-if="isLeavingRoom" class="leaving-overlay">
      <div class="leaving-content">
        <div class="loading-spinner"></div>
        <h4>나가는 중...</h4>
        <p>스트림 정리 및 연결 해제 중입니다</p>
      </div>
    </div>

    <!-- 룸 정보 섹션 -->
    <div class="room-info-section">
      <div class="room-details">
        <h3 class="room-name">{{ roomName }}</h3>
        <p class="participant-info">{{ participantName }}
        <div v-if="isHost" class="host-badge">
          <i class="fa-solid fa-crown"></i> 방장
        </div>
        </p>
        <p class="participant-info">참가자: {{ remoteParticipantsCount  + 1 }}명</p>
        <!-- 🆕 녹화 상태 표시 -->
        <div v-if="isRecording" class="recording-status-info">
          <div class="recording-indicator-mini">
            <div class="recording-dot-mini"></div>
            <span class="recording-text-mini">녹화 중</span>
          </div>
        </div>

        <!-- 🆕 호스트 배지 -->
      </div>
    </div>

    <!-- 레이아웃 선택 토글 -->
    <div class="layout-section">
      <div class="layout-toggle">
        <div
            v-for="layout in layoutOptions"
            :key="layout.id"
            @click="changeLayout(layout.id)"
            :class="['layout-option', { 'active': currentLayout === layout.id }]"
            :title="layout.description"
        >
          <i :class="layout.icon + ' layout-icon'"></i>
          <span class="layout-name">{{ layout.name }}</span>
        </div>
      </div>
    </div>

    <!-- 컨트롤 버튼들 -->
    <div class="controls-section">
      <div class="controls-group">
        <!-- 마이크 토글 -->
        <button
            @click="toggleMicrophone"
            :class="['control-btn', 'mic-btn', { 'disabled': !isMicEnabled }]"
            :title="isMicEnabled ? '마이크 끄기' : '마이크 켜기'"
            :disabled="isLeavingRoom"
        >
          <i :class="isMicEnabled ? 'fas fa-microphone' : 'fas fa-microphone-slash'"></i>
        </button>

        <!-- 카메라 토글 -->
        <button
            @click="toggleCamera"
            :class="['control-btn', 'camera-btn', { 'disabled': !isCameraEnabled }]"
            :title="isCameraEnabled ? '카메라 끄기' : '카메라 켜기'"
            :disabled="isLeavingRoom"
        >
          <i :class="isCameraEnabled ? 'fas fa-video' : 'fas fa-video-slash'"></i>
        </button>

        <!-- 🆕 녹화 버튼 (호스트만 표시) -->
        <button
            v-if="isHost"
            @click="handleToggleRecording"
            :class="[
              'control-btn', 
              'recording-btn', 
              { 
                'recording': isRecording,
                'error': recordingError,
                'disabled': !!recordingError
              }
            ]"
            :title="isRecording ? '녹화 중지' : '녹화 시작'"
            :disabled="isLeavingRoom || !!recordingError"
        >
          <i v-if="!isRecording" class="fas fa-circle"></i>
          <i v-else class="fas fa-stop"></i>
          <!-- 🆕 녹화 중일 때 펄스 효과 -->
          <div v-if="isRecording" class="recording-pulse"></div>
        </button>

        <!-- 화면 공유 -->
        <button
            @click="handleScreenShare"
            :class="['control-btn', 'screen-share-btn', { 'sharing': isScreenSharing }]"
            :title="isScreenSharing ? '화면 공유 중단' : '화면 공유'"
            :disabled="isLeavingRoom"
        >
          <i :class="isScreenSharing ? 'fas fa-stop' : 'fas fa-desktop'"></i>
        </button>

        <!-- 공유 버튼 -->
        <button
            @click="shareRoom"
            class="control-btn share-btn"
            title="회의실 공유"
            :disabled="isLeavingRoom"
        >
          <i class="fas fa-share-alt"></i>
        </button>

        <!-- 채팅 토글 -->
        <button
            @click="handleChat"
            class="control-btn chat-btn"
            title="채팅"
            :disabled="isLeavingRoom"
        >
          <div class="chat-btn-content">
            <i class="fas fa-comment"></i>
            <span v-if="hasNewChatMessage" class="chat-notification-dot"></span>
          </div>
        </button>

        <!-- 나가기 버튼 -->
        <button
            @click="handleLeaveRoom"
            :class="['control-btn', 'leave-btn', { 'leaving': isLeavingRoom, 'host': isHost }]"
            :title="isLeavingRoom ? '나가는 중...' : (isHost ? '회의 종료하기' : '회의실 나가기')"
            :disabled="isLeavingRoom"
        >
          <i v-if="!isLeavingRoom" class="fas fa-phone-slash"></i>
          <div v-else class="mini-spinner"></div>
          <span class="leave-text">{{ isLeavingRoom ? '나가는 중...' : (isHost ? '회의 종료' : '나가기') }}</span>
        </button>
      </div>
    </div>

    <!-- 🆕 녹화 오류 표시 -->
    <div v-if="recordingError" class="recording-error-toast">
      <i class="fas fa-exclamation-triangle"></i>
      <span>녹화 오류: {{ recordingError }}</span>
    </div>

    <!-- 빈 공간 -->
    <div class="spacer-section"></div>

    <!-- 공유 모달 (분리된 컴포넌트) -->
    <ShareModal
      :open="showShareModal && !isLeavingRoom"
      :roomName="roomName"
      :roomCode="getCurrentRoomCode()"
      :roomLink="getRoomLink()"
      @close="closeShareModal"
      @copy-code="copyRoomCode"
      @copy-link="copyRoomLink"
    />
  </div>
</template>
<style scoped>
/* 🆕 녹화 관련 스타일 */
.recording-btn {
  background: linear-gradient(135deg, #ff4757, #ff3742);
  color: white;
  position: relative;
  overflow: hidden;
}

.recording-btn.recording {
  background: linear-gradient(135deg, #ff3742, #c23616);
  animation: recordingPulse 2s infinite;
}

.recording-btn.error {
  background: #6c757d;
  cursor: not-allowed;
}

.recording-btn:hover:not(.error):not(:disabled) {
  background: linear-gradient(135deg, #ff3742, #c23616);
  transform: scale(1.1);
}

.recording-pulse {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 8px;
  height: 8px;
  background: white;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  animation: recordingBlink 1s infinite;
}

.recording-status-info {
  margin-top: 4px;
}

.recording-indicator-mini {
  display: flex;
  align-items: center;
  gap: 4px;
}

.recording-dot-mini {
  width: 6px;
  height: 6px;
  background: #ff4757;
  border-radius: 50%;
  animation: recordingBlink 1s infinite;
}

.recording-text-mini {
  font-size: 10px;
  color: #ff4757;
  font-weight: bold;
}

.host-badge {
  display: inline-block;
  background: #ff8800;
  color: #ffffff;
  font-size: 10px;
  font-weight: bold;
  padding: 2px 6px;
  border-radius: 10px;
  margin-top: 4px;
}

.recording-error-toast {
  position: fixed;
  top: 20px;
  right: 20px;
  background: #ff4757;
  color: white;
  padding: 12px 16px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  z-index: 1000;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.3);
  animation: slideInRight 0.3s ease;
}

@keyframes recordingPulse {
  0%, 100% { 
    transform: scale(1);
    box-shadow: 0 0 0 0 rgba(255, 71, 87, 0.7);
  }
  50% { 
    transform: scale(1.05);
    box-shadow: 0 0 0 10px rgba(255, 71, 87, 0);
  }
}

@keyframes recordingBlink {
  0%, 50% { opacity: 1; }
  51%, 100% { opacity: 0.3; }
}

@keyframes slideInRight {
  from {
    transform: translateX(100%);
    opacity: 0;
  }
  to {
    transform: translateX(0);
    opacity: 1;
  }
}

/* 기존 스타일들 유지... */
.leaving-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.8);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
}

.leaving-content {
  text-align: center;
  color: white;
  padding: 30px;
  border-radius: 12px;
  background: rgba(0, 0, 0, 0.9);
}

.leaving-content h4 {
  margin: 15px 0 8px 0;
  font-size: 1.2rem;
  color: #ffc107;
}

.leaving-content p {
  margin: 0;
  opacity: 0.8;
  font-size: 0.9rem;
}

.loading-spinner {
  width: 40px;
  height: 40px;
  border: 3px solid rgba(255, 255, 255, 0.3);
  border-top: 3px solid white;
  border-radius: 50%;
  animation: spin 1s linear infinite;
  margin: 0 auto 10px;
}

@keyframes spin {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

.leave-btn.leaving {
  background-color: #ffc107 !important;
  color: #000 !important;
  cursor: not-allowed;
}

.mini-spinner {
  width: 16px;
  height: 16px;
  border: 2px solid rgba(0, 0, 0, 0.3);
  border-top: 2px solid #000;
  border-radius: 50%;
  animation: spin 1s linear infinite;
}

.control-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
  transform: none !important;
}

.control-btn:disabled:hover {
  transform: none !important;
  box-shadow: none !important;
}

.control-panel {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 24px;
  background-color: #2a2a2a;
  border-top: 1px solid #444;
  gap: 20px;
  width: 100%;
  height: 100%;
  box-sizing: border-box;
  margin: 0;
  position: relative;
}

.room-info-section {
  flex: 1 1 auto;
  display: flex;
  align-items: center;
  justify-content: flex-start;
  min-width: 180px;
  max-width: 300px;
}

.room-details {
  color: white;
}

.room-name {
  margin: 0;
  font-size: 1rem;
  font-weight: bold;
  color: #ffffff;
}

.participant-info {
  margin: 2px 0 0 0;
  font-size: 0.75rem;
  color: #cccccc;
  opacity: 0.9;
}

.layout-section {
  flex: 0 0 auto;
  display: flex;
  justify-content: center;
  align-items: center;
}

.layout-toggle {
  display: flex;
  background-color: #1a1a1a;
  border-radius: 25px;
  padding: 4px;
  gap: 2px;
  border: 1px solid #444;
}

.layout-option {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 8px 12px;
  border-radius: 20px;
  cursor: pointer;
  transition: all 0.3s ease;
  background-color: transparent;
  color: #aaa;
  min-width: 60px;
}

.layout-option:hover {
  background-color: #333;
  color: #fff;
  transform: translateY(-2px);
}

.layout-option.active {
  background-color: #007bff;
  color: white;
  box-shadow: 0 4px 12px rgba(0, 123, 255, 0.3);
}

.layout-icon {
  font-size: 16px;
  margin-bottom: 2px;
  width: 20px;
  height: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.layout-name {
  font-size: 9px;
  font-weight: 500;
  text-align: center;
  line-height: 1.2;
}

.controls-section {
  flex: 0 0 auto;
  display: flex;
  justify-content: center;
  align-items: center;
}

.controls-group {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: center;
}

.spacer-section {
  flex: 1 1 auto;
  min-width: 180px;
  max-width: 300px;
}

.control-btn {
  width: 45px;
  height: 45px;
  border-radius: 50%;
  border: none;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  transition: all 0.3s ease;
  color: white;
}

.mic-btn {
  background-color: #28a745;
}

.mic-btn.disabled {
  background-color: #dc3545;
}

.camera-btn {
  background-color: #007bff;
}

.camera-btn.disabled {
  background-color: #dc3545;
}

.screen-share-btn {
  background-color: #ffc107;
  color: #000;
  transition: all 0.3s ease;
}

.screen-share-btn.sharing {
  background-color: #dc3545;
  color: white;
  animation: pulse-sharing 2s infinite;
}

@keyframes pulse-sharing {
  0% {
    box-shadow: 0 0 0 0 rgba(220, 53, 69, 0.7);
  }
  70% {
    box-shadow: 0 0 0 10px rgba(220, 53, 69, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(220, 53, 69, 0);
  }
}

.share-btn {
  background-color: #17a2b8;
}

.share-btn:hover {
  background-color: #138496;
}

.chat-btn {
  background-color: #6c757d;
  position: relative;
}

.chat-btn-content {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}

.chat-notification-dot {
  position: absolute;
  top: -8px;
  right: -8px;
  width: 10px;
  height: 10px;
  background-color: #ff4757;
  border: 2px solid #2a2a2a;
  border-radius: 50%;
  animation: pulse-notification 2s infinite;
}

@keyframes pulse-notification {
  0% {
    box-shadow: 0 0 0 0 rgba(255, 71, 87, 0.7);
  }
  70% {
    box-shadow: 0 0 0 6px rgba(255, 71, 87, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(255, 71, 87, 0);
  }
}

.leave-btn {
  background-color: #dc3545;
  width: auto;
  padding: 0 18px;
  border-radius: 22px;
  gap: 6px;
  font-weight: bold;
  transition: all 0.3s ease;
}

.leave-btn:hover:not(:disabled) {
  background-color: #c82333;
  transform: scale(1.05);
  box-shadow: 0 4px 15px rgba(220, 53, 69, 0.4);
}

/* 호스트 나가기 버튼 (회의 종료) 스타일 */
.leave-btn.host {
  background-color: #e74c3c;
  border: 2px solid #c0392b;
}

.leave-btn.host:hover:not(:disabled) {
  background-color: #c0392b;
  border-color: #a93226;
  box-shadow: 0 4px 15px rgba(231, 76, 60, 0.5);
}

.leave-text {
  font-size: 13px;
}

.control-btn:hover:not(:disabled) {
  transform: scale(1.1);
  box-shadow: 0 4px 15px rgba(0, 0, 0, 0.3);
}

.control-btn:active:not(:disabled) {
  transform: scale(0.95);
}

/* 공유 모달 스타일들 (기존 코드와 동일) */
.share-modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.7) !important;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 2000;
}

.share-modal,
.share-modal *,
.share-modal-header,
.share-modal-header *,
.share-modal-body,
.share-modal-body *,
.share-info,
.share-info *,
.share-actions,
.share-actions * {
  opacity: 1 !important;
  visibility: visible !important;
}

.share-modal {
  background: #ffffff !important;
  color: #333333 !important;
  border-radius: 12px;
  width: 90%;
  max-width: 500px;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.3);
}

.share-modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20px 24px;
  border-bottom: 1px solid #e9ecef;
}

.share-modal-header h3 {
  margin: 0;
  color: #333 !important;
  font-size: 1.2rem;
}

.close-btn {
  background: none;
  border: none;
  font-size: 24px;
  cursor: pointer;
  color: #6c757d !important;
}

.close-btn:hover {
  color: #495057 !important;
}

.share-modal-body {
  padding: 24px;
}

.share-info {
  margin-bottom: 24px;
}

.share-item {
  margin-bottom: 16px;
}

.share-item label {
  display: block;
  margin-bottom: 6px;
  font-weight: 600;
  color: #495057 !important;
  font-size: 14px;
}

.info-display {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  background-color: #f8f9fa !important;
  border: 1px solid #dee2e6 !important;
  border-radius: 6px;
  font-family: 'Courier New', monospace;
  color: #333 !important;
}

.code-display {
  border: 2px solid #007bff !important;
}

.code-display span {
  font-size: 16px;
  font-weight: bold;
  color: #007bff !important;
}

.link-display {
  font-size: 12px;
  border: 2px solid #28a745 !important;
}

.link-display span {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #333 !important;
}

.copy-btn {
  background: none !important;
  border: none !important;
  cursor: pointer;
  font-size: 14px;
  padding: 4px 8px !important;
  border-radius: 4px !important;
  transition: background-color 0.2s;
  opacity: 1 !important;
}

.copy-btn:hover {
  opacity: 0.8 !important;
}

.share-actions h4 {
  margin: 0 0 12px 0;
  color: #333 !important;
  font-size: 14px;
}

.share-buttons {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 8px;
}

.share-action-btn {
  padding: 10px 12px;
  border: 1px solid #dee2e6 !important;
  border-radius: 6px;
  background: white !important;
  cursor: pointer;
  font-size: 12px;
  transition: all 0.2s;
  text-align: center;
  opacity: 1 !important;
}

.share-action-btn:hover {
  background-color: #f8f9fa !important;
  transform: translateY(-1px);
}

.share-action-btn.email {
  border-color: #dc3545 !important;
  color: #dc3545 !important;
}

.share-action-btn.share {
  border-color: #28a745 !important;
  color: #28a745 !important;
}

.share-action-btn.copy {
  border-color: #007bff !important;
  color: #007bff !important;
}

/* 반응형 디자인 */
@media (max-width: 768px) {
  .control-panel {
    padding: 10px 12px;
    min-height: 70px;
    gap: 8px;
  }

  .controls-group {
    gap: 8px;
  }

  .control-btn {
    width: 40px;
    height: 40px;
    font-size: 14px;
  }

  .leave-btn {
    padding: 0 12px;
  }

  .share-modal {
    width: 95%;
    margin: 20px;
  }

  .share-buttons {
    grid-template-columns: 1fr;
  }

  .recording-error-toast {
    top: 10px;
    right: 10px;
    font-size: 12px;
    padding: 8px 12px;
  }
}

@media (max-width: 600px) {
  .control-panel {
    flex-direction: column;
    gap: 8px;
    padding: 8px;
    min-height: 110px;
  }

  .room-info-section,
  .layout-section,
  .controls-section {
    width: 100%;
    justify-content: center;
    flex: none;
    min-width: auto;
  }

  .spacer-section {
    display: none;
  }

  .controls-group {
    flex-wrap: wrap;
    justify-content: center;
  }
}
</style>