<template>
  <div class="chat-panel">
    <!-- 상단 헤더 -->
    <div class="chat-header">
      <div class="header-content">
        <!-- 전체 채팅 헤더 -->
        <h3 v-if="chatMode === 'all'"><i class="fa-solid fa-comments"></i> 전체 채팅</h3>

        <!-- 개인 채팅 목록 헤더 -->
        <h3 v-else-if="chatMode === 'private'">
          <i class="fa-solid fa-users"></i> 개인 대화
          <span v-if="isHost" class="host-badge"><i class="fa-solid fa-crown"></i> 방장</span>
        </h3>

        <!-- 개인 대화방 헤더 -->
        <div v-else-if="chatMode === 'chat'" class="private-chat-header">
          <button @click="backToPrivateList" class="back-button">←</button>
          <div class="participant-info">
            <div class="participant-avatar">
              <img
                  v-if="selectedParticipantInfo?.profileImage"
                  :src="selectedParticipantInfo.profileImage"
                  :alt="selectedParticipantInfo.name"
                  @error="handleImageError"
                  @load="handleImageLoad"
              />
              <span v-else class="avatar-text">{{ selectedParticipantInfo?.avatar }}</span>
            </div>
            <div>
              <h3>{{ selectedParticipantInfo?.name }}</h3>
              <span class="online-status" :class="{ 'online': selectedParticipantInfo?.isOnline }">
                {{ selectedParticipantInfo?.isOnline ? '온라인' : '오프라인' }}
              </span>
            </div>
          </div>
        </div>
      </div>
      <button @click="closeChat" class="close-button">×</button>
    </div>

    <!-- 모드 전환 탭 -->
    <div v-if="chatMode !== 'chat'" class="chat-tabs">
      <button
          @click="switchToAllChat"
          :class="['tab-button', { 'active': chatMode === 'all' }]"
      >
        전체
      </button>
      <button
          @click="switchToPrivateChat"
          :class="['tab-button', { 'active': chatMode === 'private' }]"
      >
        개인
      </button>
    </div>

    <!-- 메인 콘텐츠 영역 -->
    <div class="chat-content" :class="{ 'with-input': shouldShowInput }">
      <!-- 전체 채팅 메시지 -->
      <div v-if="chatMode === 'all'" ref="messagesContainer" class="messages-container">
        <div
            v-for="message in displayMessages"
            :key="message.id"
            class="message"
            :class="{
            'own-message': message.isOwn,
            'system-message': message.isSystem
          }"
        >
          <div v-if="!message.isSystem && !message.isOwn" class="message-header">
            <div class="sender-info">
              <div class="sender-avatar">
                <img
                    v-if="getProfileByIdentity(message.senderIdentity)?.profileImageUrl"
                    :src="getProfileByIdentity(message.senderIdentity).profileImageUrl"
                    :alt="message.sender"
                    @error="handleImageError"
                    @load="handleImageLoad"
                />
                <span v-else class="avatar-text">{{ message.sender.charAt(0).toUpperCase() }}</span>
              </div>
              <span class="sender" :title="message.sender">{{ message.sender.length > 5 ? message.sender.substring(0, 5) + '...' : message.sender }}</span>
              <span v-if="getProfileByIdentity(message.senderIdentity)?.isGuest" class="guest-badge">게스트</span>
            </div>
            <span class="timestamp">{{ formatTime(message.timestamp) }}</span>
          </div>
          <div v-else-if="!message.isSystem" class="message-header own">
            <span class="timestamp">{{ formatTime(message.timestamp) }}</span>
          </div>
          <div class="message-content">{{ formatMessageText(message.text) }}</div>
        </div>

        <div v-if="displayMessages.length === 0" class="no-messages">
          전체 채팅을 시작해보세요! <i class="fa-solid fa-hand-wave"></i>
        </div>
      </div>

      <!-- 개인 채팅 목록 -->
      <div v-else-if="chatMode === 'private'" class="participants-list">
        <div
            v-for="participant in participantProfiles"
            :key="participant.id"
            class="participant-item"
        >
          <div class="participant-avatar">
            <img
                v-if="participant.profileImage"
                :src="participant.profileImage"
                :alt="participant.name"
                @error="handleImageError"
                @load="handleImageLoad"
            />
            <span v-else class="avatar-text">{{ participant.avatar }}</span>
          </div>
          <div class="participant-details" @click="enterPrivateChat(participant.id)">
            <div class="participant-name">
              {{ participant.name }}
              <span v-if="participant.isGuest" class="guest-badge">게스트</span>
              <!-- <span v-if="participant.isOnline" class="online-dot"></span> -->
            </div>
            <div class="last-message">{{ participant.lastMessage }}</div>
            <div class="last-message-time">{{ participant.lastMessageTime }}</div>
          </div>
          <div v-if="participant.unreadCount > 0" class="unread-badge">
            {{ participant.unreadCount }}
          </div>
          
          <!-- 호스트 전용 권한 버튼들 -->
          <div v-if="isHost" class="host-controls">
            <!-- 강퇴 버튼 -->
            <button 
              @click="kickParticipant(participant.id, participant.name)"
              class="control-btn kick-btn"
              title="참가자 내쫓기"
            >
              <i class="fa-solid fa-door-open"></i>
            </button>
            
            <!-- 음소거 토글 버튼 -->
            <button 
              @click="toggleAudioMute(participant.id, participant.name)"
              class="control-btn"
              :class="participant.isMuted ? 'unmute-btn' : 'mute-btn'"
              :title="participant.isMuted ? '음소거 해제' : '음소거'"
            >
              <i :class="participant.isMuted ? 'fa-solid fa-volume-high' : 'fa-solid fa-volume-mute'"></i>
            </button>
            
            <!-- 비디오 음소거 토글 버튼 -->
            <button 
              @click="toggleVideoMute(participant.id, participant.name)"
              class="control-btn"
              :class="participant.isVideoMuted ? 'unmute-video-btn' : 'mute-video-btn'"
              :title="participant.isVideoMuted ? '화상 활성화' : '화상 비활성화'"
            >
              <i :class="participant.isVideoMuted ? 'fa-solid fa-video' : 'fa-solid fa-video-slash'"></i>
            </button>
            
            <!-- 화면공유 중지 버튼 (화면공유 중인 경우에만 표시) -->
            <button 
              v-if="participant.isScreenSharing"
              @click="stopScreenShare(participant.id, participant.name)"
              class="control-btn stop-screen-btn"
              title="화면공유 중지"
            >
              <i class="fa-solid fa-desktop"></i>
            </button>
          </div>
        </div>

        <div v-if="participantProfiles.length === 0" class="no-participants">
          대화할 참가자가 없습니다.
        </div>
      </div>

      <!-- 개인 대화방 -->
      <div v-else-if="chatMode === 'chat'" ref="messagesContainer" class="messages-container">
        <div
            v-for="message in displayMessages"
            :key="message.id"
            class="message private-message"
            :class="{ 'own-message': message.isOwn }"
        >
          <div class="message-header">
            <div v-if="!message.isOwn" class="sender-info">
              <div class="sender-avatar">
                <img
                    v-if="getProfileByIdentity(message.senderIdentity)?.profileImageUrl"
                    :src="getProfileByIdentity(message.senderIdentity).profileImageUrl"
                    :alt="message.sender"
                    @error="handleImageError"
                    @load="handleImageLoad"
                />
                <span v-else class="avatar-text">{{ message.sender.charAt(0).toUpperCase() }}</span>
              </div>
              <span class="sender" :title="message.sender">{{ message.sender.length > 5 ? message.sender.substring(0, 5) + '...' : message.sender }}</span>
              <span v-if="getProfileByIdentity(message.senderIdentity)?.isGuest" class="guest-badge">게스트</span>
            </div>
            <span class="timestamp">{{ formatTime(message.timestamp) }}</span>
          </div>
          <div class="message-content">{{ formatMessageText(message.text) }}</div>
        </div>

        <div v-if="displayMessages.length === 0" class="no-messages">
          {{ selectedParticipantInfo?.name }}님과의 대화를 시작해보세요! <i class="fa-solid fa-comment-dots"></i>
        </div>
      </div>
    </div>

    <!-- 하단 메시지 입력창 -->
    <div v-if="shouldShowInput" class="message-input-container">
      <textarea
          v-model="newMessage"
          @keypress="handleKeyPress"
          :placeholder="getInputPlaceholder()"
          class="message-input"
          rows="2"
          maxlength="200"
      ></textarea>
      <div class="input-controls">
        <div class="character-count">{{ newMessage.length }} / 200</div>
        <button
            @click="sendMessage"
            :disabled="!newMessage.trim()"
            class="send-button"
        >
          전송
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onUnmounted } from 'vue'
import { RoomEvent } from 'livekit-client'
import { useAuthStore } from '../../stores/auth.js'

