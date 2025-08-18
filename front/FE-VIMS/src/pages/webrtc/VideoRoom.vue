<script setup>
import { ref, computed, onMounted, onUnmounted, markRaw, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Room, RoomEvent, Track, ParticipantEvent } from 'livekit-client'
import VideoLayout from '../../components/webrtc/VideoLayout.vue'
import ControlPanel from '../../components/webrtc/ControlPanel.vue'
import ChatPanel from '../../components/webrtc/ChatPanel.vue'
import { useAuthStore } from '../../stores/auth.js'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

// ========== 상태 변수들 ==========
const roomId = ref(null)
const roomCode = ref('')
const token = ref('')
const participantName = ref('')
const roomName = ref('')
const isGuest = ref(false)
const participantId = ref('')
const profileImageUrl = ref('')
const hostName = ref('')
const hostUserId = ref(null) // ✅ hostUserId 저장용 ref 추가
const maxParticipants = ref(10)
const isHost = ref(false)

const room = ref(null)
const isConnected = ref(false)
const isConnecting = ref(false)
const roomJoined = ref(false)
const error = ref('')

const localTrack = ref(null)
const remoteTracksMap = ref(new Map())
const mainVideoTrack = ref(null)
const mainVideoParticipant = ref('')
const isMainVideoLocal = ref(false)
const activeSpeakers = ref(new Set())

const screenShareTrack = ref(null)
const screenShareParticipant = ref('')
const isScreenSharing = ref(false)
const isChatOpen = ref(false)
const layoutMode = ref('top-bottom')

const isLeaving = ref(false)
const isBeforeUnloadHandled = ref(false)
const isInitialLoading = ref(true) // ✅ 초기 로딩 상태

// 🆕 강퇴 상태 추적
const isKicked = ref(false)
const kickMessage = ref('')

// ✅ 호스트 여부 캐싱 (JWT 토큰 메타데이터에서 추출)
const isCurrentHost = ref(false)

const LIVEKIT_URL = import.meta.env.VITE_LIVEKIT_URL
const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'
// ✅ 화면공유 감지 인터벌 추가
let screenShareCheckInterval = null

// ========== Computed Properties ==========
const roomInfoData = computed(() => {
  const data = {
    id: roomId.value,
    title: roomName.value,
    roomCode: roomCode.value,
    hostName: hostName.value,
    maxParticipants: maxParticipants.value,
    hostUserId: hostUserId.value // ✅ hostUserId ref 사용
  }
  
  console.log('📋 [VideoRoom] roomInfoData 계산됨:', data)
  return data
})

const allVideoTracks = computed(() => {
  const tracks = []

  // Add local camera track
  if (localTrack.value) {
    tracks.push({
      track: localTrack.value,
      participantIdentity: participantName.value,
      isLocal: true,
      isScreenShare: false,
      key: 'local_camera'
    })
    console.log('📹 [VideoRoom] Added local camera to allVideoTracks')
  }

  // Add local screen share track
  if (screenShareTrack.value && isScreenSharing.value) {
    tracks.push({
      track: screenShareTrack.value,
      participantIdentity: participantName.value,
      isLocal: true,
      isScreenShare: true,
      key: 'local_screen_share'
    })
    console.log('📺 [VideoRoom] Added local screen share to allVideoTracks')
  }

  // Add remote tracks (both camera and screen share)
  remoteTracksMap.value.forEach((trackInfo, trackSid) => {
    if (trackInfo.track && trackInfo.track.kind === 'video') {
      const trackData = {
        track: trackInfo.track,
        participantIdentity: trackInfo.participantIdentity,
        isLocal: false,
        isScreenShare: (trackInfo.trackSource || trackInfo.track.source) === Track.Source.ScreenShare,
        trackSid: trackSid,
        key: `remote_${trackSid}`
      }
      tracks.push(trackData)
      console.log('📹 [VideoRoom] Added remote track to allVideoTracks:', {
        participant: trackInfo.participantIdentity,
        trackSid: trackSid,
        actualTrackSid: trackInfo.track.sid,
        isScreenShare: trackInfo.track.source === Track.Source.ScreenShare,
        trackSource: trackInfo.track.source,
        mapKey: trackSid,
        actualKey: trackInfo.track.sid,
        trackDataPushed: {
          participantIdentity: trackData.participantIdentity,
          isScreenShare: trackData.isScreenShare,
          trackSid: trackData.trackSid
        }
      })
    }
  })

  console.log('📊 [VideoRoom] allVideoTracks computed:', tracks.length, 'tracks')
  
  // Remove duplicates by participant and track type
  const uniqueTracks = []
  const seenKeys = new Set()
  
  tracks.forEach((trackInfo, index) => {
    const key = `${trackInfo.participantIdentity}_${trackInfo.isScreenShare ? 'screen' : 'camera'}_${trackInfo.track?.sid}`
    if (seenKeys.has(key)) {
      console.warn('⚠️ [VideoRoom] Duplicate track removed:', key, 'at index', index)
    } else {
      seenKeys.add(key)
      uniqueTracks.push(trackInfo)
      console.log('✅ [VideoRoom] Unique track added:', {
        participant: trackInfo.participantIdentity,
        isScreenShare: trackInfo.isScreenShare,
        trackSid: trackInfo.track?.sid,
        key: key
      })
    }
  })

  console.log('📊 [VideoRoom] Final unique tracks:', uniqueTracks.length, 'tracks')
  return uniqueTracks
})

// ✅ 새로고침 방지 함수 정의
const handleBeforeUnload = (e) => {
  // ✅ 초기 로딩 중, 회의 종료 중이거나 나가기 처리 중일 때는 확인 메시지 표시 안함
  if (isInitialLoading.value || isBeforeUnloadHandled.value || isLeaving.value || window.isLeavingRoom) {
    console.log('🔍 [VideoRoom] beforeunload 스킵:', { 
      isInitialLoading: isInitialLoading.value,
      isBeforeUnloadHandled: isBeforeUnloadHandled.value, 
      isLeaving: isLeaving.value,
      windowIsLeavingRoom: window.isLeavingRoom 
    })
    return
  }

  // 🆕 강퇴된 경우 확인 메시지 표시 안함
  if (isKicked.value) {
    console.log('🚫 [VideoRoom] 강퇴된 참가자 - beforeunload 확인 메시지 표시 안함')
    return
  }
  
  console.log('⚠️ [VideoRoom] beforeunload 확인 메시지 표시')
  e.preventDefault()
  e.returnValue = '화상회의 중입니다. 정말로 페이지를 나가시겠습니까?'
  return '화상회의 중입니다. 정말로 페이지를 나가시겠습니까?'
}

// ========== 생명주기 ==========
onMounted(async () => {
  console.log('🚀🚀🚀 [VideoRoom] 컴포넌트 마운트 시작 - 타임스탬프:', new Date().toISOString())
  
  // ✅ beforeunload 핸들러 등록 (초기 로딩 중에는 비활성화됨)
  window.addEventListener('beforeunload', handleBeforeUnload)
  console.log('🔍 [VideoRoom] beforeunload 핸들러 등록 (초기 로딩 중)')

  // ✅ 먼저 authStore 인증 상태 확인 및 복원
  console.log('🔍 [VideoRoom] authStore 인증 상태 체크 시작')
  await authStore.checkAuth()
  console.log('🔍 [VideoRoom] authStore 인증 상태 체크 완료:', {
    user: authStore.user,
    isAuthenticated: authStore.isAuthenticated,
    accessToken: !!authStore.accessToken
  })

  // ✅ URL에서 방코드와 토큰 추출
  roomCode.value = route.params.roomCode
  token.value = route.query.token
  
  console.log('🔍 [VideoRoom] URL에서 추출된 정보:', {
    roomCode: roomCode.value,
    token: token.value ? '있음' : '없음',
    tokenLength: token.value ? token.value.length : 0
  })
  
  // ✅ 방 정보는 REST API로 가져오기
  if (roomCode.value) {
    await fetchRoomInfo()
  }

  // ✅ 1. 먼저 authStore.user에서 사용자 정보 설정 (인증된 사용자)
  console.log('🔍 [VideoRoom] authStore 상태 확인:', {
    user: authStore.user,
    username: authStore.user?.username,
    id: authStore.user?.id,
    profileImageUrl: authStore.user?.profileImageUrl,
    accessToken: !!authStore.accessToken
  })
  console.log('🔍 [VideoRoom] authStore.user 전체 구조:', authStore.user)
  
  if (authStore.user) {
    participantName.value = authStore.user.username
    participantId.value = authStore.user.id
    profileImageUrl.value = authStore.user.profileImageUrl || ''
    console.log('✅ [VideoRoom] authStore.user에서 정보 설정:', {
      participantName: participantName.value,
      participantId: participantId.value,
      profileImageUrl: profileImageUrl.value
    })
  } else {
    console.log('⚠️ [VideoRoom] authStore.user가 없음!')
  }

  // ✅ 2. 쿼리 파라미터가 있으면 덮어쓰기 (게스트 등의 경우)
  if (route.query.participantName) {
    participantName.value = route.query.participantName
    console.log('✅ [VideoRoom] 쿼리에서 participantName 덮어쓰기:', participantName.value)
    
    // 쿼리에서 이름이 왔는데 authStore.user가 없으면 게스트
    if (!authStore.user) {
      isGuest.value = true
      console.log('✅ [VideoRoom] 쿼리 파라미터 + authStore.user 없음 → 게스트로 설정')
    } else {
      isGuest.value = false
      console.log('✅ [VideoRoom] authStore.user 있음 → 게스트 아님')
    }
  }

  // ✅ 토큰에서 isGuest와 isHost 정보 추출
  if (token.value) {
    try {
      // JWT 형식 검증 (3개 부분으로 나뉘어야 함)
      const tokenParts = token.value.split('.')
      if (tokenParts.length !== 3) {
        throw new Error('토큰 형식이 올바르지 않습니다')
      }

      // Base64 디코딩 전에 패딩 추가
      let payload = tokenParts[1]
      // Base64 패딩 추가 (4의 배수가 되도록)
      while (payload.length % 4) {
        payload += '='
      }
      
      // URL-safe Base64 디코딩을 위한 문자 변환
      payload = payload.replace(/-/g, '+').replace(/_/g, '/')
      
      let tokenPayload
      try {
        // Base64 디코딩 후 UTF-8 디코딩
        const decodedBytes = atob(payload)
        const decodedText = decodeURIComponent(escape(decodedBytes))
        tokenPayload = JSON.parse(decodedText)
      } catch (unicodeError) {
        // UTF-8 디코딩 실패시 일반 atob 시도
        console.warn('UTF-8 디코딩 실패, 일반 디코딩 시도:', unicodeError)
        tokenPayload = JSON.parse(atob(payload))
      }
      
      console.log('🔍 [VideoRoom] 토큰 페이로드:', tokenPayload)
      console.log('🔍 [VideoRoom] 토큰 전체 구조:', JSON.stringify(tokenPayload, null, 2))
      console.log('🔍 [VideoRoom] 현재 participantName:', participantName.value)
      console.log('🔍 [VideoRoom] authStore.user:', authStore.user)
      
      // ✅ 3. 토큰에서 이름을 확인하여 보완
      if (tokenPayload.name) {
        // authStore.user가 없거나, participantName이 설정되지 않은 경우 토큰 이름 사용
        if (!authStore.user || !participantName.value) {
          participantName.value = tokenPayload.name
          console.log('✅ [VideoRoom] 토큰에서 participantName 설정:', participantName.value)
        } else {
          console.log('✅ [VideoRoom] 토큰 이름 확인:', tokenPayload.name, '(authStore.user 우선 사용)')
        }
      }
      
      // ✅ 호스트 권한 확인 (상세 로그)
      console.log('🔍 [VideoRoom] 호스트 권한 확인:', {
        'tokenPayload.video': tokenPayload.video,
        'tokenPayload.video?.roomCreate': tokenPayload.video?.roomCreate,
        'tokenPayload.video?.roomAdmin': tokenPayload.video?.roomAdmin,
        'tokenPayload.video?.room': tokenPayload.video?.room,
        'roomCreate 권한': !!(tokenPayload.video && tokenPayload.video.roomCreate),
        'roomAdmin 권한': !!(tokenPayload.video && tokenPayload.video.roomAdmin)
      })
      
      // isHost: roomCreate 또는 roomAdmin 권한이 있으면 호스트
      isHost.value = !!(tokenPayload.video && (tokenPayload.video.roomCreate || tokenPayload.video.roomAdmin))
      isCurrentHost.value = isHost.value  // ✅ isCurrentHost도 동기화
      
      console.log('✅ [VideoRoom] 호스트 권한 설정 완료:', {
        'isHost.value': isHost.value,
        'isCurrentHost.value': isCurrentHost.value,
        'tokenPayload.video.roomCreate': tokenPayload.video?.roomCreate,
        'tokenPayload.video.roomAdmin': tokenPayload.video?.roomAdmin
      })
      
      // isGuest: authStore.user가 없으면 게스트 (단, 호스트는 게스트가 아님)
      isGuest.value = !authStore.user && !isHost.value
      
      console.log('🔍 [VideoRoom] 게스트 판별 상세:', {
        'authStore.user': !!authStore.user,
        'authStore.user.username': authStore.user?.username,
        'isHost.value': isHost.value,
        'calculated isGuest': isGuest.value,
        '게스트 조건1 (!user)': !authStore.user,
        '게스트 조건2 (!isHost)': !isHost.value
      })
      
      console.log('✅ [VideoRoom] 토큰 정보 추출:', {
        participantName: participantName.value,
        isHost: isHost.value,
        isCurrentHost: isCurrentHost.value,
        isGuest: isGuest.value,
        tokenPayload: tokenPayload.video,
        tokenSub: tokenPayload.sub
      })
    } catch (err) {
      console.warn('토큰에서 정보 추출 실패:', err)
      console.log('토큰 원본:', token.value)
      
      // 토큰 파싱 실패 시 기본값 설정
      isHost.value = false
      isGuest.value = !authStore.user
      
      console.log('🔍 [VideoRoom] 토큰 파싱 실패 - 게스트 판별:', {
        'authStore.user': !!authStore.user,
        'authStore.user.username': authStore.user?.username,
        'isHost.value': isHost.value,
        'fallback isGuest': isGuest.value,
        '게스트 조건1 (!user)': !authStore.user
      })
      
      // 토큰이 있으면 일단 연결 시도
      console.log('토큰 파싱 실패했지만 연결을 시도합니다')
    }
  }

  console.log('🎯 [VideoRoom] 시작:', {
    roomCode: roomCode.value,
    token: token.value ? '있음' : '없음',
    tokenLength: token.value ? token.value.length : 0,
    participantName: participantName.value,
    roomName: roomName.value,
    isGuest: isGuest.value,
    hostName: hostName.value,
    isHost: isHost.value
  })

  // ✅ 토큰이 있으면 바로 입장 (participantName이 없어도 시도)
  if (token.value && roomCode.value) {
    console.log('🎬🎬 [VideoRoom] 토큰 있음 - 바로 입장 (onMounted에서)')
    console.log('🎬🎬 [VideoRoom] connectToRoom 호출 직전')
    
    // ✅ 최종 확인: participantName이 여전히 없거나 '익명 사용자'면 기본값 설정
    if (!participantName.value || participantName.value === '익명 사용자') {
      if (authStore.user?.username) {
        participantName.value = authStore.user.username
        participantId.value = authStore.user.id
        profileImageUrl.value = authStore.user.profileImageUrl || ''
        console.log('✅ [VideoRoom] 최종 authStore.user로 복구:', participantName.value)
      } else {
        participantName.value = '익명 사용자'
        participantId.value = 'anonymous'
        console.log('⚠️ [VideoRoom] 최종 익명 사용자로 설정')
      }
    }
    
    console.log('🎯 [VideoRoom] 최종 participantName 확정:', participantName.value)
    
    await connectToRoom()
    console.log('🎬🎬 [VideoRoom] connectToRoom 완료 - onMounted 종료')
    return
  }

  // ✅ 쿼리스트링으로 방코드만 들어오면 /join API 호출 (토큰이 없는 경우에만)
  if (roomCode.value && !token.value) {
    console.log('🔗 [VideoRoom] 방코드만 있음 - /join API 호출')
    await requestJoinToken()
    return
  }

  // ✅ 필요한 정보가 부족한 경우
  error.value = '잘못된 접근입니다. 필요한 정보가 누락되었습니다.'
})

