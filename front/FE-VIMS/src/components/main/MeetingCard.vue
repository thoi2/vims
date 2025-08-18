<template>
  <div class="meeting-card">
    <div class="meeting-info">
      <h4>{{ course.title }}</h4>
      <p>{{ formatDate(schedule.startDatetime) }} {{ formatTime(schedule.startDatetime) }} ~ {{ formatTime(schedule.endDatetime) }}</p>
      <p class="instructor">{{ course.instructorName }}</p>
    </div>
    <button 
      v-if="!isLoading && isJoinable" 
      class="join-button" 
      @click="$emit('join', { courseId: courseId, courseTitle: courseTitle, roomCode: roomCode })"
    >
      Join
    </button>
    <div v-else-if="isLoading" class="loading-text">
      확인 중...
    </div>
    <div v-else class="not-joinable-text">
      참여 불가
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useNotifStream } from '@/stores/notifStream'

const props = defineProps({
  course: {
    type: Object,
    required: true
  },
  schedule: {
    type: Object,
    required: true
  },
  courseId: {
    type: [String, Number],
    required: true
  },
  courseTitle: {
    type: String,
    required: true
  }
})

const emit = defineEmits(['join'])

// API 요청을 위한 변수들
const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'
const isJoinable = ref(false)
const roomCode = ref(null)
const isLoading = ref(true)

// 주기적 join 요청 관련 변수들
const pollingInterval = ref(null)
const isPolling = ref(false)

// SSE 알림 스토어
const notifStream = useNotifStream()

// 코스 참여 가능 여부 확인
const checkJoinable = async () => {
  const url = `${APPLICATION_SERVER_URL}api/course/joinable/${props.courseId}`
  
  console.log('🔍 [MeetingCard] 참여 가능 여부 확인 시작:', {
    courseId: props.courseId,
    courseTitle: props.courseTitle,
    url: url,
    APPLICATION_SERVER_URL: APPLICATION_SERVER_URL
  })
  
  try {
    console.log('📡 [MeetingCard] API 요청 전송:', url)
    
    const response = await fetch(url, {
      method: 'GET',
      headers: {
        'Content-Type': 'application/json'
      }
    })
    
    console.log('📡 [MeetingCard] API 응답 상태:', {
      status: response.status,
      statusText: response.statusText,
      ok: response.ok
    })
    
    if (response.ok) {
      const result = await response.json()
      console.log('📡 [MeetingCard] API 응답 데이터:', result)
      
      const wasJoinable = isJoinable.value
      isJoinable.value = result.joinable // API에서 오는 객체의 joinable 속성 사용
      roomCode.value = result.roomCode // roomCode 저장
      
      console.log('✅ [MeetingCard] API 응답 결과:', {
        courseId: props.courseId,
        courseTitle: props.courseTitle,
        apiResult: result,
        isJoinable: isJoinable.value,
        roomCode: roomCode.value
      })
      
      // joinable이 true가 되면 주기적 요청 시작
      if (!wasJoinable && isJoinable.value) {
        console.log('🎉 [MeetingCard] joinable이 true가 되어 주기적 요청 시작')
        startPolling()
      }
    } else {
      console.error('❌ [MeetingCard] API 요청 실패:', {
        status: response.status,
        statusText: response.statusText,
        url: url
      })
      
      // 응답 텍스트도 확인
      try {
        const errorText = await response.text()
        console.error('❌ [MeetingCard] API 에러 응답:', errorText)
      } catch (e) {
        console.error('❌ [MeetingCard] API 에러 응답 읽기 실패:', e)
      }
    }
  } catch (error) {
    console.error('❌ [MeetingCard] 참여 가능 여부 확인 실패:', {
      error: error.message,
      url: url,
      courseId: props.courseId
    })
  } finally {
    isLoading.value = false
  }
}

// 주기적 join 요청 시작
const startPolling = () => {
  if (isPolling.value) {
    console.log('🔄 [MeetingCard] 이미 주기적 요청이 실행 중입니다.')
    return
  }
  
  console.log('🔄 [MeetingCard] 주기적 join 요청 시작:', {
    courseId: props.courseId,
    courseTitle: props.courseTitle
  })
  
  isPolling.value = true
  
  // 5초마다 주기적 요청
  pollingInterval.value = setInterval(() => {
    console.log('⏰ [MeetingCard] 주기적 요청 타이머 실행:', {
      courseId: props.courseId,
      courseTitle: props.courseTitle,
      isJoinable: isJoinable.value,
      isPolling: isPolling.value
    })
    
    if (!isJoinable.value) {
      console.log('🛑 [MeetingCard] join 버튼이 비활성화되어 주기적 요청 중단')
      stopPolling()
      return
    }
    
    console.log('🔄 [MeetingCard] 주기적 join 요청 실행:', {
      courseId: props.courseId,
      courseTitle: props.courseTitle
    })
    checkJoinable()
  }, 5000) // 5초 간격
}