const props = defineProps({
  room: {
    type: Object,
    required: true
  },
  participantName: {
    type: String,
    required: true
  },
  roomInfo: {
    type: Object,
    default: () => ({})
  }
})

const emit = defineEmits(['close'])

const authStore = useAuthStore()
const messages = ref([])
const newMessage = ref('')
const messagesContainer = ref(null)

// 채팅 모드
const chatMode = ref('all')
const selectedParticipant = ref('')

// 모든 참가자의 프로필 정보 저장 (LiveKit 메타데이터 기반)
const participantProfiles_map = ref(new Map())

// API URL
const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

// 호스트 권한 확인
const isHost = computed(() => {
  console.log('👑 [ChatPanel] 호스트 권한 확인 시작:', {
    roomInfo: props.roomInfo,
    authStore_user: authStore.user,
    localParticipant: props.room?.localParticipant
  })
  
  // 1. roomInfo에서 호스트 확인 (가장 정확한 방법)
  if (props.roomInfo?.hostUserId && authStore.user?.id) {
    const isHostByRoomInfo = props.roomInfo.hostUserId === authStore.user.id
    console.log('👑 [ChatPanel] roomInfo 기반 호스트 확인:', {
      roomInfo_hostUserId: props.roomInfo.hostUserId,
      authStore_userId: authStore.user.id,
      isHost: isHostByRoomInfo,
      comparison: `${props.roomInfo.hostUserId} === ${authStore.user.id}`
    })
    if (isHostByRoomInfo) {
      console.log('✅ [ChatPanel] roomInfo 기반으로 호스트 권한 확인됨!')
      return true
    }
  } else {
    console.log('⚠️ [ChatPanel] roomInfo 또는 authStore.user 정보 부족:', {
      hasRoomInfo: !!props.roomInfo,
      hasHostUserId: !!props.roomInfo?.hostUserId,
      hasAuthStoreUser: !!authStore.user,
      hasUserId: !!authStore.user?.id
    })
  }
  
  // 2. 메타데이터에서 호스트 확인 (백업 방법)
  if (props.room?.localParticipant?.metadata) {
    try {
      const metadata = JSON.parse(props.room.localParticipant.metadata)
      const isHostByMetadata = metadata.isHost === true
      console.log('👑 [ChatPanel] 메타데이터 기반 호스트 확인:', {
        metadata_isHost: metadata.isHost,
        isHost: isHostByMetadata,
        metadata_raw: props.room.localParticipant.metadata
      })
      if (isHostByMetadata) {
        console.log('✅ [ChatPanel] 메타데이터 기반으로 호스트 권한 확인됨!')
        return true
      }
    } catch (error) {
      console.error('❌ [ChatPanel] 메타데이터 파싱 실패:', error)
    }
  } else {
    console.log('⚠️ [ChatPanel] localParticipant 또는 metadata 없음:', {
      hasLocalParticipant: !!props.room?.localParticipant,
      hasMetadata: !!props.room?.localParticipant?.metadata
    })
  }
  
  // 3. 추가 디버깅 정보
  console.log('👑 [ChatPanel] 호스트 권한 없음 - 상세 정보:', {
    roomInfo_hostUserId: props.roomInfo?.hostUserId,
    authStore_userId: authStore.user?.id,
    localParticipant_metadata: props.room?.localParticipant?.metadata,
    roomInfo_full: props.roomInfo
  })
  
  return false
})

// 참가자 음소거 상태 관리 (오디오 + 비디오)
const mutedParticipants = ref(new Set())
const videoMutedParticipants = ref(new Set())

// 참가자 프로필 정보 (개인 채팅용) - 수정된 버전
const participantProfiles = computed(() => {
  const profiles = []
  
  console.log('📊 [ChatPanel] participantProfiles 계산 시작:', {
    participantProfiles_map_size: participantProfiles_map.value.size,
    localParticipant_identity: props.room?.localParticipant?.identity
  })

  participantProfiles_map.value.forEach((profile, identity) => {
    console.log(`👤 [ChatPanel] 프로필 처리 중: ${identity}`, {
      isLocal: identity === props.room.localParticipant?.identity,
      isConnected: profile.isConnected,
      isHost: profile.isHost,
      username: profile.username
    })
    
    // ✅ 자신 제외 + 연결된 사용자만 표시 (호스트 제외 로직 제거)
    if (identity !== props.room.localParticipant?.identity && 
        profile.isConnected) {
      const lastMessage = getLastMessageWith(identity)
      
      // ✅ 게스트 사용자인 경우 "게스트" 표시 추가
      let displayName = profile.username || profile.name
      
      profiles.push({
        id: identity,
        name: profile.name, // ✅ LiveKit의 participant.name 사용 (백엔드 호환성)
        avatar: (profile.name).charAt(0).toUpperCase(),
        profileImage: profile.profileImageUrl,
        accessToken: profile.accessToken,
        isGuest: profile.isGuest, // ✅ isGuest 플래그를 직접 사용
        isMuted: mutedParticipants.value.has(identity), // 오디오 음소거 상태
        isVideoMuted: videoMutedParticipants.value.has(identity), // 비디오 음소거 상태
        isScreenSharing: profile.isScreenSharing || false, // 화면공유 상태
        lastMessage: lastMessage?.text || '대화를 시작해보세요',
        lastMessageTime: lastMessage ? formatTime(lastMessage.timestamp) : '',
        isOnline: profile.isConnected,
        unreadCount: getUnreadCount(identity)
      })
    }
  })

  console.log('📊 [ChatPanel] participantProfiles 계산 완료:', {
    profiles_count: profiles.length,
    profiles: profiles.map(p => ({ id: p.id, name: p.name, isHost: p.isHost }))
  })

  return profiles.sort((a, b) => {
    const aTime = getLastMessageWith(a.id)?.timestamp || 0
    const bTime = getLastMessageWith(b.id)?.timestamp || 0
    return new Date(bTime) - new Date(aTime)
  })
})

// 현재 표시할 메시지들
const displayMessages = computed(() => {
  if (chatMode.value === 'all') {
    return messages.value.filter(msg => !msg.isPrivate)
  } else if (chatMode.value === 'chat') {
    return messages.value.filter(msg =>
            msg.isPrivate && (
                (msg.senderIdentity === selectedParticipant.value && msg.recipient === props.participantName) ||
                (msg.sender === props.participantName && msg.recipientIdentity === selectedParticipant.value)
            )
    )
  }
  return []
})

// 선택된 참가자 정보
const selectedParticipantInfo = computed(() => {
  if (selectedParticipant.value) {
    const profile = participantProfiles_map.value.get(selectedParticipant.value)
    return {
      name: profile?.username || selectedParticipant.value,
      avatar: (profile?.username || selectedParticipant.value).charAt(0).toUpperCase(),
      profileImage: profile?.profileImageUrl,
      isOnline: profile?.isConnected || false
    }
  }
  return null
})

const shouldShowInput = computed(() => {
  return chatMode.value === 'all' || chatMode.value === 'chat'
})