onUnmounted(() => {
  console.log('🔄 [VideoRoom] onUnmounted - 컴포넌트 정리')
  
  // ✅ 새로고침 방지 이벤트 리스너 제거
  window.removeEventListener('beforeunload', handleBeforeUnload)
  // ✅ 화면공유 감지 인터벌 정리
  stopScreenShareDetection()
  cleanupOnUnmount()
})

// ========== Room 연결 ==========
// ✅ 방 정보를 REST API로 가져오기
async function fetchRoomInfo() {
  try {
    console.log('🔗 [VideoRoom] 방 정보 가져오는 중...')
    
    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/info/${roomCode.value}`, {
      method: 'GET',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      }
    })

    if (!response.ok) {
      throw new Error('방 정보를 가져올 수 없습니다')
    }

    const roomData = await response.json()
    console.log('📋 [VideoRoom] 방 정보:', roomData)

    // 방 정보 설정
    roomId.value = roomData.id
    roomName.value = roomData.title
    maxParticipants.value = roomData.maxParticipants
    hostName.value = roomData.hostName || 'Unknown'
    
    // ✅ hostUserId 저장 (ChatPanel에서 호스트 권한 확인용)
    if (roomData.hostUserId) {
      hostUserId.value = roomData.hostUserId
      console.log('✅ [VideoRoom] hostUserId 설정:', roomData.hostUserId)
    }

  } catch (err) {
    console.error('❌ [VideoRoom] 방 정보 가져오기 실패:', err)
    error.value = '방 정보를 가져올 수 없습니다: ' + err.message
  }
}

// ✅ 방코드만 있을 때 /join API 호출하여 토큰 받기
async function requestJoinToken() {
  // ✅ 이미 토큰이 있으면 API 호출하지 않고 바로 연결
  if (token.value) {
    console.log('⚠️ [VideoRoom] 이미 토큰이 있으므로 /join API 호출하지 않고 바로 연결')
    await connectToRoom()
    return
  }

  isConnecting.value = true
  error.value = ''

  try {
    console.log('🔗 [VideoRoom] /join API 호출 중... (토큰 없음)')
    
    // 게스트 사용자 체크
    const isGuestUser = !authStore.accessToken
    
    const requestBody = {
      roomCode: roomCode.value,
      participantName: isGuestUser ? (participantName.value || '게스트') : authStore.user?.username || '사용자',
      userId: authStore.user?.id,
    }

    console.log('📤 [VideoRoom] /join 요청:', requestBody)

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/join`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      },
      body: JSON.stringify(requestBody)
    })

    if (!response.ok) {
      const errorData = await response.json()
      throw new Error(errorData.message || '방 참여에 실패했습니다')
    }

    const serverResponse = await response.json()
    console.log('🎉 [VideoRoom] /join 응답:', serverResponse)

    // 토큰과 프로필 이미지 URL 추출
    const joinToken = serverResponse.token
    const profileImageUrl = serverResponse.profileImageUrl

    // 토큰 설정
    token.value = joinToken
    
    // ✅ 프로필 이미지 URL 설정
    if (profileImageUrl) {
      profileImageUrl.value = profileImageUrl
      console.log('✅ [VideoRoom] 서버에서 받은 프로필 이미지 URL 설정:', profileImageUrl)
    } else if (authStore.user?.profileImageUrl) {
      profileImageUrl.value = authStore.user.profileImageUrl
      console.log('✅ [VideoRoom] authStore에서 프로필 이미지 URL 설정:', authStore.user.profileImageUrl)
    } else {
      profileImageUrl.value = ''
      console.log('⚠️ [VideoRoom] 프로필 이미지 URL 없음')
    }
    
    // ✅ 게스트 사용자의 경우 participantName 설정
    if (isGuestUser && !participantName.value) {
      participantName.value = '게스트'
      participantId.value = 'guest'
      console.log('✅ [VideoRoom] 게스트 사용자 기본값 설정:', participantName.value)
    }
    
    // ✅ 이제 토큰이 있으므로 바로 입장
    console.log('✅ [VideoRoom] 토큰 획득 완료 - 방 입장 시작')
    
    // LiveKit에 연결
    await connectToRoom()

  } catch (err) {
    console.error('❌ [VideoRoom] /join API 호출 실패:', err)
    error.value = '방 참여에 실패했습니다: ' + err.message
  } finally {
    isConnecting.value = false
  }
}

async function connectToRoom() {
  isConnecting.value = true
  error.value = ''

  try {
    console.log('🎬 [VideoRoom] Room 생성 중...')
    const newRoom = markRaw(new Room())
    room.value = newRoom

    console.log('🔗 [VideoRoom] 토큰으로 연결 중...')

    // ✅ 호스트 및 사용자 정보를 메타데이터에 포함
    const participantMetadata = {
      isHost: isCurrentHost.value,
      participantName: participantName.value || 'Unknown',
      participantId: participantId.value || 'anonymous',
      username: participantName.value || 'Unknown',
      profileImageUrl: profileImageUrl.value || null,
      accessToken: authStore.accessToken || null,
      isGuest: isGuest.value
    }

    console.log('✅ [VideoRoom] 연결 메타데이터:', participantMetadata)

    const metadataString = JSON.stringify(participantMetadata)

    // ✅ LiveKit 연결 옵션 확인
    const connectOptions = {
      metadata: metadataString
    }
    console.log('🔗 [VideoRoom] LiveKit 연결 옵션:', connectOptions)

    await room.value.connect(LIVEKIT_URL, token.value, connectOptions)

    // 연결 후 메타데이터 확인만 (재설정 시도하지 않음)
    setTimeout(() => {
      console.log('🔍 [VideoRoom] 연결 후 로컬 참가자 메타데이터 확인:', room.value.localParticipant.metadata)
    }, 1000)

    console.log('📹 [VideoRoom] 카메라/마이크 활성화 중...')
    await room.value.localParticipant.enableCameraAndMicrophone()

    await waitForTracksPublished(room.value)

    isConnected.value = true
    roomJoined.value = true

    console.log('🎉 [VideoRoom] 연결 성공!')

    // 📡 연결 즉시 프로필 정보 교환 시작 (재전송 로직 포함)
    initiateProfileExchange()

    setupRoom()

  } catch (err) {
    console.error('❌ [VideoRoom] 연결 실패:', err)
    error.value = '회의실 연결에 실패했습니다: ' + err.message

    // ✅ 연결 실패 시 메인으로 리다이렉트 추가
    setTimeout(() => {
      console.log('🔙 [VideoRoom] 연결 실패로 인한 메인 페이지 리다이렉트')
      try {
        router.push('/main').catch(() => {
          window.location.href = '/main'
        })
      } catch (redirectError) {
        console.error('❌ [VideoRoom] 리다이렉트 실패:', redirectError)
        window.location.replace('/main')
      }
    }, 3000) // 3초 후 리다이렉트 (사용자가 에러 메시지를 볼 시간 제공)

  } finally {
    isConnecting.value = false
  }
}


async function waitForTracksPublished(room) {
  return new Promise((resolve) => {
    const checkTracks = () => {
      const videoTracks = room.localParticipant.videoTrackPublications
      const audioTracks = room.localParticipant.audioTrackPublications

      if (videoTracks?.size > 0 && audioTracks?.size > 0) {
        console.log('✅ [VideoRoom] 모든 트랙 발행 완료')
        resolve()
        return true
      }
      return false
    }

    if (checkTracks()) return

    const onTrackPublished = () => {
      if (checkTracks()) {
        room.localParticipant.off('trackPublished', onTrackPublished)
      }
    }

    room.localParticipant.on('trackPublished', onTrackPublished)

    setTimeout(() => {
      room.localParticipant.off('trackPublished', onTrackPublished)
      resolve()
    }, 3000)
  })
}

// 📡 프로필 정보 교환 시작 (재전송 로직 포함)
async function initiateProfileExchange(attempt = 1, maxAttempts = 3) {
  const delays = [300, 800, 1500] // 각 시도별 딜레이 (점진적 증가)
  
  setTimeout(async () => {
    try {
      console.log(`📡 [VideoRoom] 프로필 정보 교환 시작 (시도 ${attempt}/${maxAttempts})`)
      
      // 1. 내 프로필 정보를 모든 참가자에게 브로드캐스트
      const myProfileBroadcast = {
        type: 'profile_update',
        participantId: participantId.value,
        participantName: participantName.value,
        profileImageUrl: profileImageUrl.value,
        username: participantName.value,
        isHost: isCurrentHost.value,
        isGuest: isGuest.value,
        timestamp: Date.now(),
        attempt: attempt
      }
      
      console.log('📡 [VideoRoom] 내 프로필 정보 브로드캐스트:', myProfileBroadcast)
      
      const encoder = new TextEncoder()
      let data = encoder.encode(JSON.stringify(myProfileBroadcast))
      await room.value.localParticipant.publishData(data, 'profile')
      
      console.log('✅ [VideoRoom] 내 프로필 정보 브로드캐스트 완료')
      
      // 2. 기존 참가자들에게 프로필 정보 요청
      if (room.value.remoteParticipants.size > 0) {
        const profileRequest = {
          type: 'profile_request',
          requesterId: participantId.value,
          requesterName: participantName.value,
          timestamp: Date.now(),
          attempt: attempt
        }
        
        console.log('📡 [VideoRoom] 기존 참가자들에게 프로필 정보 요청:', profileRequest)
        
        data = encoder.encode(JSON.stringify(profileRequest))
        await room.value.localParticipant.publishData(data, 'profile')
        
        console.log('✅ [VideoRoom] 프로필 정보 요청 완료')
      }
      
    } catch (error) {
      console.error(`❌ [VideoRoom] 프로필 정보 교환 실패 (시도 ${attempt}/${maxAttempts}):`, error)
      
      // 재전송 시도
      if (attempt < maxAttempts) {
        console.log(`🔄 [VideoRoom] ${delays[attempt]}ms 후 재시도 예정`)
        initiateProfileExchange(attempt + 1, maxAttempts)
      } else {
        console.error('❌ [VideoRoom] 모든 프로필 교환 시도 실패')
      }
    }
  }, delays[attempt - 1])
}