// 주기적 join 요청 중단
const stopPolling = () => {
  if (!isPolling.value) {
    return
  }
  
  console.log('🛑 [MeetingCard] 주기적 join 요청 중단:', {
    courseId: props.courseId,
    courseTitle: props.courseTitle
  })
  
  isPolling.value = false
  
  if (pollingInterval.value) {
    clearInterval(pollingInterval.value)
    pollingInterval.value = null
  }
}

// SSE 알림 처리 함수들
const handleCreateRoomNotification = (notification) => {
  // 방 생성 알림이 현재 코스와 관련된 것인지 확인
  if (notification.payload?.courseId === Number(props.courseId)) {
    console.log('🎉 [MeetingCard] 방 생성 알림 수신:', {
      courseId: props.courseId,
      roomCode: notification.payload.roomCode,
      roomTitle: notification.payload.roomTitle
    })
    
    // join 버튼 활성화 및 roomCode 설정
    isJoinable.value = true
    roomCode.value = notification.payload.roomCode
    isLoading.value = false
    
    // 주기적 join 요청 시작 (이미 실행 중이 아닌 경우에만)
    if (!isPolling.value) {
      console.log('🎉 [MeetingCard] SSE 알림으로 인한 주기적 요청 시작')
      startPolling()
    }
  }
}



// SSE 이벤트 리스너 등록
const setupNotificationListeners = () => {
  console.log('🔗 [MeetingCard] SSE 리스너 등록 시작')
  
  // CREATE_ROOM 이벤트 리스너
  notifStream.es.addEventListener('CREATE_ROOM', (event) => {
    try {
      const notification = JSON.parse(event.data)
      console.log('📨 [MeetingCard] CREATE_ROOM 이벤트 수신:', notification)
      handleCreateRoomNotification(notification)
    } catch (error) {
      console.error('CREATE_ROOM 알림 파싱 실패:', error)
    }
  })
  

  
  console.log('✅ [MeetingCard] SSE 리스너 등록 완료')
}

// 컴포넌트 마운트 시 참여 가능 여부 확인 및 SSE 리스너 설정
onMounted(() => {
  console.log('🚀 [MeetingCard] 컴포넌트 마운트:', {
    courseId: props.courseId,
    courseTitle: props.courseTitle,
    APPLICATION_SERVER_URL: APPLICATION_SERVER_URL
  })
  
  checkJoinable()
  
  // SSE 연결 상태 모니터링
  const checkSSEConnection = () => {
    console.log('🔗 [MeetingCard] SSE 연결 상태 확인:', {
      isConnected: notifStream.isConnected,
      hasEventSource: !!notifStream.es
    })
    
    if (notifStream.isConnected && notifStream.es) {
      console.log('✅ [MeetingCard] SSE 연결 확인됨, 리스너 등록')
      setupNotificationListeners()
    } else {
      console.log('⏳ [MeetingCard] SSE 연결 대기 중')
      setTimeout(checkSSEConnection, 500) // 500ms 후 다시 확인
    }
  }
  
  checkSSEConnection()
})

// 컴포넌트 언마운트 시 리스너 정리
onUnmounted(() => {
  // SSE 리스너는 스토어에서 관리되므로 별도 정리 불필요
  // 주기적 join 요청 정리
  stopPolling()
})

// 날짜 포맷팅 함수 (년.월.일 형식)
const formatDate = (dateTimeString) => {
  if (!dateTimeString) return ''
  const date = new Date(dateTimeString)
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}.${month}.${day}`
}

// 시간 포맷팅 함수
const formatTime = (dateTimeString) => {
  if (!dateTimeString) return ''
  const date = new Date(dateTimeString)
  return date.toLocaleTimeString('ko-KR', { 
    hour: '2-digit', 
    minute: '2-digit',
    hour12: false 
  })
}
</script>

<style scoped>
.meeting-card {
  background-color: #3a3a3a;
  border-radius: 8px;
  padding: 1.5rem;
  margin-bottom: 1rem;
  display: flex;
  justify-content: space-between;
  align-items: center;
  transition: background-color 0.2s ease;
}

.meeting-card:hover {
  background-color: #404040;
}

.meeting-info h4 {
  font-size: 1.2rem;
  margin: 0 0 0.5rem 0;
  color: white;
}

.meeting-info p {
  font-size: 1rem;
  margin: 0 0 0.25rem 0;
  color: #ccc;
}

.meeting-info .instructor {
  font-size: 0.9rem;
  color: #999;
  margin-bottom: 0;
}

.join-button {
  background-color: #583ED2;
  color: white;
  border: none;
  padding: 0.75rem 1.5rem;
  border-radius: 6px;
  cursor: pointer;
  font-weight: bold;
  transition: background-color 0.2s ease;
}

.join-button:hover {
  background-color: #4a2fb8;
}

.loading-text {
  color: #999;
  font-size: 0.9rem;
  font-style: italic;
}

.not-joinable-text {
  color: #dc3545;
  font-size: 0.9rem;
  font-weight: bold;
}
</style>