// Identity로 프로필 정보 가져오기
const getProfileByIdentity = (identity) => {
  const profile = participantProfiles_map.value.get(identity) || {
    username: 'Unknown',
    profileImageUrl: null,
    accessToken: null,
    isGuest: false
  }
  
  console.log(`🔍 [ChatPanel] getProfileByIdentity(${identity}):`, profile)
  return profile
}

function scrollToBottom() {
  nextTick(() => {
    if (messagesContainer.value) {
      messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
    }
  })
}

function addMessage(message, sender, senderIdentity = null, isSystem = false, isPrivate = false, recipient = null, recipientIdentity = null) {
  // ✅ senderIdentity가 없으면 현재 참가자의 identity 사용
  const finalSenderIdentity = senderIdentity || (sender === props.participantName ? props.room?.localParticipant?.identity : null)
  
  console.log('💬 [ChatPanel] 메시지 추가:', {
    sender,
    senderIdentity: finalSenderIdentity,
    isSystem,
    profileData: finalSenderIdentity ? getProfileByIdentity(finalSenderIdentity) : null
  })
  
  messages.value.push({
    id: Date.now() + Math.random(),
    text: message,
    sender,
    senderIdentity: finalSenderIdentity,
    recipient,
    recipientIdentity,
    isPrivate,
    timestamp: new Date(),
    isSystem,
    isOwn: sender === props.participantName && !isSystem
  })
  scrollToBottom()
}

function getLastMessageWith(participantIdentity) {
  const privateMessages = messages.value.filter(msg =>
          msg.isPrivate && !msg.isSystem && (
              (msg.senderIdentity === participantIdentity && msg.recipient === props.participantName) ||
              (msg.sender === props.participantName && msg.recipientIdentity === participantIdentity)
          )
  )
  return privateMessages[privateMessages.length - 1] || null
}

function getUnreadCount(participantIdentity) {
  return 0
}

async function sendMessage() {
  if (!newMessage.value.trim()) return

  const messageText = newMessage.value.trim()
  newMessage.value = ''

  try {
    if (chatMode.value === 'chat' && selectedParticipant.value) {
      // 개인 메시지 (LiveKit으로만 전송, DB 저장 안함)
      const messageData = {
        type: 'private_chat',
        message: messageText,
        sender: props.participantName,
        senderIdentity: props.room.localParticipant.identity,
        recipient: selectedParticipantInfo.value?.name,
        timestamp: Date.now()
      }

      const encoder = new TextEncoder()
      const data = encoder.encode(JSON.stringify(messageData))

      await props.room.localParticipant.publishData(data, {
        reliable: true,
        destinationIdentities: [selectedParticipant.value]
      })

      addMessage(messageText, props.participantName, props.room.localParticipant.identity, false, true, selectedParticipantInfo.value?.name, selectedParticipant.value)
    } else {
      // 전체 메시지 (LiveKit + DB 저장)
      const messageData = {
        type: 'public_chat',
        message: messageText,
        sender: props.participantName,
        senderIdentity: props.room.localParticipant.identity,
        timestamp: Date.now()
      }

      // LiveKit으로 실시간 전송
      const encoder = new TextEncoder()
      const data = encoder.encode(JSON.stringify(messageData))
      await props.room.localParticipant.publishData(data, { reliable: true })

      // 🎯 DB에 저장 (수정된 엔드포인트)
      if (authStore.user && props.roomInfo?.roomCode) {
        try {
          await fetch(`${APPLICATION_SERVER_URL}api/chat/send`, {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
            },
            body: JSON.stringify({
              roomCode: props.roomInfo.roomCode,
              senderId: authStore.user.id,
              senderName: props.participantName,
              content: messageText
            })
          })
        } catch (error) {
          console.error('채팅 DB 저장 실패:', error)
        }
      }

      addMessage(messageText, props.participantName, props.room.localParticipant.identity, false, false, null, null)
    }

  } catch (error) {
    console.error('메시지 전송 실패:', error)
    addMessage('메시지 전송에 실패했습니다.', 'System', null, true)
  }
}

function handleKeyPress(event) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    sendMessage()
  }
}



function formatTime(timestamp) {
  const now = new Date()
  const messageTime = new Date(timestamp)
  const diffInHours = (now - messageTime) / (1000 * 60 * 60)

  if (diffInHours < 24) {
    return messageTime.toLocaleTimeString('ko-KR', {
      hour: '2-digit',
      minute: '2-digit'
    })
  } else {
    return messageTime.toLocaleDateString('ko-KR', {
      month: 'short',
      day: 'numeric'
    })
  }
}

            // 18자마다 강제 개행 추가하는 함수
            function formatMessageText(text) {
              if (!text) return text
              
              // 18자마다 개행 추가
              let result = ''
              for (let i = 0; i < text.length; i += 18) {
                result += text.substring(i, i + 18)
                if (i + 18 < text.length) {
                  result += '\n'
                }
              }
              
              return result
            }

function switchToAllChat() {
  chatMode.value = 'all'
  selectedParticipant.value = ''
  scrollToBottom()
}

function switchToPrivateChat() {
  chatMode.value = 'private'
  selectedParticipant.value = ''
}

function enterPrivateChat(participantIdentity) {
  selectedParticipant.value = participantIdentity
  chatMode.value = 'chat'
  scrollToBottom()
}

function backToPrivateList() {
  chatMode.value = 'private'
  selectedParticipant.value = ''
}

function handleImageLoad(event) {
  // 프로필 이미지 로드 성공
  console.log('✅ [ChatPanel] 프로필 이미지 로드 성공:', {
    src: event.target.src,
    alt: event.target.alt,
    naturalWidth: event.target.naturalWidth,
    naturalHeight: event.target.naturalHeight
  })
}

function handleImageError(event) {
  // 프로필 이미지 로드 실패시 디버깅 및 숨김 처리
  console.error('❌ [ChatPanel] 프로필 이미지 로드 실패:', {
    src: event.target.src,
    alt: event.target.alt,
    error: event.type
  })
  event.target.style.display = 'none'
}

function getInputPlaceholder() {
  if (chatMode.value === 'all') {
    return '전체 채팅 메시지를 입력하세요... (Enter로 전송)'
  } else if (chatMode.value === 'chat' && selectedParticipantInfo.value) {
    return `${selectedParticipantInfo.value.name}님에게 개인 메시지... (Enter로 전송)`
  }
  return '메시지를 입력하세요...'
}