async function setupRoom() {
  if (!room.value) return

  console.log('🎬 [VideoRoom] Room 설정 중...')

  // ✅ 호스트 여부 확인 (이미 onMounted에서 설정됨)
  console.log(`👑 [VideoRoom] 현재 사용자 호스트 여부: ${isCurrentHost.value}`)
  
  // ✅ 만약 토큰 파싱이 실패했다면 다시 시도
  if (!isCurrentHost.value && token.value) {
    console.log('🔄 [VideoRoom] 토큰 파싱 재시도로 호스트 여부 확인')
    const hostFromToken = extractHostInfoFromToken()
    if (hostFromToken) {
      isCurrentHost.value = true
      isHost.value = true
      console.log('✅ [VideoRoom] 토큰 재파싱으로 호스트 권한 확인됨')
    }
  }

  setupLocalVideoTrack()
  setupRoomEvents()
  setupSpeakerDetection()
  setupScreenShare()
  processExistingParticipants()
  setupBeforeUnloadHandler()
  
              // 🆕 ChatPanel에서 발생한 참가자 제거 이벤트 수신 (현재 비활성화)
            // setupParticipantRemovalListener()
}

// ✅ LiveKit 토큰에서 호스트 정보 추출 (video.roomCreate 권한 확인)
function extractHostInfoFromToken() {
  try {
    // 백엔드 응답으로 받은 LiveKit 토큰 사용
    if (!token.value) {
      console.warn('⚠️ [VideoRoom] LiveKit 토큰을 찾을 수 없음')
      return false
    }
    
    // LiveKit 토큰 디코딩 (JWT 형식)
    const tokenParts = token.value.split('.')
    if (tokenParts.length !== 3) {
      console.warn('⚠️ [VideoRoom] 잘못된 JWT 토큰 형식')
      return false
    }
    
    // Base64 디코딩 전에 패딩 추가 및 URL-safe 변환
    let payload_part = tokenParts[1]
    while (payload_part.length % 4) {
      payload_part += '='
    }
    payload_part = payload_part.replace(/-/g, '+').replace(/_/g, '/')
    
    let payload
    try {
      // Base64 디코딩 후 UTF-8 디코딩
      const decodedBytes = atob(payload_part)
      const decodedText = decodeURIComponent(escape(decodedBytes))
      payload = JSON.parse(decodedText)
    } catch (unicodeError) {
      // UTF-8 디코딩 실패시 일반 atob 시도
      payload = JSON.parse(atob(payload_part))
    }
    
    console.log('🔍 [VideoRoom] 토큰 페이로드:', payload)
    console.log('🔍 [VideoRoom] 토큰 재파싱 전체 구조:', JSON.stringify(payload, null, 2))
    
    // video.roomCreate 또는 video.roomAdmin 권한 확인
    if (payload.video && (payload.video.roomCreate === true || payload.video.roomAdmin === true)) {
      console.log('✅ [VideoRoom] LiveKit 토큰에서 호스트 권한 확인됨 (roomCreate 또는 roomAdmin)')
      return true
    }
    
    console.log('ℹ️ [VideoRoom] LiveKit 토큰에서 호스트 권한 없음')
    return false
  } catch (error) {
    console.warn('⚠️ [VideoRoom] LiveKit 토큰에서 호스트 정보 추출 실패:', error)
    return false
  }
}

// ✅ 방어적 프로그래밍으로 수정된 스트림 정리 함수
async function cleanupAllStreams() {
  try {
    console.log('🧹 [VideoRoom] 로컬 참가자 스트림 정리 시작...')

    // ✅ room 객체 존재 여부 확인
    if (!room.value) {
      console.log('⚠️ [VideoRoom] Room이 undefined - 정리 스킵')
      return
    }

    // ✅ localParticipant 존재 여부 확인
    if (!room.value.localParticipant) {
      console.log('⚠️ [VideoRoom] localParticipant가 undefined - 정리 스킵')
      return
    }

    // ✅ 안전한 트랙 컬렉션 접근 (undefined 방어)
    const videoTracks = room.value.localParticipant.videoTracks || new Map()
    const audioTracks = room.value.localParticipant.audioTracks || new Map()
    const screenShareTracks = room.value.localParticipant.screenShareTracks || new Map()

    const localTracks = [
      ...Array.from(videoTracks.values()),
      ...Array.from(audioTracks.values()),
      ...Array.from(screenShareTracks.values())
    ]

    console.log(`📹 [VideoRoom] 정리할 트랙 수: ${localTracks.length}`)

    // ✅ 각 트랙 개별 안전 처리
    for (const publication of localTracks) {
      if (publication && publication.track) {
        try {
          console.log(`🔧 [VideoRoom] 트랙 정리 중: ${publication.track.sid || 'unknown'}`)

          publication.track.stop()

          // Room 연결 상태 확인 후 unpublish
          if (room.value && room.value.state === 'connected' && room.value.localParticipant) {
            await room.value.localParticipant.unpublishTrack(publication.track)
          }

          if (publication.track.mediaStreamTrack) {
            publication.track.mediaStreamTrack.stop()
          }

        } catch (trackError) {
          console.warn(`⚠️ [VideoRoom] 개별 트랙 정리 오류:`, trackError)
        }
      }
    }

    // ✅ DOM 미디어 요소 정리
    const mediaElements = document.querySelectorAll('video, audio')
    mediaElements.forEach((element) => {
      try {
        if (element.srcObject) {
          const stream = element.srcObject
          if (stream && stream.getTracks) {
            stream.getTracks().forEach(track => {
              console.log(`🔇 [VideoRoom] DOM 트랙 정지: ${track.kind}`)
              track.stop()
            })
          }
          element.srcObject = null
          element.load()
        }
      } catch (domError) {
        console.warn('⚠️ [VideoRoom] DOM 요소 정리 오류:', domError)
      }
    })

    console.log(`✅ [VideoRoom] ${mediaElements.length}개 DOM 미디어 요소 정리 완료`)

    const remoteTrackCount = remoteTracksMap.value.size
    remoteTracksMap.value.clear()
    console.log(`✅ [VideoRoom] ${remoteTrackCount}개 리모트 트랙 정리 완료`)

    console.log('✅ [VideoRoom] 스트림 정리 완료')

  } catch (error) {
    console.error('❌ [VideoRoom] 스트림 정리 중 오류:', error)
  }
}

async function handleHostDisconnectedTermination() {
  console.log('🚨 [VideoRoom] 호스트 퇴장으로 인한 전체 종료 처리...')

  if (isLeaving.value || isBeforeUnloadHandled.value) {
    console.log('⚠️ [VideoRoom] 이미 처리 중 - 스킵')
    return
  }

  try {
    isBeforeUnloadHandled.value = true
    isLeaving.value = true

    alert('회의가 종료되었습니다.')

    // ✅ 참가자 나가기 기록 추가 - 이 부분을 추가하세요!
    console.log('📤 [VideoRoom] 호스트 퇴장으로 인한 강제 종료 - /leave API 호출')
    try {
      await callLeaveRoomAPI()
      console.log('✅ [VideoRoom] /leave API 호출 완료')
    } catch (error) {
      console.warn('⚠️ [VideoRoom] /leave API 실패, beacon 방식 시도:', error)
      sendLeaveBeacon() // 실패 시 beacon으로 재시도
    }

    // 기존 정리 로직
    await cleanupAllStreams()

    if (room.value && room.value.state === 'connected') {
      try {
        await room.value.disconnect()
        console.log('✅ [VideoRoom] Room 연결 해제 완료')
      } catch (disconnectError) {
        console.warn('⚠️ [VideoRoom] Room 연결 해제 오류:', disconnectError)
      }
    }

    resetRoomState()
    window.location.href = '/main'

  } catch (error) {
    console.error('❌ [VideoRoom] 호스트 퇴장 종료 처리 오류:', error)

    // ✅ 오류 발생 시에도 /leave API는 시도 - 이 부분도 추가!
    try {
      await callLeaveRoomAPI()
      console.log('✅ [VideoRoom] 오류 발생 시 /leave API 호출 완료')
    } catch (leaveError) {
      console.warn('⚠️ [VideoRoom] 오류 발생 시 /leave API 호출 실패, beacon 시도:', leaveError)
      sendLeaveBeacon()
    }

    window.location.href = '/main'
  }
}


// 🆕 ChatPanel에서 발생한 참가자 제거 이벤트 수신
function setupParticipantRemovalListener() {
  console.log('🎧 [VideoRoom] 참가자 제거 이벤트 리스너 설정 시작')
  
  const handleParticipantRemoved = (event) => {
    const { participantIdentity, participantName, timestamp } = event.detail
    console.log('🚪 [VideoRoom] ====== ChatPanel에서 참가자 제거 이벤트 수신 ======')
    console.log('🚪 [VideoRoom] 이벤트 발생 시간:', new Date(timestamp).toISOString())
    console.log('🚪 [VideoRoom] 제거할 참가자 정보:', {
      identity: participantIdentity,
      name: participantName
    })
    
    // 🆕 참가자를 강제로 방에서 제거
    if (room.value && room.value.remoteParticipants) {
      const participant = room.value.remoteParticipants.get(participantIdentity)
      if (participant) {
        console.log('🔌 [VideoRoom] 참가자 강제 연결 해제 시도:', participantIdentity)
        
        try {
          // 참가자의 모든 트랙을 비활성화
          if (participant.audioTracks && participant.audioTracks.size > 0) {
            participant.audioTracks.forEach((track) => {
              if (track.isSubscribed) {
                track.setEnabled(false)
                console.log('🔌 [VideoRoom] 오디오 트랙 비활성화 완료:', track.sid)
              }
            })
          }
          
          if (participant.videoTracks && participant.videoTracks.size > 0) {
            participant.videoTracks.forEach((track) => {
              if (track.isSubscribed) {
                track.setEnabled(false)
                console.log('🔌 [VideoRoom] 비디오 트랙 비활성화 완료:', track.sid)
              }
            })
          }
          
          // 참가자 구독 해제
          if (participant.audioTracks && participant.audioTracks.size > 0) {
            participant.audioTracks.forEach((track) => {
              if (track.isSubscribed) {
                room.value.localParticipant.unsubscribeFromTrack(track)
                console.log('🔌 [VideoRoom] 오디오 트랙 구독 해제 완료:', track.sid)
              }
            })
          }
          
          if (participant.videoTracks && participant.videoTracks.size > 0) {
            participant.videoTracks.forEach((track) => {
              if (track.isSubscribed) {
                room.value.localParticipant.unsubscribeFromTrack(track)
                console.log('🔌 [VideoRoom] 비디오 트랙 구독 해제 완료:', track.sid)
              }
            })
          }
          
          // 참가자 강제 연결 해제
          participant.disconnect()
          console.log('✅ [VideoRoom] 참가자 강제 연결 해제 완료:', participantIdentity)
          
          // 참가자 관련 상태 정리
          activeSpeakers.value.delete(participantIdentity)
          console.log('🗑️ [VideoRoom] activeSpeakers에서 제거:', participantIdentity)
          
          // 원격 트랙 정리
          let removedTracksCount = 0
          remoteTracksMap.value.forEach((trackInfo, trackSid) => {
            if (trackInfo.participantIdentity === participantIdentity) {
              remoteTracksMap.value.delete(trackSid)
              removedTracksCount++
              console.log('🗑️ [VideoRoom] 제거된 참가자의 트랙 정리:', trackSid)
            }
          })
          console.log('🗑️ [VideoRoom] 총 제거된 트랙 수:', removedTracksCount)
          
          // 메인 비디오가 제거된 참가자였다면 로컬 카메라로 전환
          if (mainVideoParticipant.value === participantIdentity && localTrack.value) {
            mainVideoTrack.value = localTrack.value
            mainVideoParticipant.value = participantName.value
            isMainVideoLocal.value = true
            console.log('📹 [VideoRoom] 제거된 참가자의 메인 비디오를 로컬 카메라로 전환')
          }
          
          // 화면공유가 제거된 참가자였다면 정리
          if (screenShareParticipant.value === participantIdentity) {
            screenShareParticipant.value = ''
            console.log('📺 [VideoRoom] 제거된 참가자의 화면공유 정리')
          }
          
          console.log('✅ [VideoRoom] 참가자 강제 제거 완료:', participantIdentity)
          
        } catch (error) {
          console.error('❌ [VideoRoom] 참가자 강제 제거 실패:', error)
        }
      } else {
        console.log('⚠️ [VideoRoom] 제거할 참가자를 찾을 수 없음:', participantIdentity)
      }
    } else {
      console.log('⚠️ [VideoRoom] room 또는 remoteParticipants가 없음')
    }
    
    console.log('🚪 [VideoRoom] ====== ChatPanel 참가자 제거 이벤트 처리 완료 ======')
  }
  
  // 이벤트 리스너 등록
  window.addEventListener('participantRemoved', handleParticipantRemoved)
  console.log('✅ [VideoRoom] 참가자 제거 이벤트 리스너 등록 완료')
}