// 호스트 전용 참가자 관리 함수들
async function kickParticipant(participantIdentity, participantName) {
  if (!confirm(`${participantName}님을 내쫓으시겠습니까?`)) return
  
  const startTime = new Date().toISOString()
  console.log('🚪 [ChatPanel] ====== 참가자 내쫓기 시작 ======')
  console.log('🚪 [ChatPanel] 시작 시간:', startTime)
  console.log('🚪 [ChatPanel] 참가자 내쫓기 시도:', {
    participantIdentity,
    participantName,
    roomCode: props.roomInfo.roomCode,
    hasRoom: !!props.room,
    roomParticipants: props.room?.remoteParticipants?.size || 0,
    localParticipant: props.room?.localParticipant?.identity
  })

  try {
    console.log('📡 [ChatPanel] 백엔드 API 호출 시작')
    
    // ✅ 통합 API 사용 (kick 대신 control 사용)
    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/control`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      },
      body: JSON.stringify({
        roomCode: props.roomInfo.roomCode,
        participantNames: [participantName],
        trackSids: [],
        controlType: 'kick_participant', // 🆕 새로운 제어 타입
        enable: false
      })
    })
    
    const apiResponseTime = new Date().toISOString()
    console.log('📡 [ChatPanel] 백엔드 API 응답 수신:', {
      status: response.status,
      statusText: response.statusText,
      responseTime: apiResponseTime,
      timeFromStart: new Date(apiResponseTime) - new Date(startTime) + 'ms'
    })
    
    if (response.ok) {
      const result = await response.json()
      console.log('✅ [ChatPanel] 백엔드 API 성공:', result)
      
      // ✅ 백엔드 API 성공 후 LiveKit에서 직접 참가자 연결 해제
      if (props.room && props.room.remoteParticipants) {
        try {
          const participant = props.room.remoteParticipants.get(participantIdentity)
          if (participant) {
            console.log('🔌 [ChatPanel] LiveKit에서 참가자 연결 해제 시도:', participantIdentity)
            console.log('🔌 [ChatPanel] 참가자 상태:', {
              identity: participant.identity,
              name: participant.name,
              isConnected: participant.isConnected,
              hasAudioTracks: participant.audioTracks?.size || 0,
              hasVideoTracks: participant.videoTracks?.size || 0
            })
            
            // 참가자의 모든 트랙을 비활성화
            if (participant.audioTracks && participant.audioTracks.size > 0) {
              participant.audioTracks.forEach((track) => {
                if (track.isSubscribed) {
                  track.setEnabled(false)
                  console.log('🔌 [ChatPanel] 오디오 트랙 비활성화 완료:', track.sid)
                }
              })
            } else {
              console.log('🔌 [ChatPanel] 참가자에게 오디오 트랙이 없음:', participantIdentity)
            }
            
            if (participant.videoTracks && participant.videoTracks.size > 0) {
              participant.videoTracks.forEach((track) => {
                if (track.isSubscribed) {
                  track.setEnabled(false)
                  console.log('🔌 [ChatPanel] 비디오 트랙 비활성화 완료:', track.sid)
                }
              })
            } else {
              console.log('🔌 [ChatPanel] 참가자에게 비디오 트랙이 없음:', participantIdentity)
            }
            
            // 참가자 구독 해제
            try {
              // 참가자의 모든 트랙을 구독 해제
              if (participant.audioTracks && participant.audioTracks.size > 0) {
                participant.audioTracks.forEach((track) => {
                  if (track.isSubscribed) {
                    props.room.localParticipant.unsubscribeFromTrack(track)
                    console.log('🔌 [ChatPanel] 오디오 트랙 구독 해제 완료:', track.sid)
                  }
                })
              }
              
              if (participant.videoTracks && participant.videoTracks.size > 0) {
                participant.videoTracks.forEach((track) => {
                  if (track.isSubscribed) {
                    props.room.localParticipant.unsubscribeFromTrack(track)
                    console.log('🔌 [ChatPanel] 비디오 트랙 구독 해제 완료:', track.sid)
                  }
                })
              }
              
              console.log('✅ [ChatPanel] 참가자 모든 트랙 구독 해제 완료:', participantIdentity)
            } catch (subscriptionError) {
              console.log('⚠️ [ChatPanel] 참가자 구독 해제 실패 (무시):', subscriptionError.message)
            }
          } else {
            console.log('⚠️ [ChatPanel] LiveKit에서 참가자를 찾을 수 없음:', participantIdentity)
          }
        } catch (livekitError) {
          console.error('❌ [ChatPanel] LiveKit 참가자 연결 해제 실패:', livekitError)
        }
      } else {
        console.log('⚠️ [ChatPanel] props.room 또는 remoteParticipants가 없음')
      }
      
      addMessage(`${participantName}님이 내쫓겼습니다.`, 'System', null, true)
      console.log('✅ [ChatPanel] 참가자 내쫓기 성공:', participantName)
      
      // 🆕 VideoRoom에게 참가자 제거 이벤트 발생
      console.log('📡 [ChatPanel] VideoRoom에게 참가자 제거 이벤트 발생')
      const participantRemovedEvent = new CustomEvent('participantRemoved', {
        detail: {
          participantIdentity,
          participantName,
          timestamp: Date.now()
        }
      })
      window.dispatchEvent(participantRemovedEvent)
      console.log('✅ [ChatPanel] 참가자 제거 이벤트 발생 완료')
      
      // LiveKit 이벤트 수신 대기
      console.log('⏳ [ChatPanel] LiveKit PARTICIPANT_REMOVED 이벤트 수신 대기 중...')
      console.log('⏳ [ChatPanel] 참가자가 자동으로 연결 해제될 때까지 기다립니다.')
      
    } else {
      const error = await response.json()
      console.error('❌ [ChatPanel] 참가자 내쫓기 실패:', error)
      addMessage(`참가자 내쫓기에 실패했습니다: ${error.message}`, 'System', null, true)
    }
  } catch (error) {
    console.error('❌ [ChatPanel] 참가자 내쫓기 요청 실패:', error)
    addMessage('참가자 내쫓기에 실패했습니다.', 'System', null, true)
  }
  
  const endTime = new Date().toISOString()
  console.log('🚪 [ChatPanel] ====== 참가자 내쫓기 완료 ======')
  console.log('🚪 [ChatPanel] 완료 시간:', endTime)
  console.log('🚪 [ChatPanel] 총 소요 시간:', new Date(endTime) - new Date(startTime) + 'ms')
}

// 🆕 통합 참가자 제어 함수
async function controlParticipant(participantIdentity, participantName, controlType, enable = false) {
  try {
    console.log(`️ [ChatPanel] 참가자 통합 제어 시도:`, {
      participantIdentity,
      participantName,
      controlType,
      enable,
      roomCode: props.roomInfo.roomCode
    })

    // 🆕 LiveKit에서 트랙 타입별로 SID 수집 (안전한 접근)
    const audioTrackSids = []
    const videoTrackSids = []
    const screenShareTrackSids = []
    
    if (props.room && props.room.remoteParticipants) {
      const participant = props.room.remoteParticipants.get(participantIdentity)
      if (participant) {
        console.log(`🔍 [ChatPanel] 참가자 ${participantIdentity}의 트랙 정보:`, {
          audioTracks: participant.audioTracks,
          videoTracks: participant.videoTracks,
          participant: participant
        })
        
        // 🆕 트랙 SID가 없을 때 대안 방법 시도 (publications에서 수집)
        if (participant.videoTrackPublications) {
          participant.videoTrackPublications.forEach((publication) => {
            if (publication && publication.trackSid) {
              if (publication.source === 'screen-share') {
                screenShareTrackSids.push(publication.trackSid)
                console.log(`🖥️ [ChatPanel] 화면공유 트랙 SID 추가:`, publication.trackSid)
              } else {
                videoTrackSids.push(publication.trackSid)
                console.log(`📹 [ChatPanel] 비디오 트랙 SID 추가:`, publication.trackSid)
              }
            }
          })
        }
        
        if (participant.audioTrackPublications) {
          participant.audioTrackPublications.forEach((publication) => {
            if (publication && publication.trackSid) {
              audioTrackSids.push(publication.trackSid)
              console.log(`🎵 [ChatPanel] 오디오 트랙 SID 추가:`, publication.trackSid)
            }
          })
        }
        
        // 🆕 기존 방법도 시도 (더 안전한 접근)
        if (participant.audioTracks && participant.audioTracks.forEach) {
          participant.audioTracks.forEach((track) => {
            if (track && track.isSubscribed && track.sid && !audioTrackSids.includes(track.sid)) {
              audioTrackSids.push(track.sid)
              console.log(`🎵 [ChatPanel] 오디오 트랙 SID 추가 (기존 방법):`, track.sid)
            }
          })
        }
        
        if (participant.videoTracks && participant.videoTracks.forEach) {
          participant.videoTracks.forEach((track) => {
            if (track && track.isSubscribed && track.sid) {
              if (track.source === 'screen-share' && !screenShareTrackSids.includes(track.sid)) {
                screenShareTrackSids.push(track.sid)
                console.log(`🖥️ [ChatPanel] 화면공유 트랙 SID 추가 (기존 방법):`, track.sid)
              } else if (track.source !== 'screen-share' && !videoTrackSids.includes(track.sid)) {
                videoTrackSids.push(track.sid)
                console.log(`📹 [ChatPanel] 비디오 트랙 SID 추가 (기존 방법):`, track.sid)
              }
            }
          })
        }
      }
    }
    
    // 🆕 제어 타입에 따라 적절한 트랙 SID 선택
    let trackSids = []
    let trackType = ''
    
    switch (controlType) {
      case 'mute_audio':
        trackSids = audioTrackSids
        trackType = '오디오'
        break
      case 'mute_video':
        trackSids = videoTrackSids
        trackType = '비디오'
        break
      case 'stop_screen_share':
        trackSids = screenShareTrackSids
        trackType = '화면공유'
        break
      default:
        trackSids = [...audioTrackSids, ...videoTrackSids, ...screenShareTrackSids]
        trackType = '전체'
    }
    
    console.log(`🔍 [ChatPanel] ${trackType} 트랙 SID 선택됨:`, trackSids)
    
    console.log(`🔍 [ChatPanel] 수집된 트랙 SID:`, trackSids)
    console.log(`🔍 [ChatPanel] 전송할 데이터:`, {
      participantNames: [participantName],
      participantIdentity: participantIdentity,
      trackSids: trackSids,
      controlType: controlType,
      enable: enable
    })

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/control`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      },
      body: JSON.stringify({
        roomCode: props.roomInfo.roomCode,
        participantNames: [participantName],
        trackSids: trackSids,
        controlType: controlType,
        enable: enable
      })
    })
    
    if (response.ok) {
      const result = await response.json()
      console.log(`✅ [ChatPanel] 참가자 통합 제어 성공:`, result)
      
      // LiveKit에서 직접 상태 업데이트
      await updateLiveKitParticipantState(participantIdentity, controlType, enable)
      
      // 시스템 메시지 추가
      const actionText = getControlActionText(controlType, enable)
      addMessage(`${participantName}님의 ${actionText}가 완료되었습니다.`, 'System', null, true)
      
    } else {
      const error = await response.json()
      console.error(`❌ [ChatPanel] 참가자 통합 제어 실패:`, error)
      addMessage(`참가자 제어에 실패했습니다: ${error.message}`, 'System', null, true)
    }
  } catch (error) {
    console.error(`❌ [ChatPanel] 참가자 통합 제어 요청 실패:`, error)
    addMessage('참가자 제어에 실패했습니다.', 'System', null, true)
  }
}