// ========== Room 이벤트 처리 ==========
function setupRoomEvents() {
  if (!room.value) return

  console.log('🎬 [VideoRoom] Room 이벤트 설정 중...')
  console.log('🎬 [VideoRoom] 현재 participantName:', participantName.value)

  room.value.on('participantConnected', handleParticipantConnected)
  room.value.on('participantDisconnected', handleParticipantDisconnected)
  room.value.on('trackSubscribed', handleTrackSubscribed)
  room.value.on('trackUnsubscribed', handleTrackUnsubscribed)
  room.value.on('dataReceived', handleDataChannelMessage)
  room.value.on('disconnected', handleRoomDisconnected)

  // 🆕 ParticipantRemoved 이벤트 리스너 제거 - Room 연결 해제 이벤트로 강퇴 감지
  // LiveKit의 removeParticipant API가 실제로는 이벤트를 발생시키지 않으므로
  // Room 연결 해제 이벤트를 강퇴의 주요 지표로 사용
}

function handleParticipantConnected(participant) {
  console.log('👋 [VideoRoom] 참가자 입장:', participant.identity)
  
  // 📡 새로운 참가자가 들어왔을 때, 기존 참가자들이 자신의 프로필 정보를 새 참가자에게 전송 (재전송 로직 포함)
  sendProfileToNewParticipant(participant)
}

// 📡 새 참가자에게 프로필 전송 (재전송 로직 포함)
async function sendProfileToNewParticipant(participant, attempt = 1, maxAttempts = 3) {
  const delays = [300, 600, 1000] // 각 시도별 딜레이
  
  setTimeout(async () => {
    try {
      console.log(`📡 [VideoRoom] 새 참가자에게 프로필 전송 시작 (시도 ${attempt}/${maxAttempts}):`, participant.identity)
      
      const profileBroadcast = {
        type: 'profile_update',
        participantId: participantId.value,
        participantName: participantName.value,
        profileImageUrl: profileImageUrl.value,
        username: participantName.value,
        isHost: isCurrentHost.value,
        isGuest: isGuest.value,
        timestamp: Date.now(),
        targetParticipant: participant.identity,
        attempt: attempt
      }
      
      console.log('📡 [VideoRoom] 새 참가자에게 프로필 정보 전송:', {
        newParticipant: participant.identity,
        myProfile: profileBroadcast,
        attempt: attempt
      })
      
      // LiveKit Data Channel로 전송
      const encoder = new TextEncoder()
      const data = encoder.encode(JSON.stringify(profileBroadcast))
      await room.value.localParticipant.publishData(data, 'profile')
      
      console.log('✅ [VideoRoom] 새 참가자에게 프로필 정보 전송 완료')
    } catch (error) {
      console.error(`❌ [VideoRoom] 새 참가자에게 프로필 전송 실패 (시도 ${attempt}/${maxAttempts}):`, error)
      
      // 재전송 시도
      if (attempt < maxAttempts) {
        console.log(`🔄 [VideoRoom] ${delays[attempt]}ms 후 재시도 예정`)
        sendProfileToNewParticipant(participant, attempt + 1, maxAttempts)
      } else {
        console.error('❌ [VideoRoom] 새 참가자에게 프로필 전송 모든 시도 실패')
      }
    }
  }, delays[attempt - 1])
}

async function handleParticipantDisconnected(participant) {
  console.log('👋 [VideoRoom] 참가자 퇴장:', participant.identity)
  console.log('🔍 [VideoRoom] 내가 호스트인가:', isCurrentHost.value)

  // ✅ 이미 나가기 처리 중이면 스킵
  if (isLeaving.value || isBeforeUnloadHandled.value) {
    console.log('⚠️ [VideoRoom] 이미 나가기 처리 중 - 호스트 퇴장 감지 스킵')
    return
  }

  // ✅ 퇴장한 참가자가 호스트인지 확인 (여러 방법으로 검증)
  let wasParticipantHost = false
  
  try {
    // 1. 참가자 메타데이터에서 호스트 여부 확인
    if (participant.metadata) {
      const metadata = JSON.parse(participant.metadata)
      wasParticipantHost = metadata.isHost === true
      console.log('🔍 [VideoRoom] 메타데이터 호스트 여부:', wasParticipantHost, metadata)
    }
    
    // 2. 메타데이터 확인 실패 시 호스트 이름으로 비교
    if (!wasParticipantHost && hostName.value) {
      wasParticipantHost = participant.identity === hostName.value
      console.log('🔍 [VideoRoom] 이름 비교 호스트 여부:', wasParticipantHost, `${participant.identity} === ${hostName.value}`)
    }
    
    // 3. 최종 로그
    console.log('🔍 [VideoRoom] 퇴장한 참가자의 최종 호스트 여부:', wasParticipantHost)
    
  } catch (err) {
    console.warn('참가자 호스트 확인 실패:', err)
    // 호스트 이름으로 비교 (최후 수단)
    wasParticipantHost = participant.identity === hostName.value
  }

  // ✅ 호스트가 퇴장했고, 내가 호스트가 아닌 경우에만 방 종료 처리
  if (wasParticipantHost && !isCurrentHost.value) {
    console.log('👑 [VideoRoom] 호스트 퇴장 감지 - 전체 종료 처리 시작')
    handleHostDisconnectedTermination()
  }

  // 기존 트랙 정리 로직
  participant.videoTrackPublications.forEach((publication) => {
    if (remoteTracksMap.value.has(publication.trackSid)) {
      remoteTracksMap.value.delete(publication.trackSid)
    }
  })

  if (mainVideoParticipant.value === participant.identity) {
    selectNewMainVideo()
  }

  activeSpeakers.value.delete(participant.identity)
}

function handleTrackSubscribed(track, publication, participant) {
  console.log('📹 [VideoRoom] 트랙 구독:', track.sid, 'from', participant.identity, 'source:', publication.source)
  console.log('🔍 [VideoRoom] handleTrackSubscribed - isCurrentHost 값:', isCurrentHost.value)

  if (track.kind === 'video') {
    // ✅ Pinia에서 사용자 정보 가져오기
    const profileImageUrl = authStore.user?.profileImageUrl || null
    const username = authStore.user?.username || participant.identity

    const trackData = {
      track: markRaw(track),
      publication: markRaw(publication),
      participantIdentity: participant.identity,
      profileImageUrl: profileImageUrl,
      username: username,
      isHost: isCurrentHost.value,
      isSubscribed: true,
      trackSource: publication.source  // 트랙 소스 명시적 저장
    }
    
    remoteTracksMap.value.set(track.sid, trackData)
    
    console.log('💾 [VideoRoom] Remote track stored in map:', {
      trackSid: track.sid,
      participant: participant.identity,
      source: publication.source,
      isScreenShare: publication.source === Track.Source.ScreenShare,
      storedData: {
        participantIdentity: trackData.participantIdentity,
        trackSource: trackData.trackSource
      }
    })

    console.log('👤 [VideoRoom] 참가자 정보 저장:', {
      identity: participant.identity,
      username: username,
      isHost: isCurrentHost.value,
      profileImageUrl: profileImageUrl,
      source: publication.source
    })

    // Handle screen share tracks specifically
    if (publication.source === Track.Source.ScreenShare) {
      console.log('📺 [VideoRoom] Remote screen share subscribed, setting as main video')
      console.log('📺 [VideoRoom] Previous main video:', {
        track: !!mainVideoTrack.value,
        participant: mainVideoParticipant.value,
        isLocal: isMainVideoLocal.value
      })
      
      screenShareParticipant.value = participant.identity
      screenShareTrack.value = markRaw(track)
      
      // ALWAYS set remote screen share as main video (highest priority)
      mainVideoTrack.value = markRaw(track)
      mainVideoParticipant.value = participant.identity
      isMainVideoLocal.value = false
      
      console.log('📺 [VideoRoom] ✅ 원격 화면공유가 메인 비디오로 강제 설정됨')
      console.log('📺 [VideoRoom] New main video set to remote screen share:', {
        track: !!mainVideoTrack.value,
        participant: mainVideoParticipant.value,
        isLocal: isMainVideoLocal.value,
        screenShareParticipant: screenShareParticipant.value,
        trackSid: track.sid
      })
    } else {
      // Regular camera track
      console.log('📹 [VideoRoom] Regular camera track subscribed from:', participant.identity)
      console.log('📹 [VideoRoom] Current screen share state:', {
        isScreenSharing: isScreenSharing.value,
        screenShareParticipant: screenShareParticipant.value,
        currentMainParticipant: mainVideoParticipant.value
      })
      
      // Only set as main video if no screen share is active and no main video exists
      if (!mainVideoTrack.value && !screenShareParticipant.value) {
        mainVideoTrack.value = markRaw(track)
        mainVideoParticipant.value = participant.identity
        isMainVideoLocal.value = false
        console.log('📹 [VideoRoom] Camera track set as main video (no screen share active)')
      } else {
        console.log('📹 [VideoRoom] Camera track NOT set as main (screen share active or main video exists)')
      }
    }
  }
}

function handleTrackUnsubscribed(track, publication, participant) {
  console.log('📹 [VideoRoom] 트랙 구독 해제:', track.sid, 'from', participant.identity)

  if (remoteTracksMap.value.has(track.sid)) {
    remoteTracksMap.value.delete(track.sid)
  }

  if (mainVideoTrack.value?.sid === track.sid) {
    selectNewMainVideo()
  }
}

function handleDataChannelMessage(payload, participant) {
  console.log('🔥 [VideoRoom] DataChannel 메시지 수신됨!', payload, participant)

  try {
    const message = JSON.parse(new TextDecoder().decode(payload))
    console.log('📨 [VideoRoom] 파싱된 메시지:', message)

    if (message.type === 'HOST_LEFT') {
      console.log('👑 [VideoRoom] HOST_LEFT 메시지 확인됨')

      // ✅ 참가자 메타데이터에서 호스트 검증 (API 호출 대신)
      verifyHostFromMetadata(participant, message)
    } else if (message.type === 'profile_update') {
      console.log('🖼️ [VideoRoom] 프로필 업데이트 메시지 수신:', message)
      
      // 참가자 프로필 정보 업데이트
      handleProfileUpdate(participant, message)
    } else if (message.type === 'profile_request') {
      console.log('📨 [VideoRoom] 프로필 정보 요청 수신:', message)
      
      // 프로필 정보 요청에 대한 응답
      handleProfileRequest(participant, message)
    }
  } catch (error) {
    console.error('❌ [VideoRoom] 메시지 파싱 실패:', error)
  }
}

function handleProfileUpdate(participant, message) {
  try {
    console.log('🖼️ [VideoRoom] 프로필 업데이트 처리:', {
      participantIdentity: participant.identity,
      profileData: message
    })
    
    // ChatPanel의 프로필 맵에 직접 업데이트
    const profileUpdateEvent = new CustomEvent('participant-profile-update', {
      detail: {
        participantIdentity: participant.identity,
        participantId: message.participantId,
        participantName: message.participantName,
        profileImageUrl: message.profileImageUrl,
        username: message.username,
        isHost: message.isHost,
        isGuest: message.isGuest,
        isConnected: true
      }
    })
    
    console.log('📡 [VideoRoom] 프로필 업데이트 이벤트 발생:', profileUpdateEvent.detail)
    window.dispatchEvent(profileUpdateEvent)
    
  } catch (error) {
    console.error('❌ [VideoRoom] 프로필 업데이트 처리 실패:', error)
  }
}

async function handleProfileRequest(participant, message) {
  try {
    console.log('📨 [VideoRoom] 프로필 요청 처리:', {
      requester: participant.identity,
      requestData: message
    })
    
    // 내 프로필 정보를 요청자에게 전송
    const myProfileResponse = {
      type: 'profile_update',
      participantId: participantId.value,
      participantName: participantName.value,
      profileImageUrl: profileImageUrl.value,
      username: participantName.value,
      isHost: isCurrentHost.value,
      isGuest: isGuest.value,
      timestamp: Date.now(),
      inResponseTo: message.requesterId
    }
    
    console.log('📤 [VideoRoom] 프로필 요청에 대한 응답:', {
      to: participant.identity,
      myProfile: myProfileResponse
    })
    
    const encoder = new TextEncoder()
    const data = encoder.encode(JSON.stringify(myProfileResponse))
    await room.value.localParticipant.publishData(data, 'profile')
    
    console.log('✅ [VideoRoom] 프로필 요청 응답 완료')
    
  } catch (error) {
    console.error('❌ [VideoRoom] 프로필 요청 처리 실패:', error)
  }
}

function verifyHostFromMetadata(participant, message) {
  try {
    console.log('🔍 [VideoRoom] verifyHostFromMetadata - isCurrentHost 값:', isCurrentHost.value)
    // ✅ 이미 추출된 isCurrentHost 값 사용 (LiveKit 토큰의 roomCreate 권한 기반)
    if (!isCurrentHost.value) {  // 내가 호스트가 아닌 경우에만 처리
      console.log('✅ [VideoRoom] 호스트 메시지 수신 - 회의 종료 처리')
      alert('회의가 종료되었습니다.')
      handleAutoLeave()
    }
  } catch (error) {
    console.error('❌ [VideoRoom] 호스트 검증 실패:', error)
  }
}

async function handleAutoLeave() {
  console.log('🔄 [VideoRoom] handleAutoLeave 시작, isLeaving:', isLeaving.value)
  
  // ✅ beforeunload 핸들러 비활성화 (회의 종료 시에는 확인 메시지 표시 안함)
  isBeforeUnloadHandled.value = true
  
  // ✅ isLeaving이 true여도 정리 작업은 진행 (중복 방지는 다른 방식으로)
  if (!isLeaving.value) {
    isLeaving.value = true
  }

  try {
    console.log('📤 [VideoRoom] /leave API 호출 시작')
    await callLeaveRoomAPI()
    console.log('✅ [VideoRoom] /leave API 호출 완료')
    
    console.log('🧹 [VideoRoom] 스트림 정리 시작')
    await cleanupAllStreams()
    console.log('✅ [VideoRoom] 스트림 정리 완료')

    if (room.value) {
      console.log('🔌 [VideoRoom] Room 연결 해제 시작')
      await room.value.disconnect()
      console.log('✅ [VideoRoom] Room 연결 해제 완료')
    }
  } catch (error) {
    console.error('❌ [VideoRoom] 나가기 처리 오류:', error)
  }

  console.log('🏠 [VideoRoom] 메인 페이지로 리다이렉트')
  window.location.href = '/main'
}

async function handleRoomDisconnected(reason) {
  console.log('🚪 [VideoRoom] Room 연결 해제:', reason)

  if (isLeaving.value || isBeforeUnloadHandled.value) {
    console.log('🚪 [VideoRoom] 이미 나가는 중이거나 beforeunload 처리됨 - 연결 해제 처리 스킵')
    return
  }

  const isKickedOut = reason === 'kicked' || reason === 'removed' || reason === 'server_restart'
  const isNormalDisconnect = reason === 'client_initiated' || reason === 'network_error' || reason === 'unknown'

  if (isKickedOut) {
    console.log('🚫 [VideoRoom] 강퇴 감지 - 강퇴 상태 설정')

    // ✅ 강퇴된 경우에도 나가기 기록 - 이 부분을 추가하세요!
    try {
      await callLeaveRoomAPI()
      console.log('✅ [VideoRoom] 강퇴 시 /leave API 호출 완료')
    } catch (error) {
      console.warn('⚠️ [VideoRoom] 강퇴 시 /leave API 실패, beacon 시도:', error)
      sendLeaveBeacon()
    }

    isKicked.value = true
    kickMessage.value = '방에서 강퇴되었습니다.'
    error.value = '방에서 강퇴되었습니다.'
    isConnected.value = false
    roomJoined.value = false

    await nextTick()

    setTimeout(() => {
      window.location.href = '/main'
    }, 2000)

  } else if (isNormalDisconnect) {
    console.log('👋 [VideoRoom] 일반 퇴장 또는 네트워크 오류 감지')

    // ✅ 일반 퇴장 시에도 나가기 기록 - 이 부분을 추가하세요!
    try {
      await callLeaveRoomAPI()
      console.log('✅ [VideoRoom] 일반 퇴장 시 /leave API 호출 완료')
    } catch (error) {
      console.warn('⚠️ [VideoRoom] 일반 퇴장 시 /leave API 실패, beacon 시도:', error)
      sendLeaveBeacon()
    }

    isKicked.value = false

    if (reason === 'client_initiated') {
      error.value = '방을 나갔습니다.'
    } else if (reason === 'network_error') {
      error.value = '네트워크 오류로 연결이 끊어졌습니다.'
    } else {
      error.value = '방과의 연결이 끊어졌습니다.'
    }

    isConnected.value = false
    roomJoined.value = false

    setTimeout(() => {
      window.location.href = '/main'
    }, 2000)

  } else {
    console.log('🔍 [VideoRoom] 기타 연결 해제 이유:', reason)

    // ✅ 기타 경우에도 /leave API 호출 - 이 부분을 추가하세요!
    try {
      await callLeaveRoomAPI()
    } catch (error) {
      sendLeaveBeacon()
    }

    isKicked.value = false
    error.value = '방과의 연결이 끊어졌습니다.'
    isConnected.value = false
    roomJoined.value = false

    setTimeout(() => {
      window.location.href = '/main'
    }, 2000)
  }

  // 기존 트랙 정리 로직은 그대로 유지...
}


// ========== ✅ 창 닫기/뒤로가기 감지 (호스트 방 삭제 포함) ==========
function setupBeforeUnloadHandler() {
  // beforeunload는 이미 onMounted에서 등록했으므로 추가 이벤트만 등록
  window.addEventListener('popstate', handlePopState)
  window.addEventListener('pagehide', handlePageHide)

  // ✅ 초기 로딩 완료 표시 (beforeunload 활성화)
  isInitialLoading.value = false
  console.log('✅ [VideoRoom] beforeunload 핸들러 활성화 (초기 로딩 완료)')
}



function handlePopState(event) {
  console.log('🚪 [VideoRoom] popstate 감지 (뒤로가기)')
  console.log('🔍 [VideoRoom] 강퇴 상태:', isKicked.value)

  if (isBeforeUnloadHandled.value || isLeaving.value) {
    return
  }

  // 🆕 강퇴된 경우 나가기 처리 스킵하고 즉시 메인으로 리다이렉트
  if (isKicked.value) {
    console.log('🚫 [VideoRoom] 강퇴된 참가자 - 뒤로가기 처리 스킵하고 즉시 메인으로 리다이렉트')
    window.location.href = '/main'
    return
  }

  isBeforeUnloadHandled.value = true
  event.preventDefault()
  performSyncLeave()

  setTimeout(() => {
    window.location.href = '/main'
  }, 500)
}

function handlePageHide(event) {
  console.log('🚪 [VideoRoom] pagehide 감지')
  console.log('🔍 [VideoRoom] 강퇴 상태:', isKicked.value)

  if (isBeforeUnloadHandled.value || isLeaving.value) {
    return
  }

  // 🆕 강퇴된 경우 나가기 처리 스킵하고 즉시 메인으로 리다이렉트
  if (isKicked.value) {
    console.log('🚫 [VideoRoom] 강퇴된 참가자 - pagehide 처리 스킵하고 즉시 메인으로 리다이렉트')
    window.location.href = '/main'
    return
  }

  isBeforeUnloadHandled.value = true
  performSyncLeave()
}

// ✅ 동기식 나가기 처리 (호스트면 방 삭제 포함)
function performSyncLeave() {
  console.log('⚡ [VideoRoom] 동기식 나가기 처리')
  console.log('🔍 [VideoRoom] 호스트 여부:', isCurrentHost.value)
  console.log('🔍 [VideoRoom] performSyncLeave - isCurrentHost 값:', isCurrentHost.value)
  console.log('🔍 [VideoRoom] 강퇴 상태:', isKicked.value)

  // 🆕 강퇴된 경우 나가기 처리 스킵하고 즉시 메인으로 리다이렉트
  if (isKicked.value) {
    console.log('🚫 [VideoRoom] 강퇴된 참가자 - 나가기 처리 스킵하고 즉시 메인으로 리다이렉트')
    window.location.href = '/main'
    return
  }

  try {
    // ✅ 호스트면 방 삭제 + 호스트 메시지 전송
    if (isCurrentHost.value) {
      console.log('👑 [VideoRoom] 호스트 동기식 나가기 - 방 삭제 처리')
      sendHostLeftMessageSync()
      
      // 인증된 호스트만 방 삭제 요청
      if (authStore.accessToken) {
        sendDeleteRoomBeacon()
      } else {
        console.log('⚠️ [VideoRoom] 게스트 호스트 - 동기식 DELETE 요청 안함')
        sendLeaveBeacon()
      }
    } else {
      console.log('👤 [VideoRoom] 일반 참가자 동기식 나가기')
      sendLeaveBeacon()
    }

    cleanupLocalStreamsSync()

    if (room.value && room.value.state === 'connected') {
      room.value.disconnect()
      room.value = null
    }
  } catch (error) {
    console.error('❌ [VideoRoom] 동기식 나가기 오류:', error)
  }
}

// ✅ 호스트 메시지 동기식 전송 (DataChannel)
function sendHostLeftMessageSync() {
  try {
    if (room.value && room.value.localParticipant) {
      const message = {
        type: 'HOST_LEFT',
        timestamp: Date.now(),
        hostIdentity: room.value.localParticipant.identity
      }

      const encoder = new TextEncoder()
      const data = encoder.encode(JSON.stringify(message))

      room.value.localParticipant.publishData(data, { reliable: true })
      console.log('📤 [VideoRoom] 호스트 메시지 동기식 전송 완료')
    }
  } catch (error) {
    console.error('❌ [VideoRoom] 호스트 메시지 동기식 전송 실패:', error)
  }
}

// ✅ 호스트 방 삭제 beacon 전송 (백엔드 API 사용)
function sendDeleteRoomBeacon() {
  try {
    if (!authStore.accessToken) {
      console.warn('⚠️ [VideoRoom] 호스트 방 삭제 - 토큰 없음')
      // 게스트 호스트인 경우에도 방 삭제 시도
      sendLeaveBeacon()
      return
    }

    console.log('📤 [VideoRoom] 호스트 방 삭제 요청 시작')
    console.log('📤 [VideoRoom] DELETE URL:', `${APPLICATION_SERVER_URL}api/rooms/room/${roomCode.value}`)

    // ✅ keepalive fetch로 DELETE 요청 (동기식 처리)
    fetch(`${APPLICATION_SERVER_URL}api/rooms/room/${roomCode.value}`, {
      method: 'DELETE',
      headers: {
        'Authorization': `Bearer ${authStore.accessToken}`,
        'Content-Type': 'application/json',
        'Accept': 'application/json'
      },
      keepalive: true
    }).then(response => {
      console.log('📤 [VideoRoom] 방 삭제 응답 상태:', response.status)
      console.log('📤 [VideoRoom] 방 삭제 응답 헤더:', response.headers)
      if (response.ok) {
        console.log('✅ [VideoRoom] 방 삭제 완료')
        return response.text().then(text => console.log('성공 응답:', text))
      } else {
        console.warn('⚠️ [VideoRoom] 방 삭제 실패:', response.status, response.statusText)
        return response.text().then(text => console.warn('실패 응답 내용:', text))
      }
    }).catch(error => {
      console.warn('⚠️ [VideoRoom] 방 삭제 요청 실패:', error)
    })

    // ✅ 추가로 /leave 요청도 보내기
    sendLeaveBeacon()

  } catch (error) {
    console.error('❌ [VideoRoom] 방 삭제 beacon 오류:', error)
    // 오류 발생 시에도 /leave 요청은 보내기
    sendLeaveBeacon()
  }
}

function sendLeaveBeacon() {
  try {
    const participantNameForAPI = isGuest.value ?
        participantName.value :
        (authStore.user?.id ? authStore.user.id.toString() : participantName.value)

    const requestBody = {
      roomCode: roomCode.value,
      participantName: participantNameForAPI,
      userId: authStore.user?.id
    }

    console.log('📤 [VideoRoom] /leave 요청 데이터:', requestBody)

    // ✅ sendBeacon 대신 fetch 사용 (헤더 설정 가능)
    const headers = { 'Content-Type': 'application/json' }
    if (!isGuest.value && authStore.accessToken) {
      headers.Authorization = `Bearer ${authStore.accessToken}`
    }

    console.log('📤 [VideoRoom] /leave 요청 헤더:', headers)

    fetch(`${APPLICATION_SERVER_URL}api/rooms/leave`, {
      method: 'POST',
      headers: headers,
      body: JSON.stringify(requestBody),
      keepalive: true
    }).then(response => {
      console.log('📤 [VideoRoom] /leave 응답 상태:', response.status)
      if (response.ok) {
        console.log('✅ [VideoRoom] /leave 요청 완료')
      } else {
        console.warn('⚠️ [VideoRoom] /leave 요청 실패:', response.status)
      }
    }).catch(error => {
      console.warn('⚠️ [VideoRoom] /leave 요청 실패:', error)
    })

  } catch (error) {
    console.error('❌ [VideoRoom] sendBeacon 오류:', error)
  }
}

// ✅ 동기식 스트림 정리 (방어적 프로그래밍 적용)
function cleanupLocalStreamsSync() {
  try {
    console.log('⚡ [VideoRoom] 동기식 스트림 정리 시작...')

    // ✅ 안전한 접근
    if (!room.value || !room.value.localParticipant) {
      console.log('⚠️ [VideoRoom] Room 또는 localParticipant 없음 - 동기식 정리 스킵')
      return
    }

    // ✅ 트랙 컬렉션 안전한 접근
    const videoTracks = room.value.localParticipant.videoTracks || new Map()
    const audioTracks = room.value.localParticipant.audioTracks || new Map()
    const screenShareTracks = room.value.localParticipant.screenShareTracks || new Map()

    const allTracks = [
      ...Array.from(videoTracks.values()),
      ...Array.from(audioTracks.values()),
      ...Array.from(screenShareTracks.values())
    ]

    for (const publication of allTracks) {
      if (publication && publication.track) {
        try {
          publication.track.stop()
          if (publication.track.mediaStreamTrack) {
            publication.track.mediaStreamTrack.stop()
          }
        } catch (trackError) {
          console.warn('⚠️ [VideoRoom] 동기식 트랙 정리 오류:', trackError)
        }
      }
    }

    // DOM 정리
    const mediaElements = document.querySelectorAll('video, audio')
    mediaElements.forEach(element => {
      try {
        if (element.srcObject) {
          const stream = element.srcObject
          if (stream && stream.getTracks) {
            stream.getTracks().forEach(track => track.stop())
          }
          element.srcObject = null
          element.load()
        }
      } catch (domError) {
        console.warn('⚠️ [VideoRoom] DOM 동기식 정리 오류:', domError)
      }
    })

    console.log('⚡ [VideoRoom] 동기식 스트림 정리 완료')
  } catch (error) {
    console.error('❌ [VideoRoom] 동기식 스트림 정리 오류:', error)
  }
}