// 🆕 LiveKit 상태 업데이트 함수
async function updateLiveKitParticipantState(participantIdentity, controlType, enable) {
  if (!props.room || !props.room.remoteParticipants) {
    console.log('⚠️ [ChatPanel] props.room 또는 remoteParticipants가 없음')
    return
  }

  try {
    const participant = props.room.remoteParticipants.get(participantIdentity)
    if (!participant) {
      console.log('⚠️ [ChatPanel] LiveKit에서 참가자를 찾을 수 없음:', participantIdentity)
      return
    }

    console.log(`🎛️ [ChatPanel] LiveKit 상태 업데이트:`, {
      participantIdentity,
      controlType,
      enable
    })

    switch (controlType) {
      case 'mute_audio':
        // 오디오 트랙 상태 업데이트 (안전한 접근)
        if (participant.audioTracks && participant.audioTracks.forEach) {
          participant.audioTracks.forEach((track) => {
            if (track && track.isSubscribed) {
              track.setEnabled(enable)
              console.log(` [ChatPanel] 오디오 트랙 ${enable ? '활성화' : '비활성화'} 완료:`, track.sid)
            }
          })
        }
        
        // 음소거 상태 업데이트
        if (enable) {
          mutedParticipants.value.delete(participantIdentity)
        } else {
          mutedParticipants.value.add(participantIdentity)
        }
        break
        
      case 'mute_video':
        // 비디오 트랙 상태 업데이트 (화면공유 제외, 안전한 접근)
        if (participant.videoTracks && participant.videoTracks.forEach) {
          participant.videoTracks.forEach((track) => {
            if (track && track.isSubscribed && track.source !== 'screen-share') {
              track.setEnabled(enable)
              console.log(` [ChatPanel] 비디오 트랙 ${enable ? '활성화' : '비활성화'} 완료:`, track.sid)
            }
          })
        }
        
        // 비디오 음소거 상태 업데이트
        if (enable) {
          videoMutedParticipants.value.delete(participantIdentity)
        } else {
          videoMutedParticipants.value.add(participantIdentity)
        }
        break
        
      case 'stop_screen_share':
        // 화면공유 트랙 중지 (안전한 접근)
        if (participant.videoTracks && participant.videoTracks.forEach) {
          participant.videoTracks.forEach((track) => {
            if (track && track.isSubscribed && track.source === 'screen-share') {
              track.setEnabled(false)
              console.log(' [ChatPanel] 화면공유 트랙 중지 완료:', track.sid)
            }
          })
        }
        
        // 화면공유 상태 업데이트
        const profile = participantProfiles_map.value.get(participantIdentity)
        if (profile) {
          profile.isScreenSharing = false
          participantProfiles_map.value.set(participantIdentity, profile)
        }
        break
        
      default:
        console.warn('⚠️ [ChatPanel] 지원하지 않는 제어 타입:', controlType)
        return
    }
    
    console.log(`✅ [ChatPanel] LiveKit 상태 업데이트 완료:`, {
      participantIdentity,
      controlType,
      enable
    })
    
  } catch (error) {
    console.error(`❌ [ChatPanel] LiveKit 상태 업데이트 실패:`, error)
  }
}

// 🆕 제어 액션 텍스트 생성 함수
function getControlActionText(controlType, enable) {
  switch (controlType) {
    case 'mute_audio':
      return enable ? '음소거 해제' : '음소거'
    case 'mute_video':
      return enable ? '화상 활성화' : '화상 비활성화'
    case 'stop_screen_share':
      return '화면공유 중지'
    default:
      return '제어'
  }
}

//  기존 함수들을 통합 함수로 대체
async function toggleAudioMute(participantIdentity, participantName) {
  const isCurrentlyMuted = mutedParticipants.value.has(participantIdentity)
  await controlParticipant(participantIdentity, participantName, 'mute_audio', isCurrentlyMuted)
}

async function toggleVideoMute(participantIdentity, participantName) {
  const isCurrentlyVideoMuted = videoMutedParticipants.value.has(participantIdentity)
  await controlParticipant(participantIdentity, participantName, 'mute_video', isCurrentlyVideoMuted)
}

async function stopScreenShare(participantIdentity, participantName) {
  if (!confirm(`${participantName}님의 화면공유를 중지시키시겠습니까?`)) return
  await controlParticipant(participantIdentity, participantName, 'stop_screen_share', false)
}

// ️ 기존 개별 함수들 제거
// - muteParticipant()
// - unmuteParticipant()
// 이 함수들은 모두 제거되고 위의 통합 함수들로 대체됨