function cleanupOnUnmount() {
  window.removeEventListener('beforeunload', handleBeforeUnload)
  window.removeEventListener('popstate', handlePopState)
  window.removeEventListener('pagehide', handlePageHide)

  if (!isBeforeUnloadHandled.value && !isLeaving.value) {
    performSyncLeave()
  }
}

// ========== 기본 Room 기능들 ==========
function setupLocalVideoTrack() {
  const videoPublications = room.value.localParticipant.videoTrackPublications

  if (videoPublications && videoPublications.size > 0) {
    const localVideoPublication = videoPublications.values().next().value

    if (localVideoPublication && localVideoPublication.videoTrack) {
      localTrack.value = markRaw(localVideoPublication.videoTrack)
      mainVideoTrack.value = markRaw(localVideoPublication.videoTrack)
      mainVideoParticipant.value = participantName.value
      isMainVideoLocal.value = true

      console.log('✅ [VideoRoom] 로컬 비디오 트랙 설정 완료')
    }
  }
}

function selectNewMainVideo() {
  if (remoteTracksMap.value.size > 0) {
    const firstRemoteTrack = remoteTracksMap.value.values().next().value
    mainVideoTrack.value = firstRemoteTrack.track
    mainVideoParticipant.value = firstRemoteTrack.participantIdentity
    isMainVideoLocal.value = false
  } else if (localTrack.value) {
    mainVideoTrack.value = localTrack.value
    mainVideoParticipant.value = participantName.value
    isMainVideoLocal.value = true
  } else {
    mainVideoTrack.value = null
    mainVideoParticipant.value = ''
    isMainVideoLocal.value = false
  }
}

function processExistingParticipants() {
  console.log('🔍 [VideoRoom] processExistingParticipants - isCurrentHost 값:', isCurrentHost.value)
  
  room.value.remoteParticipants.forEach((participant) => {
    participant.videoTrackPublications.forEach((publication) => {
      if (publication.isSubscribed && publication.videoTrack) {
        const track = publication.videoTrack

        // ✅ Pinia에서 사용자 정보 가져오기
        const profileImageUrl = authStore.user?.profileImageUrl || null
        const username = authStore.user?.username || participant.identity

        remoteTracksMap.value.set(track.sid, {
          track: markRaw(track),
          publication: markRaw(publication),
          participantIdentity: participant.identity,
          profileImageUrl: profileImageUrl,
          username: username,
          isHost: isCurrentHost.value,
          isSubscribed: true,
          trackSource: publication.source  // 트랙 소스 명시적 저장
        })

        // Handle screen share tracks specifically
        if (publication.source === Track.Source.ScreenShare) {
          console.log('📺 [VideoRoom] Existing screen share found:', participant.identity)
          screenShareParticipant.value = participant.identity
          screenShareTrack.value = markRaw(track)
          
          // Set existing screen share as main video
          mainVideoTrack.value = markRaw(track)
          mainVideoParticipant.value = participant.identity
          isMainVideoLocal.value = false
          console.log('📺 [VideoRoom] Existing screen share set as main video')
        } else {
          // Regular camera track
          console.log('📹 [VideoRoom] Existing camera track found for:', participant.identity)
          if (!mainVideoTrack.value && !screenShareParticipant.value) {
            mainVideoTrack.value = markRaw(track)
            mainVideoParticipant.value = participant.identity
            isMainVideoLocal.value = false
            console.log('📹 [VideoRoom] Existing camera track set as main video')
          } else {
            console.log('📹 [VideoRoom] Existing camera track NOT set as main (screen share active or main video exists)')
          }
        }
      }
    })
  })
}

function setupSpeakerDetection() {
  if (!room.value?.localParticipant) return

  room.value.localParticipant.on(ParticipantEvent.IsSpeakingChanged, (isSpeaking) => {
    if (isSpeaking) {
      activeSpeakers.value.add(participantName.value)
    } else {
      activeSpeakers.value.delete(participantName.value)
    }
  })

  room.value.remoteParticipants.forEach((participant) => {
    participant.on(ParticipantEvent.IsSpeakingChanged, (isSpeaking) => {
      if (isSpeaking) {
        activeSpeakers.value.add(participant.identity)
      } else {
        activeSpeakers.value.delete(participant.identity)
      }
    })
  })

  room.value.on(RoomEvent.ParticipantConnected, (participant) => {
    participant.on(ParticipantEvent.IsSpeakingChanged, (isSpeaking) => {
      if (isSpeaking) {
        activeSpeakers.value.add(participant.identity)
      } else {
        activeSpeakers.value.delete(participant.identity)
      }
    })
  })
}

function setupScreenShare() {
  if (!room.value) return

  room.value.on(RoomEvent.TrackPublished, async (publication, participant) => {
    console.log('📡 [VideoRoom] TrackPublished event:', publication.source, 'from:', participant.identity)
    if (publication.source === Track.Source.ScreenShare) {
      console.log('📺 [VideoRoom] Screen share published:', participant.identity)
      screenShareParticipant.value = participant.identity
      
      if (participant.identity === participantName.value) {
        // Local screen share
        console.log('📺 [VideoRoom] TrackPublished 이벤트에서 로컬 화면공유 처리')
        
        // 이미 직접 설정된 경우 중복 방지
        if (isScreenSharing.value && screenShareTrack.value) {
          console.log('📺 [VideoRoom] 이미 화면공유가 설정되어 있음, 중복 처리 방지')
          return
        }
        
        isScreenSharing.value = true
        console.log('📺 [VideoRoom] TrackPublished에서 isScreenSharing set to:', isScreenSharing.value)
        
        // Set screen share track directly from publication
        if (publication.videoTrack) {
          console.log('📺 [VideoRoom] Setting screen share track from publication.videoTrack')
          console.log('📺 [VideoRoom] Publication details:', {
            trackSid: publication.trackSid,
            source: publication.source,
            track: !!publication.videoTrack,
            trackKind: publication.videoTrack.kind
          })
          
        screenShareTrack.value = markRaw(publication.videoTrack)
          console.log('📺 [VideoRoom] Local screen share track set directly:', screenShareTrack.value)
          
          // Set screen share as main video
          mainVideoTrack.value = markRaw(publication.videoTrack)
          mainVideoParticipant.value = participant.identity
          isMainVideoLocal.value = true
          console.log('📺 [VideoRoom] Local screen share set as main video')
          console.log('📺 [VideoRoom] Current state:', {
            isScreenSharing: isScreenSharing.value,
            screenShareTrack: !!screenShareTrack.value,
            mainVideoTrack: !!mainVideoTrack.value,
            mainVideoParticipant: mainVideoParticipant.value,
            isMainVideoLocal: isMainVideoLocal.value
          })
        } else {
          console.warn('⚠️ [VideoRoom] No videoTrack in publication:', publication)
        }
      } else {
        // Remote screen share - set as main video when subscribed
        console.log('📺 [VideoRoom] Remote screen share detected, will set as main when subscribed')
      }
    }
  })

  room.value.on(RoomEvent.TrackUnpublished, (publication, participant) => {
    if (publication.source === Track.Source.ScreenShare) {
      console.log('📺 [VideoRoom] Screen share unpublished:', participant.identity)
      
      if (participant.identity === participantName.value) {
        isScreenSharing.value = false
        console.log('📺 [VideoRoom] isScreenSharing set to false (TrackUnpublished):', isScreenSharing.value)
        screenShareTrack.value = null
        
        // Revert to local camera as main video
        if (localTrack.value) {
          mainVideoTrack.value = localTrack.value
          mainVideoParticipant.value = participantName.value
          isMainVideoLocal.value = true
          console.log('📺 [VideoRoom] Reverted to local camera as main video')
        }
      }
      
      if (screenShareParticipant.value === participant.identity) {
        screenShareParticipant.value = ''
        
        // If the screen share that just ended was the main video, switch to local camera
        if (mainVideoParticipant.value === participant.identity && localTrack.value) {
          mainVideoTrack.value = localTrack.value
          mainVideoParticipant.value = participantName.value
          isMainVideoLocal.value = true
          console.log('📺 [VideoRoom] Switched main video from remote screen share to local camera')
        }
      }
    }
  })
}

// ========== UI 핸들러들 ==========
async function handleToggleScreenShare() {
  try {
    if (isScreenSharing.value) {
      console.log('📺 [VideoRoom] 화면 공유 중지 시작')
      // ✅ 화면공유 감지 중지
      stopScreenShareDetection()
      // 1. LiveKit 화면공유 중지
      await room.value.localParticipant.setScreenShareEnabled(false)
      
      // 2. 상태 초기화
      isScreenSharing.value = false
      console.log('📺 [VideoRoom] isScreenSharing set to:', isScreenSharing.value)
      
      // 3. 기존 화면공유 트랙 정리
      if (screenShareTrack.value) {
        console.log('📺 [VideoRoom] 화면공유 트랙 정리:', screenShareTrack.value.sid)
        screenShareTrack.value = null
      }
      screenShareParticipant.value = ''
      
      // 4. 로컬 카메라로 메인 비디오 복원
      if (localTrack.value) {
        mainVideoTrack.value = markRaw(localTrack.value)
        mainVideoParticipant.value = participantName.value
        isMainVideoLocal.value = true
        console.log('📺 [VideoRoom] 메인 비디오를 로컬 카메라로 복원:', localTrack.value.sid)
      }
      
      console.log('✅ [VideoRoom] 화면 공유 중지 완료')
    } else {
      console.log('📺 [VideoRoom] 화면 공유 시작')
      // ✅ 이미 다른 사람이 화면공유 중이면 차단 (한명만 가능)
      if (screenShareParticipant.value && screenShareParticipant.value !== participantName.value) {
        console.log('❌ [VideoRoom] Another participant is already sharing screen:', screenShareParticipant.value)
        alert('다른 참가자가 이미 화면을 공유 중입니다. 한 번에 한 사람만 화면공유할 수 있습니다.');
        return;
      }
      const publication = await room.value.localParticipant.setScreenShareEnabled(true)
      console.log('📺 [VideoRoom] 화면 공유 트랙 발행 완료:', publication)
      
      // TrackPublished 이벤트를 기다리거나 직접 처리
      if (publication && publication.track) {
        console.log('📺 [VideoRoom] Publication 상세 확인:', {
          source: publication.source,
          trackKind: publication.track.kind,
          trackSid: publication.trackSid,
          hasTrack: !!publication.track
        })
        
        // 반드시 화면공유 소스인지 확인
        if (publication.source === Track.Source.ScreenShare) {
          console.log('📺 [VideoRoom] ✅ 확인된 화면공유 트랙으로 설정')
          
          // 실제 미디어 스트림 정보 확인
          if (publication.track && publication.track.mediaStreamTrack) {
            const mediaTrack = publication.track.mediaStreamTrack
            console.log('📺 [VideoRoom] 미디어 스트림 정보:', {
              kind: mediaTrack.kind,
              label: mediaTrack.label,
              enabled: mediaTrack.enabled,
              muted: mediaTrack.muted,
              readyState: mediaTrack.readyState
            })
          }
          
          isScreenSharing.value = true
          screenShareParticipant.value = participantName.value
          screenShareTrack.value = markRaw(publication.track)
          mainVideoTrack.value = markRaw(publication.track)
          mainVideoParticipant.value = participantName.value
          isMainVideoLocal.value = true
          console.log('📺 [VideoRoom] 로컬 화면공유가 메인 비디오로 설정됨')
          // ✅ 화면공유 감지 시작 (로컬 화면공유 시작 시에만)
          startScreenShareDetection()
        } else {
          console.warn('⚠️ [VideoRoom] Publication이 화면공유가 아닙니다:', publication.source)
          console.log('📺 [VideoRoom] 사용 가능한 Track.Source 값들:', Object.values(Track.Source))
          console.log('📺 [VideoRoom] TrackPublished 이벤트를 기다립니다...')
        }
      } else {
        console.log('📺 [VideoRoom] Publication이 없습니다. TrackPublished 이벤트를 기다립니다...')
      }
    }
  } catch (error) {
    console.error('❌ [VideoRoom] 화면 공유 실패:', error)
    alert('화면 공유가 취소되었습니다')
  }
}

function handleToggleChat() {
  isChatOpen.value = !isChatOpen.value
}

function handleUpdateMainVideo(track, participant, isLocal, positionInfo) {
  console.log('🖱️ [VideoRoom] Manual main video update:', {
    newTrack: track?.sid,
    newParticipant: participant,
    isLocal,
    currentMain: mainVideoTrack.value?.sid,
    isScreenSharing: isScreenSharing.value,
    position: positionInfo
  });
  
  // 수동 변경 허용 (화면공유 중에도)
  if (track && participant) {
    // 현재 메인 비디오 정보 저장
    const currentMainTrack = mainVideoTrack.value
    const currentMainParticipant = mainVideoParticipant.value
    const currentMainIsLocal = isMainVideoLocal.value
    
    // 새로운 메인 비디오 설정
    mainVideoTrack.value = markRaw(track)
    mainVideoParticipant.value = participant
    isMainVideoLocal.value = isLocal
    
    console.log('✅ [VideoRoom] Main video manually changed to:', participant)
    // 위치 정보는 로깅만 하고 오버라이드 적용하지 않음
    if (positionInfo) {
      console.log('🔄 [VideoRoom] Video swap completed:', {
        newMain: { participant, trackSid: track.sid },
        oldMain: { participant: currentMainParticipant, trackSid: currentMainTrack.sid },
        position: positionInfo
      })
    }
  } else {
    console.log('⚠️ [VideoRoom] Invalid track or participant for main video change')
  }
}

function handleLayoutChanged(newLayout) {
  layoutMode.value = newLayout
}

function goBack() {
  console.log('🔙 [VideoRoom] 메인으로 이동 시도...')

  // ✅ beforeunload 핸들러 비활성화 (확인 메시지 방지)
  isBeforeUnloadHandled.value = true

  try {
    // 1. 먼저 Vue Router로 시도
    router.push('/main').catch(error => {
      console.warn('⚠️ [VideoRoom] Vue Router 이동 실패, location.href 사용:', error)
      // 2. Router 실패 시 직접 이동
      window.location.href = '/main'
    })
  } catch (error) {
    console.error('❌ [VideoRoom] 메인 이동 실패:', error)
    // 3. 모든 방법 실패 시 강제 새로고침
    window.location.replace('/main')
  }
}


async function retryConnection() {
  console.log('🔄 [VideoRoom] 연결 재시도...')

  // 에러 상태 초기화
  error.value = ''
  isConnected.value = false
  roomJoined.value = false

  try {
    await connectToRoom()
  } catch (retryError) {
    console.error('❌ [VideoRoom] 재시도 실패:', retryError)

    // ✅ 재시도도 실패하면 메인으로 이동
    setTimeout(() => {
      console.log('🔙 [VideoRoom] 재시도 실패로 인한 메인 페이지 리다이렉트')
      goBack()
    }, 2000)
  }
}