function setupDataReceiver() {
  if (!props.room) return

  // 메시지 수신 처리
  props.room.on(RoomEvent.DataReceived, (payload, participant) => {
    try {
      const decoder = new TextDecoder()
      const dataString = decoder.decode(payload)
      const data = JSON.parse(dataString)

      if (participant.identity !== props.room.localParticipant.identity) {
        if (data.type === 'public_chat') {
          addMessage(
              data.message,
              data.sender || participant.identity,
              data.senderIdentity || participant.identity,
              false,
              false
          )
        } else if (data.type === 'private_chat') {
          addMessage(
              data.message,
              data.sender || participant.identity,
              data.senderIdentity || participant.identity,
              false,
              true,
              data.recipient,
              props.room.localParticipant.identity
          )
        }
      }
    } catch (error) {
      console.error('메시지 파싱 실패:', error)
    }
  })

  // 참가자 입장 처리 (메타데이터에서 프로필 정보 추출)
  props.room.on(RoomEvent.ParticipantConnected, (participant) => {
    console.log('참가자 입장:', participant.identity, participant.metadata)

    try {
      console.log('🔍 [ChatPanel] 참가자 입장 - 원본 메타데이터:', participant.metadata)
      const metadata = JSON.parse(participant.metadata || '{}')
      console.log('🔍 [ChatPanel] 참가자 입장 - 파싱된 메타데이터:', metadata)
      console.log('🔍 [ChatPanel] 참가자 입장 - 메타데이터 필드 확인:', {
        'metadata.participantId': metadata.participantId,
        'metadata.profileImageUrl': metadata.profileImageUrl,
        'metadata.accessToken': metadata.accessToken,
        'metadata.username': metadata.username,
        'metadata.isHost': metadata.isHost
      })

      const profileData = {
        participantId: metadata.participantId || 'anonymous',
        username: metadata.username || participant.name,
        profileImageUrl: metadata.profileImageUrl || null,
        accessToken: metadata.accessToken || null,
        isGuest: metadata.isGuest || false,
        isHost: metadata.isHost || false,
        name: participant.name,
        isConnected: true,
        isScreenSharing: false // 🆕 화면공유 상태 추가
      }
      
      console.log('✅ [ChatPanel] 참가자 입장 - 게스트 상태 확인:', {
        identity: participant.identity,
        isGuest: profileData.isGuest,
        metadata_isGuest: metadata.isGuest,
        isHost: profileData.isHost,
        metadata_isHost: metadata.isHost,
        hasAccessToken: !!metadata.accessToken,
        username: profileData.username
      })
      
      console.log('✅ [ChatPanel] 참가자 입장 - 프로필 데이터:', profileData)
      participantProfiles_map.value.set(participant.identity, profileData)
    } catch (error) {
      console.error('❌ [ChatPanel] 참가자 입장 - 메타데이터 파싱 실패:', error)
      console.log('📄 [ChatPanel] 실패한 메타데이터:', participant.metadata)
      participantProfiles_map.value.set(participant.identity, {
        username: participant.name,
        name: participant.name,
        profileImageUrl: null,
        accessToken: null,
        isGuest: false,
        isHost: false,
        isConnected: true,
        isScreenSharing: false //  화면공유 상태 추가
      })
    }

    addMessage(`${participant.name || participant.identity}님이 입장했습니다.`, 'System', null, true)
  })

  // ✅ 참가자 퇴장 처리 - 수정된 버전
  props.room.on(RoomEvent.ParticipantDisconnected, (participant) => {
    console.log('참가자 퇴장:', participant.identity)

    // 참가자 정보를 완전히 제거
    participantProfiles_map.value.delete(participant.identity)

    addMessage(`${participant.name || participant.identity}님이 퇴장했습니다.`, 'System', null, true)

    // ✅ 현재 대화 중인 상대가 퇴장한 경우 처리
    if (selectedParticipant.value === participant.identity) {
      selectedParticipant.value = ''
      chatMode.value = 'private' // 개인 채팅 목록으로 돌아가기
      addMessage('대화 상대가 퇴장하여 개인 채팅 목록으로 돌아갑니다.', 'System', null, true)
    }
  })

  // ✅ 백엔드에서 강제로 제거된 참가자 처리
  props.room.on(RoomEvent.ParticipantRemoved, (participant) => {
    console.log('🚪 [ChatPanel] ====== PARTICIPANT_REMOVED 이벤트 수신 ======')
    console.log('🚪 [ChatPanel] 이벤트 발생 시간:', new Date().toISOString())
    console.log('🚪 [ChatPanel] 제거된 참가자 정보:', {
      identity: participant.identity,
      name: participant.name,
      metadata: participant.metadata,
      isConnected: participant.isConnected
    })
    console.log('🚪 [ChatPanel] 현재 채팅 상태:', {
      chatMode: chatMode.value,
      selectedParticipant: selectedParticipant.value,
      participantProfilesCount: participantProfiles_map.value.size,
      mutedParticipantsCount: mutedParticipants.value.size
    })
    
    // 참가자 정보를 완전히 제거
    const hadProfile = participantProfiles_map.value.has(participant.identity)
    participantProfiles_map.value.delete(participant.identity)
    console.log('🗑️ [ChatPanel] 참가자 프로필 제거:', {
      identity: participant.identity,
      hadProfile: hadProfile,
      remainingProfiles: participantProfiles_map.value.size
    })
    
    // 시스템 메시지 추가
    addMessage(`${participant.name || participant.identity}님이 강제로 내쫓겼습니다.`, 'System', null, true)
    console.log('💬 [ChatPanel] 강제 제거 시스템 메시지 추가 완료')
    
    // ✅ 현재 대화 중인 상대가 제거된 경우 처리
    if (selectedParticipant.value === participant.identity) {
      console.log('💬 [ChatPanel] 현재 대화 상대가 강제 제거됨, 채팅 모드 변경')
      selectedParticipant.value = ''
      chatMode.value = 'private' // 개인 채팅 목록으로 돌아가기
      addMessage('대화 상대가 강제로 제거되어 개인 채팅 목록으로 돌아갑니다.', 'System', null, true)
    }
    
    // 음소거 상태에서도 제거
    const wasMuted = mutedParticipants.value.has(participant.identity)
    mutedParticipants.value.delete(participant.identity)
    console.log('🔇 [ChatPanel] 음소거 상태 정리:', {
      identity: participant.identity,
      wasMuted: wasMuted,
      remainingMuted: mutedParticipants.value.size
    })

    const wasVideoMuted = videoMutedParticipants.value.has(participant.identity)
    videoMutedParticipants.value.delete(participant.identity)
    console.log('📹 [ChatPanel] 비디오 음소거 상태 정리:', {
      identity: participant.identity,
      wasVideoMuted: wasVideoMuted,
      remainingVideoMuted: videoMutedParticipants.value.size
    })
    
    console.log('✅ [ChatPanel] ====== PARTICIPANT_REMOVED 이벤트 처리 완료 ======')
  })
}

// 저장된 채팅 기록 로드
async function loadChatHistory() {
  if (!props.roomInfo?.roomCode) return

  try {
    const response = await fetch(`${APPLICATION_SERVER_URL}api/chat/history/${props.roomInfo.roomCode}`)
    if (response.ok) {
      const history = await response.json()

      // 기존 채팅 기록을 메시지 목록에 추가
      history.forEach(msg => {
        // 자신의 메시지면 senderIdentity 설정
        const senderIdentity = msg.senderName === props.participantName ? props.room?.localParticipant?.identity : null
        addMessage(
            msg.content,
            msg.senderName,
            senderIdentity,
            false,
            false,
            null,
            null
        )
      })
    }
  } catch (error) {
    console.error('채팅 기록 로드 실패:', error)
  }
}

function closeChat() {
  emit('close')
}