// ========== ✅ REST API 호출 (백엔드 API에 맞춤) ==========
async function callLeaveRoomAPI() {
  try {
    console.log('📝 [VideoRoom] 참가자 나가기 기록 중...')

    const headers = {
      'Content-Type': 'application/json'
    }

    if (!isGuest.value && authStore.accessToken) {
      headers.Authorization = `Bearer ${authStore.accessToken}`
    }

    const participantNameForAPI = isGuest.value ?
        participantName.value :
        (authStore.user?.id ? authStore.user.id.toString() : participantName.value)

    const requestBody = {
      roomCode: roomCode.value,
      participantName: participantNameForAPI,
      userId: authStore.user?.id,
    }

    console.log('📤 [VideoRoom] 나가기 API 호출:', requestBody)

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/leave`, {
      method: 'POST',
      headers: headers,
      body: JSON.stringify(requestBody)
    })

    if (response.ok) {
      const result = await response.json()
      console.log('✅ [VideoRoom] 나가기 기록 완료:', result)
    } else {
      console.warn('⚠️ [VideoRoom] 나가기 기록 실패:', response.status)
    }
  } catch (error) {
    console.warn('⚠️ [VideoRoom] 나가기 기록 오류:', error)
  }
}

async function callDeleteRoomAPI() {
  try {
    console.log('🗑️ [VideoRoom] 룸 삭제 API 호출 중...')
    console.log('🗑️ [VideoRoom] DELETE URL:', `${APPLICATION_SERVER_URL}api/rooms/room/${roomCode.value}`)
    console.log('🗑️ [VideoRoom] 토큰 존재:', !!authStore.accessToken)

    const headers = {
      'Content-Type': 'application/json',
      'Accept': 'application/json'
    }

    if (!isGuest.value && authStore.accessToken) {
      headers.Authorization = `Bearer ${authStore.accessToken}`
    }

    // ✅ 타임아웃 설정 (10초)
    const controller = new AbortController()
    const timeoutId = setTimeout(() => controller.abort(), 10000)

    const response = await fetch(`${APPLICATION_SERVER_URL}api/rooms/room/${roomCode.value}`, {
      method: 'DELETE',
      headers: headers,
      signal: controller.signal
    })

    clearTimeout(timeoutId)

    if (response.ok) {
      const result = typeof response.text === 'function' ? await response.text() : '룸 삭제 완료'
      console.log('✅ [VideoRoom] 룸 삭제 완료:', result)
      return true
    } else {
      console.error('❌ [VideoRoom] 룸 삭제 실패:', response.status)
      return false
    }
  } catch (error) {
    if (error.name === 'AbortError') {
      console.warn('⚠️ [VideoRoom] 룸 삭제 API 타임아웃 (10초)')
    } else {
      console.error('❌ [VideoRoom] 룸 삭제 API 호출 실패:', error)
    }
    return false
  }
}

async function cleanupLocalStreams() {
  console.log('🧹 [VideoRoom] 로컬 스트림 정리 시작...')

  if (room.value && room.value.localParticipant) {
    try {
      const allTracks = [
        ...Array.from(room.value.localParticipant.videoTracks.values()),
        ...Array.from(room.value.localParticipant.audioTracks.values()),
        ...Array.from(room.value.localParticipant.screenShareTracks || [])
      ]

      for (const publication of allTracks) {
        if (publication.track) {
          try {
            publication.track.stop()

            if (room.value.state === 'connected') {
              await room.value.localParticipant.unpublishTrack(publication.track)
            }

            if (publication.track.mediaStreamTrack) {
              publication.track.mediaStreamTrack.stop()
            }

          } catch (trackError) {
            console.warn(`⚠️ [VideoRoom] 트랙 정리 오류:`, trackError)
          }
        }
      }

      const mediaElements = document.querySelectorAll('video, audio')
      mediaElements.forEach(element => {
        if (element.srcObject) {
          const stream = element.srcObject
          if (stream && stream.getTracks) {
            stream.getTracks().forEach(track => track.stop())
          }
          element.srcObject = null
        }
      })

      console.log('✅ [VideoRoom] 로컬 미디어 트랙 정리 완료')

    } catch (error) {
      console.error('❌ [VideoRoom] 스트림 정리 오류:', error)
    }
  }
}

function resetRoomState() {
  console.log('🔄 [VideoRoom] Room 상태 초기화...')

  isConnected.value = false
  isConnecting.value = false
  roomJoined.value = false

  localTrack.value = null
  mainVideoTrack.value = null
  mainVideoParticipant.value = ''
  isMainVideoLocal.value = false

  screenShareTrack.value = null
  screenShareParticipant.value = ''
  isScreenSharing.value = false

  activeSpeakers.value.clear()
  isChatOpen.value = false

  console.log('✅ [VideoRoom] Room 상태 초기화 완료')
}

// ✅ 정상 나가기 (ControlPanel에서 호출)
async function leaveRoom() {
  if (isLeaving.value) return

  console.log('🔍 [VideoRoom] leaveRoom - isCurrentHost 값:', isCurrentHost.value)
  
  // ✅ 로딩 화면 표시
  isConnecting.value = true
  isConnected.value = false
  
  // ✅ 먼저 beforeunload 핸들러 비활성화 (확인 메시지 방지)
  isBeforeUnloadHandled.value = true
  isLeaving.value = true

  try {
    // ✅ 호스트면 방 삭제 처리 (인증된 호스트만)
    if (isCurrentHost.value) {
      console.log('👑 [VideoRoom] 호스트 정상 나가기 - 방 삭제 및 메시지 전송')
      
      try {
        await sendHostLeftMessage()
        console.log('✅ [VideoRoom] 호스트 메시지 전송 완료')
      } catch (error) {
        console.error('❌ [VideoRoom] 호스트 메시지 전송 실패:', error)
      }
      
      // 인증된 호스트만 DELETE API 호출
      if (authStore.accessToken) {
        try {
          await callDeleteRoomAPI()
          console.log('✅ [VideoRoom] 방 삭제 API 완료')
        } catch (error) {
          console.error('❌ [VideoRoom] 방 삭제 API 실패:', error)
        }
      } else {
        console.log('⚠️ [VideoRoom] 게스트 호스트 - DELETE API 호출 안함')
      }
    }
  } catch (error) {
    console.error('❌ [VideoRoom] 호스트 나가기 처리 오류:', error)
  }
  
  // ✅ 항상 handleAutoLeave 호출 (오류 발생해도)
  console.log('🔄 [VideoRoom] handleAutoLeave 호출')
  await handleAutoLeave()
}

async function sendHostLeftMessage() {
  try {
    const message = {
      type: 'HOST_LEFT',
      timestamp: Date.now(),
      hostIdentity: room.value.localParticipant.identity
    }

    await room.value.localParticipant.publishData(
        new TextEncoder().encode(JSON.stringify(message)),
        'reliable'
    )

    await new Promise(resolve => setTimeout(resolve, 1000))

  } catch (error) {
    console.error('호스트 메시지 전송 실패:', error)
  }
}

// ========== 녹화 관련 상태 변수들 ==========
const isRecording = ref(false)
const recordingEgressId = ref('')
const recordingError = ref('')

/**
 * 녹화 시작 (roomName 포함)
 */
async function startRecording() {
  if (isRecording.value) {
    console.warn('⚠️ [VideoRoom] 이미 녹화 중입니다')
    return
  }

  try {
    console.log('🎬 [VideoRoom] 녹화 시작 요청...')
    
    // 🆕 roomName과 roomCode 모두 전송
    const requestBody = {
      roomId: roomId.value,
      roomName: roomCode.value,      // "Q3GSF4" (LiveKit room name)
      roomTitle: roomName.value      // "팀 미팅" (실제 방 제목)
    }

    console.log('📤 [VideoRoom] 녹화 시작 요청 데이터:', {
      roomCode: roomCode.value,
      roomTitle: roomName.value,
      requestBody: requestBody
    })

    const response = await fetch(`${APPLICATION_SERVER_URL}api/livekit/egress/start`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      },
      body: JSON.stringify(requestBody)
    })

    if (!response.ok) {
      const errorData = await response.json()
      throw new Error(errorData.errorMessage || '녹화 시작에 실패했습니다')
    }

    const result = await response.json()
    console.log('✅ [VideoRoom] 녹화 시작 성공:', result)

    // 녹화 상태 업데이트
    isRecording.value = true
    recordingEgressId.value = result.egressId
    recordingError.value = ''

    // 🆕 생성된 파일명 표시
    alert(`녹화가 시작되었습니다.`)

    return result.egressId

  } catch (error) {
    console.error('❌ [VideoRoom] 녹화 시작 실패:', error)
    recordingError.value = error.message
    alert('녹화 시작에 실패했습니다 잠시후 다시 시도해주세요')
    throw error
  }
}

/**
 * 녹화 중지
 */
async function stopRecording() {
  if (!isRecording.value || !recordingEgressId.value) {
    console.warn('⚠️ [VideoRoom] 녹화 중이 아닙니다')
    return
  }

  try {
    console.log('🛑 [VideoRoom] 녹화 중지 요청...')

    const requestBody = {
      egressId: recordingEgressId.value
    }

    console.log('📤 [VideoRoom] 녹화 중지 요청 데이터:', requestBody)

    const response = await fetch(`${APPLICATION_SERVER_URL}api/livekit/egress/stop`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(authStore.accessToken && { 'Authorization': `Bearer ${authStore.accessToken}` })
      },
      body: JSON.stringify(requestBody)
    })

    if (!response.ok) {
      const errorData = await response.json()
      throw new Error(errorData.errorMessage || '녹화 중지에 실패했습니다')
    }

    const result = await response.json()
    console.log('✅ [VideoRoom] 녹화 중지 성공:')

    // 녹화 상태 초기화
    isRecording.value = false
    recordingEgressId.value = ''
    recordingError.value = ''

    // 사용자에게 알림
    alert('녹화가 중지되었습니다.')

    return result

  } catch (error) {
    console.error('❌ [VideoRoom] 녹화 중지 실패:', error)
    recordingError.value = error.message
    alert('녹화 중지에 실패했습니다: ' + error.message)
    throw error
  }
}

/**
 * 녹화 토글 (시작/중지)
 */
async function toggleRecording() {
  if (isRecording.value) {
    await stopRecording()
  } else {
    await startRecording()
  }
}

// 🆕 녹화 정보 확인 함수 (디버깅용)
function logRecordingInfo() {
  console.log('🔍 [VideoRoom] 녹화 관련 정보:')
  console.log('  - roomCode:', roomCode.value)        // "Q3GSF4"
  console.log('  - roomName:', roomName.value)        // "팀 미팅"
  console.log('  - participantName:', participantName.value)
  console.log('  - isRecording:', isRecording.value)
  console.log('  - recordingEgressId:', recordingEgressId.value)
}

// onMounted에 추가 (디버깅용)
onMounted(async () => {
  console.log('🔄 [VideoRoom] onUnmounted - 컴포넌트 정리')
  
  // 녹화 중이면 중지
  if (isRecording.value && recordingEgressId.value) {
    console.log('🛑 [VideoRoom] 컴포넌트 정리 시 녹화 중지')
    stopRecording().catch(error => {
      console.error('❌ [VideoRoom] 컴포넌트 정리 시 녹화 중지 실패:', error)
    })
  }
  
  // 기존 정리 로직...
  window.removeEventListener('beforeunload', handleBeforeUnload)
  cleanupOnUnmount()
  // 🆕 방 정보 로드 후 녹화 정보 확인
  setTimeout(() => {
    logRecordingInfo()
  }, 3000)
})
// ✅ 화면공유 감지 시작 함수
function startScreenShareDetection() {
  console.log('🚀 [VideoRoom] 로컬 화면공유 감지 시작')

  // 중복 방지
  if (screenShareCheckInterval) {
    clearInterval(screenShareCheckInterval)
    screenShareCheckInterval = null
  }

  // 오탐 방지용 카운터
  let mutedCount = 0
  let endedCount = 0

  screenShareCheckInterval = setInterval(() => {
    console.log('⏰ [VideoRoom] 화면공유 상태 주기 체크')

    // 내가 화면공유자인 경우만 감지
    if (
        isScreenSharing.value &&
        screenShareTrack.value &&
        screenShareParticipant.value === participantName.value
    ) {
      const track = screenShareTrack.value.mediaStreamTrack
      if (track) {
        console.log(`📊 readyState=${track.readyState}, muted=${track.muted}`)

        // 상태 누적 체크
        if (track.readyState === 'ended') endedCount++
        else endedCount = 0

        if (track.muted === true) mutedCount++
        else mutedCount = 0

        // 3틱 이상(3초 연속) ended/muted 상태일 때만 중단 처리
        if (endedCount >= 3 || mutedCount >= 3) {
          console.log('🚫 [VideoRoom] 브라우저 화면공유 중단 최종 감지!')

          // 화면공유 감지 중지
          stopScreenShareDetection()

          // 상태 초기화
          isScreenSharing.value = false
          screenShareTrack.value = null
          screenShareParticipant.value = ''

          // 메인 비디오 교체
          if (mainVideoTrack.value?.source === Track.Source.ScreenShare && localTrack.value) {
            mainVideoTrack.value = markRaw(localTrack.value)
            mainVideoParticipant.value = participantName.value
            isMainVideoLocal.value = true
            console.log('✅ 메인 비디오를 로컬 카메라로 교체')
          }

          // LiveKit 동기화
          room.value?.localParticipant?.setScreenShareEnabled(false).catch(() => {})

          // 카운터 리셋
          mutedCount = 0
          endedCount = 0
        }
      }
    } else {
      // 화면공유가 중지되었거나 다른 참가자가 화면공유 중이면 감지 중지
      console.log('🛑 [VideoRoom] 화면공유 감지 조건 불만족, 감지 중지')
      stopScreenShareDetection()
    }
  }, 1000)
}

// ✅ 화면공유 감지 중지 함수
function stopScreenShareDetection() {
  if (screenShareCheckInterval) {
    clearInterval(screenShareCheckInterval)
    screenShareCheckInterval = null
    console.log('🛑 [VideoRoom] 화면공유 감지 중지')
  }
}

</script>

<template>
  <div class="video-room-container">

    
    <!-- 강제 나가기 중 오버레이 -->
    <div v-if="isLeaving" class="leaving-overlay">
      <div class="leaving-content">
        <div class="loading-spinner"></div>
        <h2>회의가 종료되었습니다</h2>
        <p>메인 페이지로 이동 중...</p>
      </div>
    </div>

    <!-- 연결 중 화면 -->
    <div v-else-if="isConnecting" class="connecting-screen">
      <div class="connecting-content">
        <div class="loading-spinner"></div>
        <h2 v-if="isLeaving">회의 종료 중...</h2>
        <h2 v-else>{{ roomName }}에 연결 중...</h2>
        <p v-if="isLeaving">{{ participantName }}님, 잠시만 기다려주세요</p>
        <p v-else>{{ participantName }}님, 잠시만 기다려주세요</p>
        <div class="connection-details">
          <span class="guest-badge" v-if="isGuest">게스트</span>
          <span class="member-badge" v-else>회원</span>
          <span class="host-badge" v-if="isCurrentHost">방장</span>
        </div>
      </div>
    </div>

    <!-- 에러 화면 -->
    <div v-else-if="error" class="error-screen">
      <div class="error-content">
        <!-- 🚫 강퇴 상태 표시 -->
        <div v-if="isKicked" class="kicked-content">
          <h2><i class="fa-solid fa-door-open"></i> 강퇴됨</h2>
          <p class="redirect-message">메인 페이지로 이동 중...</p>
        </div>
        
        <!-- 👋 일반 퇴장 상태 -->
        <div v-else-if="!isConnected && !roomJoined" class="disconnected-content">
          <h2><i class="fa-solid fa-exclamation-triangle"></i> 연결 종료</h2>
          <p class="redirect-message">메인 페이지로 이동 중...</p>
        </div>
        
        <!-- 🔌 기타 에러 상태 -->
        <div v-else>
          <h2><i class="fa-solid fa-link-slash"></i> 연결 실패</h2>
          <div class="error-actions">
            <button @click="goBack" class="btn-return">뒤로가기</button>
            <button @click="retryConnection" class="btn-retry">다시 시도</button>
          </div>
        </div>
      </div>
    </div>

    <!-- 비디오 화면 (연결 성공 시) -->
    <div v-else-if="isConnected && roomJoined" id="video-call-room">
      <div class="room-content" :class="{ 'chat-open': isChatOpen }">
        <VideoLayout
            :localTrack="localTrack"
            :remoteTracksMap="remoteTracksMap"
            :mainVideoTrack="mainVideoTrack"
            :mainVideoParticipant="mainVideoParticipant"
            :isMainVideoLocal="isMainVideoLocal"
            :screenShareTrack="screenShareTrack"
            :screenShareParticipant="screenShareParticipant"
            :participantName="participantName"
            :isChatOpen="isChatOpen"
            :activeSpeakers="activeSpeakers"
            :allVideoTracks="allVideoTracks"
            :room="room"
            :layoutMode="layoutMode"
            @update-main-video="handleUpdateMainVideo"
        />
      </div>

      <div class="chat-container" :class="{ 'open': isChatOpen }">
        <div class="chat-wrapper" v-show="isChatOpen">
          <ChatPanel
              v-if="room"
              :room="room"
              :participantName="participantName"
              :roomInfo="roomInfoData"
              @close="handleToggleChat"
          />
        </div>
      </div>

      <div class="control-container" :class="{ 'chat-open': isChatOpen }">
        <ControlPanel
            :room="room"
            :participantName="participantName"
            :roomName="roomName"
            :remoteParticipantsCount="remoteTracksMap.size"
            :isRecording="isRecording"
            :recordingError="recordingError"
            :isHost="isCurrentHost"
            :isScreenSharing="isScreenSharing"
            :isChatOpen="isChatOpen"
            @leave-room="leaveRoom"
            @toggle-chat="handleToggleChat"
            @toggle-screen-share="handleToggleScreenShare"
            @layout-changed="handleLayoutChanged"
            @toggle-recording="toggleRecording"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
/* 전체 컴포넌트에 dongle 폰트 적용 */
* {
  font-family: 'dongle', sans-serif !important;
}
.video-room-container {
  width: 100vw;
  height: 100vh;
  background: #1a1a1a;
  color: white;
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: 'dongle', sans-serif;
}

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
  padding: 40px;
  border-radius: 16px;
  background: rgba(0, 0, 0, 0.9);
}

.leaving-content h2 {
  margin: 20px 0 10px 0;
  font-size: 1.5rem;
  color: #ff6b6b;
  font-family: 'dongle', sans-serif;
}

.leaving-content p {
  margin: 0;
  opacity: 0.8;
  font-size: 1rem;
  font-family: 'dongle', sans-serif;
}

.connecting-screen, .error-screen {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100vh;
  width: 100vw;
}

.connecting-content, .error-content {
  text-align: center;
  max-width: 500px;
  padding: 2rem;
}

.loading-spinner {
  width: 50px;
  height: 50px;
  border: 4px solid rgba(255, 255, 255, 0.3);
  border-top: 4px solid white;
  border-radius: 50%;
  animation: spin 1s linear infinite;
  margin: 0 auto 1rem;
}

@keyframes spin {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

.connecting-content h2, .error-content h2 {
  margin: 1rem 0 0.5rem 0;
  font-size: 1.5rem;
  font-family: 'dongle', sans-serif;
}

.connecting-content p, .error-content p {
  opacity: 0.8;
  font-size: 1rem;
  margin-bottom: 1rem;
  font-family: 'dongle', sans-serif;
}

.connection-details {
  margin-top: 1rem;
  display: flex;
  gap: 8px;
  justify-content: center;
  align-items: center;
}

.guest-badge, .member-badge, .host-badge {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 12px;
  font-size: 0.8rem;
  font-weight: bold;
  font-family: 'dongle', sans-serif;
}

.guest-badge {
  background-color: #fbbf24;
  color: #1f2937;
}

.member-badge {
  background-color: #10b981;
  color: white;
}

.host-badge {
  background-color: #ef4444;
  color: white;
}

.error-actions {
  display: flex;
  gap: 1rem;
  justify-content: center;
  margin-top: 1.5rem;
}

.btn-return, .btn-retry {
  padding: 0.75rem 1.5rem;
  border: none;
  border-radius: 6px;
  font-weight: bold;
  cursor: pointer;
  transition: all 0.3s;
  font-family: 'dongle', sans-serif;
}

.btn-return {
  background-color: #6b7280;
  color: white;
}

.btn-return:hover {
  background-color: #4b5563;
}

.btn-retry {
  background-color: #3b82f6;
  color: white;
}

.btn-retry:hover {
  background-color: #2563eb;
}

#video-call-room {
  display: flex;
  flex-direction: column;
  height: 100vh;
  width: 100vw;
  background-color: #1a1a1a;
  position: relative;
  overflow: hidden;
  margin: 0;
  padding: 0;
}

.room-content {
  flex: 1;
  display: flex;
  position: relative;
  overflow: hidden;
  width: 100%;
  height: calc(100vh - 90px);
  transition: all 0.3s ease;
  margin: 0;
  padding: 0;
}

.room-content.chat-open {
  width: calc(100% - 350px);
  margin-right: 350px;
}

.chat-container {
  position: fixed;
  right: -350px;
  top: 0;
  bottom: 90px;
  width: 350px;
  background-color: white;
  transition: right 0.3s ease;
  z-index: 1000;
  box-shadow: -4px 0 15px rgba(0, 0, 0, 0.2);
  border-radius: 0 0 0 12px;
}

.chat-container.open {
  right: 0;
}

.chat-wrapper {
  height: 100%;
  overflow: hidden;
}

.control-container {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  background-color: #2a2a2a;
  padding: 12px 16px;
  z-index: 200;
  border-top: 1px solid #444;
  box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.3);
  transition: all 0.3s ease;
  height: 90px;
  min-height: 90px;
  max-height: 90px;
}

.control-container.chat-open {
  right: 350px;
}

@media (max-width: 768px) {
  .room-content {
    height: calc(100vh - 110px);
  }

  .room-content.chat-open {
    width: calc(100% - 280px);
    margin-right: 280px;
  }

  .chat-container {
    width: 280px;
    right: -280px;
    bottom: 110px;
  }

  .control-container {
    height: 110px;
    min-height: 110px;
    max-height: 110px;
  }

  .control-container.chat-open {
    right: 280px;
  }
}

.error-screen {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100vh;
  background: #1a1a1a;
}

.error-content {
  text-align: center;
  color: white;
  padding: 40px;
  border-radius: 16px;
  background: rgba(0, 0, 0, 0.9);
  max-width: 500px;
}

/* 🚫 강퇴 상태 스타일 */
.kicked-content {
  color: #ff6b6b;
}

.kicked-content h2 {
  font-size: 2.5rem;
  margin-bottom: 20px;
  color: #ff6b6b;
  font-family: 'dongle', sans-serif;
}

.kicked-content p {
  font-size: 1.2rem;
  margin-bottom: 15px;
  font-family: 'dongle', sans-serif;
}

/* 👋 일반 퇴장 상태 스타일 */
.disconnected-content {
  color: white;
}

.disconnected-content h2 {
  font-size: 2.5rem;
  margin-bottom: 20px;
  color: white;
  font-family: 'dongle', sans-serif;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 15px;
}

.disconnected-content h2 i {
  font-size: 2.5rem;
  color: #ffffff;
  display: inline-block;
  vertical-align: middle;
  min-width: 40px;
  text-align: center;
}


.disconnected-content p {
  font-size: 1.2rem;
  margin-bottom: 15px;
  font-family: 'dongle', sans-serif;
}

.redirect-message {
  color: white;
  font-size: 1rem;
  font-family: 'dongle', sans-serif;
}



.error-actions {
  margin-top: 30px;
  display: flex;
  gap: 15px;
  justify-content: center;
}

.btn-return, .btn-retry {
  padding: 12px 24px;
  border: none;
  border-radius: 8px;
  font-size: 1rem;
  cursor: pointer;
  transition: all 0.3s ease;
  font-family: 'dongle', sans-serif;
}

.btn-return {
  background: #6c757d;
  color: white;
}

.btn-return:hover {
  background: #5a6268;
}

.btn-retry {
  background: #007bff;
  color: white;
}

.btn-retry:hover {
  background: #0056b3;
}
</style>