onMounted(() => {
  setupDataReceiver()
  
  // 📡 프로필 업데이트 이벤트 리스너 추가
  const handleProfileUpdate = (event) => {
    const { participantIdentity, participantId, participantName, profileImageUrl, username, isHost, isGuest, isConnected } = event.detail
    
    console.log('🖼️ [ChatPanel] 프로필 업데이트 이벤트 수신:', event.detail)
    
    const profileData = {
      participantId: participantId || 'anonymous',
      username: username || participantName,
      profileImageUrl: profileImageUrl || null,
      accessToken: null,
      isGuest: isGuest, // ✅ isGuest 플래그를 직접 사용
      isHost: isHost || false, // isHost 정보 추가
      name: participantName,
      isConnected: isConnected
    }
    
    console.log('🖼️ [ChatPanel] 프로필 업데이트 - 게스트 상태 확인:', {
      identity: participantIdentity,
      isGuest: profileData.isGuest,
      event_isGuest: isGuest,
      isHost: profileData.isHost,
      event_isHost: isHost,
      username: profileData.username
    })
    
    console.log('✅ [ChatPanel] 프로필 데이터 업데이트:', profileData)
    participantProfiles_map.value.set(participantIdentity, profileData)
    
    // 전체 프로필 맵 상태 로그
    console.log('📊 [ChatPanel] 업데이트된 프로필 맵:')
    participantProfiles_map.value.forEach((profile, identity) => {
      console.log(`  👤 ${identity}:`, profile)
    })
  }
  
  window.addEventListener('participant-profile-update', handleProfileUpdate)
  
  // cleanup 함수를 저장해서 onUnmounted에서 사용
  window.__chatPanelProfileUpdateHandler = handleProfileUpdate

  // 로컬 참가자(자신) 정보 추가
  if (props.room.localParticipant) {
    try {
      console.log('🔍 [ChatPanel] 로컬 참가자 원본 메타데이터:', props.room.localParticipant.metadata)
      const metadata = JSON.parse(props.room.localParticipant.metadata || '{}')
      console.log('🔍 [ChatPanel] 로컬 참가자 파싱된 메타데이터:', metadata)
      console.log('🔍 [ChatPanel] 로컬 참가자 메타데이터 필드 확인:', {
        'metadata.participantId': metadata.participantId,
        'metadata.profileImageUrl': metadata.profileImageUrl,
        'metadata.accessToken': metadata.accessToken,
        'metadata.username': metadata.username,
        'metadata.isHost': metadata.isHost
      })
      
      const profileData = {
        participantId: metadata.participantId || 'anonymous',
        username: metadata.username || props.participantName,
        profileImageUrl: metadata.profileImageUrl || null,
        accessToken: metadata.accessToken || null,
        isGuest: metadata.isGuest || false,
        isHost: metadata.isHost || false,
        name: props.participantName,
        isConnected: true
      }
      
      console.log('✅ [ChatPanel] 로컬 참가자 프로필 데이터:', profileData)
      participantProfiles_map.value.set(props.room.localParticipant.identity, profileData)
    } catch (error) {
      console.error('❌ [ChatPanel] 로컬 참가자 메타데이터 파싱 실패:', error)
      console.log('📄 [ChatPanel] 실패한 메타데이터:', props.room.localParticipant.metadata)
    }
  }

  // 기존 참가자들 정보 추가
  if (props.room.remoteParticipants) {
    console.log('🔍 [ChatPanel] 기존 참가자 수:', props.room.remoteParticipants.size)
    props.room.remoteParticipants.forEach((participant) => {
      try {
        console.log('🔍 [ChatPanel] 기존 참가자 - 원본 메타데이터:', participant.metadata)
        const metadata = JSON.parse(participant.metadata || '{}')
        console.log('🔍 [ChatPanel] 기존 참가자 - 파싱된 메타데이터:', metadata)
        
        const profileData = {
          participantId: metadata.participantId,
          username: metadata.username || participant.name,
          profileImageUrl: metadata.profileImageUrl,
          accessToken: metadata.accessToken || null,
          isGuest: metadata.isGuest || false,
          isHost: metadata.isHost || false,
          name: participant.name,
          isConnected: true
        }
        
        console.log('✅ [ChatPanel] 기존 참가자 - 프로필 데이터:', profileData)
        participantProfiles_map.value.set(participant.identity, profileData)
      } catch (error) {
        console.error('❌ [ChatPanel] 기존 참가자 - 메타데이터 파싱 실패:', error)
        console.log('📄 [ChatPanel] 실패한 메타데이터:', participant.metadata)
        participantProfiles_map.value.set(participant.identity, {
          username: participant.name,
          name: participant.name,
          profileImageUrl: null,
          accessToken: null,
          isGuest: false,
          isHost: false,
          isConnected: true
        })
      }
    })
  }

  // 저장된 채팅 기록 로드
  loadChatHistory()

  addMessage('채팅방에 입장했습니다.', 'System', null, true)
  
  // ✅ 프로필 맵 상태 한 번에 확인
  setTimeout(() => {
    console.log('📊 [ChatPanel] 전체 프로필 맵 상태:')
    participantProfiles_map.value.forEach((profile, identity) => {
      console.log(`  👤 ${identity}:`, {
        username: profile.username,
        profileImageUrl: profile.profileImageUrl,
        accessToken: !!profile.accessToken,
        isConnected: profile.isConnected,
        isHost: profile.isHost
      })
    })
    
    // 호스트 권한 상태 확인
    console.log('👑 [ChatPanel] 호스트 권한 상태:', {
      isHost: isHost.value,
      roomInfo_hostUserId: props.roomInfo?.hostUserId,
      authStore_userId: authStore.user?.id,
      localParticipant_metadata: props.room?.localParticipant?.metadata
    })
    
    // participantProfiles computed 상태 확인
    console.log('📊 [ChatPanel] participantProfiles 상태:', {
      profiles_count: participantProfiles.value.length,
      profiles: participantProfiles.value.map(p => ({ id: p.id, name: p.name }))
    })
  }, 2000)
})

onUnmounted(() => {
  // 프로필 업데이트 이벤트 리스너 제거
  if (window.__chatPanelProfileUpdateHandler) {
    window.removeEventListener('participant-profile-update', window.__chatPanelProfileUpdateHandler)
    delete window.__chatPanelProfileUpdateHandler
  }
  
  if (props.room) {
    // ✅ 모든 이벤트 리스너 제거 (함수 참조 없이)
    try {
      props.room.removeAllListeners(RoomEvent.DataReceived)
      props.room.removeAllListeners(RoomEvent.ParticipantConnected)  
      props.room.removeAllListeners(RoomEvent.ParticipantDisconnected)
      props.room.removeAllListeners(RoomEvent.ParticipantRemoved)
    } catch (error) {
      console.warn('ChatPanel 이벤트 리스너 제거 실패:', error)
    }
  }
})
</script>

<style scoped>
/* 기존 스타일과 동일 */
.chat-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  background-color: #19181B;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
  position: relative;
}

.chat-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 15px 20px;
  background-color: #19181B;
  color: #FFFFFF;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
  flex-shrink: 0;
}

.header-content {
  flex: 1;
  display: flex;
  align-items: center;
}

.header-content h3 {
  margin: 0;
  font-size: 16px;
  font-weight: bold;
  color: #FFFFFF;
}

.private-chat-header {
  display: flex;
  align-items: center;
  gap: 10px;
}

.back-button {
  background: none;
  border: none;
  color: white;
  font-size: 20px;
  cursor: pointer;
  padding: 5px;
  border-radius: 50%;
  width: 30px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background-color 0.2s;
}

.back-button:hover {
  background-color: rgba(255, 255, 255, 0.2);
}

.participant-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.participant-avatar, .sender-avatar {
  width: 35px;
  height: 35px;
  border-radius: 50%;
  overflow: hidden;
  background-color: rgba(255, 255, 255, 0.2);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: bold;
  font-size: 14px;
}

.participant-avatar img, .sender-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-text {
  font-weight: bold;
  font-size: 14px;
  color: #666;
}

.participant-info h3 {
  margin: 0;
  font-size: 14px;
  color: #FFFFFF;
}

.online-status {
  font-size: 12px;
  opacity: 0.8;
}

.online-status.online {
  color: #90EE90;
}

.close-button {
  background: none;
  border: none;
  color: white;
  font-size: 24px;
  cursor: pointer;
  padding: 0;
  width: 30px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  transition: background-color 0.2s;
  flex-shrink: 0;
}

.close-button:hover {
  background-color: rgba(255, 255, 255, 0.2);
}

.chat-tabs {
  display: flex;
  background-color: #19181B;
  border-bottom: 1px solid #e9ecef;
  flex-shrink: 0;
}

.tab-button {
  flex: 1;
  padding: 12px;
  background: #19181B;
  border: none;
  cursor: pointer;
  font-weight: bold;
  color: #ffffff;
  border-bottom: 3px solid transparent;
  transition: all 0.2s;
  border: 1px solid #3b3b3b;
}

.tab-button.active {
  color: #007bff;
  border-bottom-color: #007bff;
  background-color: #424243;
  border: 1px solid #3b3b3b;
}

.tab-button:hover:not(.active) {
  background-color: #e9ecef;
}

/* ✅ 메인 콘텐츠 영역 */
.chat-content {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.chat-content.with-input {
  padding-bottom: 90px;
}

/* ✅ 메시지 컨테이너 */
.messages-container {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 0;
  margin-bottom: 0;
}

/* ✅ 참가자 목록 */
.participants-list {
  flex: 1;
  overflow-y: auto;
  min-height: 0;
  margin-bottom: 0;
}

.participant-item {
  display: flex;
  align-items: center;
  padding: 15px 20px;
  cursor: pointer;
  border-bottom: 1px solid #f1f3f5;
  transition: background-color 0.2s;
  min-height: 80px; /* 🆕 최소 높이 설정 */
}

.participant-item:hover {
  background-color: #19181B;
}

.participant-item:last-child {
  border-bottom: none;
}

.participant-item .participant-avatar {
  width: 45px;
  height: 45px;
  background-color: #007bff;
  color: black;
  margin-right: 15px;
  font-size: 16px;
}

.participant-details {
  flex: 1;
}

.participant-name {
  color: black;
  font-weight: bold;
  margin-bottom: 4px;
  display: flex;
  align-items: center;
  gap: 5px;
  color: #FFFFFF;
}

.online-dot {
  width: 8px;
  height: 8px;
  background-color: #28a745;
  border-radius: 50%;
}

.guest-badge {
  background-color: #ffc107;
  color: #000;
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 10px;
  margin-left: 5px;
  display: inline-block;
  white-space: nowrap;
  flex-shrink: 0;
}

.host-badge {
  background-color: #ffd700;
  color: #484327;
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 10px;
  margin-left: 5px;
  font-weight: bold;
  display: inline-block;
  white-space: nowrap;
  flex-shrink: 0;
}

.last-message {
  color: #6c757d;
  font-size: 14px;
  margin-bottom: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.last-message-time {
  color: #adb5bd;
  font-size: 12px;
}

.unread-badge {
  background-color: #dc3545;
  color: white;
  border-radius: 10px;
  padding: 2px 6px;
  font-size: 12px;
  font-weight: bold;
  min-width: 18px;
  text-align: center;
}

.message {
  display: flex;
  flex-direction: column;
  max-width: 80%;
}

.message.own-message {
  align-self: flex-end;
  align-items: flex-end;
}

.message.system-message {
  align-self: center;
  max-width: 100%;
  text-align: center;
}

.message-header {
  display: flex;
  gap: 8px;
  margin-bottom: 4px;
  font-size: 12px;
  color: #6c757d;
  align-items: center;
}

.message-header.own {
  justify-content: flex-end;
}

.sender-info {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: nowrap;
}

.sender {
  font-weight: bold;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  display: inline-block;
}

.timestamp {
  opacity: 0.7;
}

.message-content {
  background-color: #3d3d3d;
  padding: 10px 12px;
  border-radius: 18px;
  word-wrap: break-word;
  font-size: 14px;
  line-height: 1.4;
  color: #FFFFFF;
  white-space: pre-wrap;
}

.own-message .message-content {
  background-color: #3d3d3d;
;
  color: white;
}

.system-message .message-content {
  background-color: #3d3d3d;
  color: #6c757d;
  font-style: italic;
  text-align: center;
  border-radius: 12px;
}

/* ✅ 개인 채팅 메시지 스타일 개선 */
.private-message .message-header {
  margin-bottom: 6px;
}

.private-message .sender-info .sender {
  color: #007bff !important; /* ✅ 파란색으로 강제 적용 */
  font-weight: 600;
}

.private-message.own-message .message-header {
  color: #6c757d;
}

.private-message .message-content {
  background-color: #3d3d3d;
  border: 1px solid #9a9a9a;
}

.private-message.own-message .message-content {
  background-color: #3d3d3d;
  color: #FFFFFF;
}

.no-messages, .no-participants {
  text-align: center;
  color: #FFFFFF;
  font-style: italic;
  padding: 30px 20px;
  background-color: #19181B;
  border-radius: 8px;
  margin: 20px;
}

/* ✅ 참가자 목록이 비어있을 때 스타일 개선 */
.no-participants {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 200px;
}

.message-input-container {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 15px;
  border-top: 1px solid #e9ecef;
  background-color: #19181B;
  display: flex;
  gap: 10px;
  align-items: flex-end;
  z-index: 1000;
  box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.1);
}

.message-input {
  flex: 1;
  border: 1px solid #ced4da;
  border-radius: 20px;
  padding: 12px 16px;
  resize: none;
  font-family: inherit;
  font-size: 14px;
  outline: none;
  transition: border-color 0.2s;
  background-color: #19181B;
  max-height: 100px;
  color: #FFFFFF;
}

.message-input:focus {
  border-color: #007bff;
  box-shadow: 0 0 0 2px rgba(0, 123, 255, 0.25);
}

.send-button {
  background-color: #007bff;
  color: white;
  border: none;
  border-radius: 20px;
  padding: 12px 20px;
  cursor: pointer;
  font-size: 14px;
  font-weight: bold;
  transition: background-color 0.2s;
  white-space: nowrap;
}

.send-button:hover:not(:disabled) {
  background-color: #0056b3;
}

.send-button:disabled {
  background-color: #6c757d;
  cursor: not-allowed;
}

.input-controls {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
}

.character-count {
  color: white;
  font-size: 12px;
  opacity: 0.8;
}

/* 스크롤바 스타일 */
.messages-container::-webkit-scrollbar,
.participants-list::-webkit-scrollbar {
  width: 6px;
}

.messages-container::-webkit-scrollbar-track,
.participants-list::-webkit-scrollbar-track {
  background: #f1f1f1;
}

.messages-container::-webkit-scrollbar-thumb,
.participants-list::-webkit-scrollbar-thumb {
  background: #c1c1c1;
  border-radius: 3px;
}

.messages-container::-webkit-scrollbar-thumb:hover,
.participants-list::-webkit-scrollbar-thumb:hover {
  background: #a8a8a8;
}

/* 호스트 전용 권한 버튼 스타일 */
.host-controls {
  display: flex;
  gap: 3px;
  margin-left: 10px;
  flex-wrap: nowrap;
  align-items: center;
}

.control-btn {
  background: none;
  border: none;
  cursor: pointer;
  color: #FFFFFF;
  padding: 3px;
  border-radius: 4px;
  font-size: 14px;
  transition: all 0.2s;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
}

.control-btn:hover {
  background-color: rgba(0, 123, 255, 0.1);
  transform: scale(1.1);
}

.kick-btn:hover {
  background-color: rgba(220, 53, 69, 0.1);
  color: #dc3545;
}

.mute-btn:hover {
  background-color: rgba(255, 193, 7, 0.1);
  color: #ffc107;
}

.unmute-btn:hover {
  background-color: rgba(40, 167, 69, 0.1);
  color: #28a745;
}

.mute-video-btn:hover {
  background-color: rgba(255, 193, 7, 0.1);
  color: #ffc107;
}

.unmute-video-btn:hover {
  background-color: rgba(40, 167, 69, 0.1);
  color: #28a745;
}

.stop-screen-btn:hover {
  background-color: rgba(220, 53, 69, 0.1);
  color: #dc3545;
}

.control-btn:active {
  transform: scale(0.95);
}

/* 🆕 참가자 아이템 높이 조정 (버튼이 많아질 수 있음) */
.participant-item {
  display: flex;
  align-items: center;
  padding: 15px 20px;
  cursor: pointer;
  border-bottom: 1px solid #f1f3f5;
  transition: background-color 0.2s;
  min-height: 80px; /* 🆕 최소 높이 설정 */
}

/* 🆕 호스트 컨트롤 영역이 길어질 수 있으므로 flex-wrap 적용 */
.host-controls {
  display: flex;
  gap: 3px;
  margin-left: 10px;
  flex-wrap: nowrap;
  align-items: center;
}

/* ✅ 버튼들이 많아질 때를 대비한 반응형 디자인 */
@media (max-width: 480px) {
  .host-controls {
    gap: 2px;
  }
  
  .control-btn {
    width: 24px;
    height: 24px;
    font-size: 12px;
    padding: 2px;
  }
  
  .participant-item {
    padding: 12px 15px;
    min-height: 70px;
  }
}
</style>
