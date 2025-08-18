<template>
  <div v-if="isOpen" class="modal-overlay" @click="$emit('close')">
    <div class="calendar-modal" @click.stop @keydown="handleKeydown" tabindex="0">
      <div class="modal-header">
        <h3>시간표 관리</h3>
        <button class="close-btn" @click="$emit('close')">×</button>
      </div>

      <div class="modal-content">
        <div class="date-row">
          <span class="date-text">{{ formattedDate }}</span>
        </div>

        <!-- 내 수강 코스 목록 -->
        <div v-if="myEnrolledSchedules.length > 0" class="section">
          <h4 class="section-title">내 수강 코스</h4>
          <div class="my-courses-list">
            <div v-for="item in myEnrolledSchedules" :key="item.id" class="my-course-item">
              <div class="course-info">
                <div class="title-section">
                  <div class="title">{{ item.title }}</div>
                  <span v-if="item.isRecurring" class="badge">정기</span>
                </div>
                <div v-if="item.description" class="description">강의 설명 : {{ item.description }}</div>
                <div class="sub">
                  <span v-if="item.time">{{ item.time }}</span>
                  <span v-if="item.time && (item.location || item.instructorName)"> · </span>
                  <span v-if="item.location">{{ item.location }}</span>
                  <span v-if="item.location && item.instructorName"> · </span>
                  <span v-if="item.instructorName" class="instructor">강사: {{ item.instructorName }}</span>
                </div>
              </div>
              <div class="course-actions">
                <button 
                  class="withdraw-btn" 
                  @click="withdrawFromCourse(item.courseId, item.title)"
                  :disabled="withdrawing"
                >
                  {{ withdrawing === item.courseId ? '삭제 중...' : '수강 취소' }}
                </button>
              </div>
            </div>
          </div>
        </div>

        <!-- 새로운 코스 추가 -->
        <div class="section">
          <h4 class="section-title">코스 신청</h4>
          <div class="schedule-list">
            <div v-for="item in paginatedAvailableSchedules" :key="item.id" class="schedule-item">
              <div class="course-info">
                <div class="title-section">
                  <div class="title">{{ item.title }}</div>
                  <span v-if="item.isRecurring" class="badge">정기</span>
                </div>
                <div v-if="item.description" class="description">{{ item.description }}</div>
                <div class="sub">
                  <span v-if="item.time">{{ item.time }}</span>
                  <span v-if="item.time && (item.location || item.instructorName)"> · </span>
                  <span v-if="item.location">{{ item.location }}</span>
                  <span v-if="item.location && item.instructorName"> · </span>
                  <span v-if="item.instructorName" class="instructor">강사: {{ item.instructorName }}</span>
                </div>
              </div>
              <div class="course-actions">
                <button 
                  v-if="!isVerified(item.courseId)" 
                  class="code-btn" 
                  @click="emit('open-join', { courseId: item.courseId, title: item.title, instructorId: item.instructorId })"
                >
                  코드 확인
                </button>
                <button 
                  v-else 
                  class="add-btn" 
                  @click="addToCalendar(item)"
                >
                  캘린더에 추가
                </button>
              </div>
            </div>
            <div v-if="!availableSchedules.length" class="no-courses">
              해당 날짜에 추가 가능한 새 코스가 없습니다.
            </div>
          </div>
          
          <!-- 페이지네이션 -->
          <div v-if="availableSchedules.length > 5" class="pagination">
            <button 
              @click="currentPage--" 
              :disabled="currentPage === 1"
              class="pagination-btn"
            >
              <i class="fas fa-chevron-left"></i>
            </button>
            <span class="page-info">{{ currentPage }} / {{ totalPages }}</span>
            <button 
              @click="currentPage++" 
              :disabled="currentPage === totalPages"
              class="pagination-btn"
            >
              <i class="fas fa-chevron-right"></i>
            </button>
          </div>
        </div>

        <div class="modal-actions">
          <button class="cancel-btn" @click="$emit('close')">닫기</button>
        </div>
      </div>
    </div>
  </div>

</template>

<script setup>
import { computed, ref, watch, onMounted } from 'vue'
import { useAuthStore } from '@/stores/auth.js'

const props = defineProps({
  isOpen: { type: Boolean, default: false },
  date: { type: Date, required: true },
  verifiedIds: { type: Array, default: () => [] },
  enrolledCourseIds: { type: Array, default: () => [] }
})

const emit = defineEmits(['close', 'save', 'open-join', 'course-added', 'course-withdrawn'])
const authStore = useAuthStore()
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')
const API_PREFIX = import.meta.env.VITE_API_PREFIX || '/api'
const apiUrl = (path) => `${API_BASE_URL}${API_PREFIX}${path}`

const selectedIds = ref([])
const schedules = ref([])
const loading = ref(false)
const error = ref('')
const withdrawing = ref(null) // 수강 취소 중인 코스 ID
const currentPage = ref(1) // 현재 페이지
const itemsPerPage = 5 // 페이지당 아이템 수

const formattedDate = computed(() => {
  try {
    return props.date.toLocaleDateString('ko-KR', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'short' })
  } catch {
    return ''
  }
})

const toLocalDate = (d) => {
  const yyyy = d.getFullYear()
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${yyyy}-${mm}-${dd}`
}

const fetchSchedulesByDate = async (date) => {
  try {
    loading.value = true
    error.value = ''
    selectedIds.value = []
    schedules.value = []
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    const dateStr = toLocalDate(date)
    let url = apiUrl(`/course/search/by-start-date?date=${encodeURIComponent(dateStr)}`)
    let res = await fetch(url, {
      headers: {
        'Authorization': accessToken ? `Bearer ${accessToken}` : undefined
      },
      credentials: 'include'
    })
    
    if (!res.ok) {
      const text = await res.text().catch(() => '')
      throw new Error(text || `강의 조회 실패 (${res.status})`)
    }
    const courses = await res.json()
    console.log('📅 [CalendarModal] 받은 강의 데이터:', courses)
    
    // courses: Array<CourseResponse>. 각 코스에서 타이틀과 시간 범위를 추출해 표시용 항목 구성
    const items = []
    const getCourseId = (c) => c.id ?? c.courseId
    const getInstructorId = (c) => c.instructorId ?? c.instructor_id ?? c.instructor?.id ?? null
    courses.forEach((c) => {
      console.log('📝 [CalendarModal] 처리 중인 강의:', {
        title: c.title,
        hasSchedules: Array.isArray(c.schedules) && c.schedules.length > 0,
        schedules: c.schedules,
        startTime: c.startTime,
        endTime: c.endTime,
        startDatetime: c.startDatetime,
        endDatetime: c.endDatetime,
        isRecurring: c.isRecurring || c.recurring
      })
      // 정기 강의인지 단발성 강의인지 확인
      const isRecurring = c.isRecurring || c.recurring
      
      if (Array.isArray(c.schedules) && c.schedules.length && isRecurring) {
        // 정기 강의의 경우
        console.log('📅 [CalendarModal] 정기 강의 처리:', c.title)
        c.schedules.forEach((s, idx) => {
          // 정기 강의 시간 포맷팅 (오전/오후 형태로)
          let timeFormatted = undefined
          if (s.startTime && s.endTime) {
            console.log('🔍 [CalendarModal] 정기 강의 시간 원본:', { startTime: s.startTime, endTime: s.endTime })
            try {
              // 시간 형식 검증 및 포맷팅
              const formatTime = (timeStr) => {
                console.log('🔍 [CalendarModal] 시간 포맷팅 시도:', timeStr)
                // HH:MM 또는 HH:MM:SS 형태인지 확인
                if (/^\d{1,2}:\d{2}(:\d{2})?$/.test(timeStr)) {
                  const timeParts = timeStr.split(':')
                  const hours = parseInt(timeParts[0])
                  const minutes = parseInt(timeParts[1])
                  const date = new Date()
                  date.setHours(hours, minutes, 0, 0)
                  if (isNaN(date.getTime())) {
                    console.warn('⚠️ [CalendarModal] Invalid Date 생성됨:', timeStr)
                    return timeStr
                  }
                  const formatted = date.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
                  console.log('✅ [CalendarModal] 시간 포맷팅 성공:', timeStr, '->', formatted)
                  return formatted
                }
                console.log('⚠️ [CalendarModal] 시간 형식 불일치:', timeStr)
                return timeStr // 포맷팅 불가시 원본 반환
              }
              
              const startTimeStr = formatTime(s.startTime)
              const endTimeStr = formatTime(s.endTime)
              timeFormatted = `${startTimeStr} ~ ${endTimeStr}`
              console.log('✅ [CalendarModal] 정기 강의 시간 포맷팅 성공:', timeFormatted)
            } catch (err) {
              console.warn('⚠️ [CalendarModal] 정기 강의 시간 포맷팅 실패:', err, s.startTime, s.endTime)
              timeFormatted = `${s.startTime} ~ ${s.endTime}`
            }
          }
          
          items.push({
            id: `${getCourseId(c)}:${idx}`,
            title: c.title,
            description: c.description || '',
            time: timeFormatted,
            location: s.location || '',
            courseId: getCourseId(c),
            instructorId: getInstructorId(c),
            instructorName: c.instructorName || c.instructor_name || c.instructor?.username || c.instructor?.name || '',
            isRecurring: true
          })
        })
      } else {
        // 단발성 강의의 경우 - 강의 자체에서 시간 정보 추출
        console.log('🔍 [CalendarModal] 단발성 강의 전체 객체:', c)
        console.log('🔍 [CalendarModal] 단발성 강의 시간 추출 시도:', {
          title: c.title,
          startTime: c.startTime,
          endTime: c.endTime,
          startDatetime: c.startDatetime,
          endDatetime: c.endDatetime,
          schedules: c.schedules,
          schedulesLength: c.schedules?.length,
          firstSchedule: c.schedules?.[0]
        })
        
        let timeInfo = ''
        
        // 1. startTime, endTime 필드에서 추출
        if (c.startTime && c.endTime) {
          console.log('🔍 [CalendarModal] 단발성 강의 시간 원본:', { startTime: c.startTime, endTime: c.endTime })
          try {
            // 안전한 시간 포맷팅 함수
            const formatTime = (timeStr) => {
              console.log('🔍 [CalendarModal] 단발성 시간 포맷팅 시도:', timeStr)
              // HH:MM 또는 HH:MM:SS 형태인지 확인
              if (/^\d{1,2}:\d{2}(:\d{2})?$/.test(timeStr)) {
                const timeParts = timeStr.split(':')
                const hours = parseInt(timeParts[0])
                const minutes = parseInt(timeParts[1])
                const date = new Date()
                date.setHours(hours, minutes, 0, 0)
                if (isNaN(date.getTime())) {
                  console.warn('⚠️ [CalendarModal] Invalid Date 생성됨:', timeStr)
                  return timeStr
                }
                const formatted = date.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
                console.log('✅ [CalendarModal] 단발성 시간 포맷팅 성공:', timeStr, '->', formatted)
                return formatted
              }
              console.log('⚠️ [CalendarModal] 단발성 시간 형식 불일치:', timeStr)
              return timeStr // 포맷팅 불가시 원본 반환
            }
            
            const startTimeStr = formatTime(c.startTime)
            const endTimeStr = formatTime(c.endTime)
            timeInfo = `${startTimeStr} ~ ${endTimeStr}`
            console.log('✅ [CalendarModal] startTime/endTime에서 추출 (포맷됨):', timeInfo)
          } catch (err) {
            console.warn('⚠️ [CalendarModal] 시간 포맷팅 실패, 원본 사용:', err, c.startTime, c.endTime)
            timeInfo = `${c.startTime} ~ ${c.endTime}`
            console.log('✅ [CalendarModal] startTime/endTime에서 추출 (원본):', timeInfo)
          }
        }
        // 2. startDatetime, endDatetime에서 시간 추출  
        else if (c.startDatetime && c.endDatetime) {
          try {
            const startDate = new Date(c.startDatetime)
            const endDate = new Date(c.endDatetime)
            const startTimeStr = startDate.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
            const endTimeStr = endDate.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
            timeInfo = `${startTimeStr} ~ ${endTimeStr}`
            console.log('✅ [CalendarModal] startDatetime/endDatetime에서 추출:', timeInfo)
          } catch (err) {
            console.warn('⚠️ [CalendarModal] 날짜 파싱 실패:', err)
          }
        }
        // 3. schedules 배열에서 시간 정보 추출 (단발성 강의도 schedules 배열을 가질 수 있음)
        else if (c.schedules && c.schedules.length > 0) {
          const s = c.schedules[0]
          console.log('🔍 [CalendarModal] 첫 번째 스케줄 확인:', s)
          
          if (s.startTime && s.endTime) {
            console.log('🔍 [CalendarModal] 스케줄 시간 원본:', { startTime: s.startTime, endTime: s.endTime })
            try {
              // 안전한 시간 포맷팅 함수
              const formatTime = (timeStr) => {
                // console.log('🔍 [CalendarModal] 스케줄 시간 포맷팅 시도:', timeStr)
                // HH:MM 또는 HH:MM:SS 형태인지 확인
                if (/^\d{1,2}:\d{2}(:\d{2})?$/.test(timeStr)) {
                  const timeParts = timeStr.split(':')
                  const hours = parseInt(timeParts[0])
                  const minutes = parseInt(timeParts[1])
                  const date = new Date()
                  date.setHours(hours, minutes, 0, 0)
                  if (isNaN(date.getTime())) {
                    console.warn('⚠️ [CalendarModal] Invalid Date 생성됨:', timeStr)
                    return timeStr
                  }
                  const formatted = date.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
                  // console.log('✅ [CalendarModal] 스케줄 시간 포맷팅 성공:', timeStr, '->', formatted)
                  return formatted
                }
                // console.log('⚠️ [CalendarModal] 스케줄 시간 형식 불일치:', timeStr)
                return timeStr // 포맷팅 불가시 원본 반환
              }
              
              const startTimeStr = formatTime(s.startTime)
              const endTimeStr = formatTime(s.endTime)
              timeInfo = `${startTimeStr} ~ ${endTimeStr}`
              // console.log('✅ [CalendarModal] 첫 번째 스케줄에서 추출 (포맷됨):', timeInfo)
            } catch (err) {
              console.warn('⚠️ [CalendarModal] 스케줄 시간 포맷팅 실패, 원본 사용:', err, s.startTime, s.endTime)
              timeInfo = `${s.startTime} ~ ${s.endTime}`
              // console.log('✅ [CalendarModal] 첫 번째 스케줄에서 추출 (원본):', timeInfo)
            }
          } else if (s.startDatetime && s.endDatetime) {
            try {
              const startDate = new Date(s.startDatetime)
              const endDate = new Date(s.endDatetime)
              const startTimeStr = startDate.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
              const endTimeStr = endDate.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
              timeInfo = `${startTimeStr} ~ ${endTimeStr}`
              // console.log('✅ [CalendarModal] 첫 번째 스케줄 datetime에서 추출:', timeInfo)
            } catch (err) {
              console.warn('⚠️ [CalendarModal] 스케줄 날짜 파싱 실패:', err)
            }
          }
        }
        
        //console.log('📤 [CalendarModal] 최종 시간 정보:', timeInfo)
        
        items.push({ 
          id: `${getCourseId(c)}:0`, 
          title: c.title, 
          description: c.description || '',
          time: timeInfo, 
          location: c.location || '', 
          courseId: getCourseId(c),
          instructorId: getInstructorId(c),
          instructorName: c.instructorName || c.instructor_name || c.instructor?.username || c.instructor?.name || '',
          isRecurring: false
        })
      }
    })
    // 동일 타이틀/시간/장소/강사 중복 제거
    const seen = new Set()
    const uniqueItems = []
    for (const it of items) {
      const key = `${it.title}|${it.time || ''}|${it.location || ''}|${it.instructorName || ''}`
      if (!seen.has(key)) {
        seen.add(key)
        uniqueItems.push(it)
      }
    }
    schedules.value = uniqueItems
    console.log('📋 [CalendarModal] 최종 생성된 스케줄 목록:', uniqueItems)
  } catch (e) {
    error.value = e.message || '강의 목록을 불러오지 못했습니다.'
  } finally {
    loading.value = false
  }
}

// 코드 검증 완료 여부 확인
const isVerified = (courseId) => {
  return props.verifiedIds.includes(String(courseId))
}

// 이미 수강신청된 강의인지 확인
const isEnrolled = (courseId) => {
  return props.enrolledCourseIds.includes(String(courseId))
}

// 내가 수강중인 스케줄 (해당 날짜)
const myEnrolledSchedules = computed(() => {
  return schedules.value.filter(item => isEnrolled(item.courseId))
})

// 추가 가능한 스케줄 (수강하지 않은 것만)
const availableSchedules = computed(() => {
  return schedules.value.filter(item => !isEnrolled(item.courseId))
})

// 페이지네이션 관련 computed 속성들
const totalPages = computed(() => {
  return Math.ceil(availableSchedules.value.length / itemsPerPage)
})

const paginatedAvailableSchedules = computed(() => {
  const startIndex = (currentPage.value - 1) * itemsPerPage
  const endIndex = startIndex + itemsPerPage
  return availableSchedules.value.slice(startIndex, endIndex)
})

// watch 함수들을 computed 속성들 다음에 배치
watch(() => props.date, (newDate) => {
  if (newDate) {
    fetchSchedulesByDate(newDate)
    currentPage.value = 1 // 날짜가 변경되면 페이지를 1로 리셋
  }
}, { immediate: true })

// availableSchedules가 변경될 때 페이지 리셋
watch(() => availableSchedules.value.length, () => {
  currentPage.value = 1
})

// 캘린더에 코스 추가
const addToCalendar = async (item) => {
  try {
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    
    // 실제로는 이미 join되어 있으므로 바로 캘린더 업데이트 이벤트 발생
    emit('course-added', {
      dateString: props.date.toDateString(),
      course: { id: item.id, title: item.title, checked: true }
    })
  } catch (e) {
    console.error('캘린더 추가 실패:', e)
  }
}

// 수강 취소
const withdrawFromCourse = async (courseId, courseTitle) => {
  if (!confirm(`"${courseTitle}" 수강을 취소하시겠습니까?`)) {
    return
  }

  try {
    withdrawing.value = courseId
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    
    const res = await fetch(apiUrl(`/course/student/withdraw/${courseId}`), {
      method: 'DELETE',
      headers: {
        'Authorization': accessToken ? `Bearer ${accessToken}` : undefined
      },
      credentials: 'include'
    })
    
    if (!res.ok) {
      const text = await res.text().catch(() => '')
      if (res.status === 404) {
        throw new Error('존재하지 않는 코스입니다.')
      } else if (res.status === 400) {
        throw new Error('해당 코스에 등록되지 않은 사용자입니다.')
      } else {
        throw new Error(text || `수강 취소 실패 [${res.status}]`)
      }
    }
    
    // 성공시 부모에게 알림 (캘린더에서 제거)
    emit('course-withdrawn', {
      courseId,
      courseTitle,
      dateString: props.date.toDateString()
    })
    
    // 스케줄 목록 다시 불러오기
    await fetchSchedulesByDate(props.date)
    
    alert('수강 취소가 완료되었습니다.')
  } catch (e) {
    console.error('수강 취소 실패:', e)
    alert(e.message || '수강 취소에 실패했습니다.')
  } finally {
    withdrawing.value = null
  }
}

const handleKeydown = (e) => {
  if (e.key === 'Escape') {
    emit('close')
  }
}

onMounted(() => {
  setTimeout(() => {
    const modal = document.querySelector('.calendar-modal')
    if (modal) modal.focus()
  }, 50)
})
</script>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0,0,0,0.65);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
}

.calendar-modal {
  background: linear-gradient(135deg, rgba(45,45,45,0.96), rgba(35,35,35,0.96));
  backdrop-filter: blur(8px);
  border-radius: 14px;
  width: 640px;
  max-width: 95vw;
  height: 640px;
  border: 1px solid rgba(255,255,255,0.08);
  outline: none;
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 1rem 1.25rem;
  border-bottom: 1px solid rgba(255,255,255,0.08);
}

.modal-header h3 {
  margin: 0;
  color: #fff;
  font-family: 'dongle', sans-serif;
  font-size: 1.6rem;
}

.close-btn {
  background: transparent;
  border: none;
  color: #bbb;
  font-size: 1.4rem;
  cursor: pointer;
}

.modal-content {
  padding: 1rem 1.25rem 1.25rem;
  height: calc(640px - 80px); /* 모달 높이에서 헤더 높이 제외 */
  overflow-y: auto;
  display: flex;
  flex-direction: column;
}

.error-text { color: #fca5a5; font-size: 0.9rem; margin-bottom: 0.5rem; }
.date-row {
  margin-bottom: 0.75rem;
}
.date-text {
  color: #d1d5db;
  font-size: 0.95rem;
}

.schedule-list {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  max-height: 300px; /* 고정된 최대 높이로 변경 */
  overflow-y: auto;
  flex: 1; /* 남은 공간을 차지하도록 */
}

.schedule-item {
  background: rgba(26,26,26,0.7);
  border: 1px solid rgba(255,255,255,0.08);
  border-radius: 10px;
  padding: 0.75rem;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.course-info {
  flex: 1;
}

.title-section {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 0.2rem;
}

.course-info .title {
  color: #fff;
  font-family: 'dongle', sans-serif;
  font-size: 1.2rem;
  margin: 0;
}

.badge {
  background: rgba(124,58,237,0.2);
  color: #c4b5fd;
  border: 1px solid rgba(124,58,237,0.35);
  padding: 0.05rem 0.4rem;
  border-radius: 6px;
  font-size: 0.8rem;
  flex-shrink: 0;
}

.course-info .description {
  color: #9ca3af;
  font-size: 0.8rem;
  margin-top: 0.2rem;
  font-style: italic;
  line-height: 1.3;
  word-break: break-all;
  white-space: pre-wrap;
  max-width: 40ch;
}

.course-info .sub {
  color: #a3a3a3;
  font-size: 0.85rem;
  margin-top: 0.1rem;
}

.course-info .sub .instructor {
  color: #c4b5fd;
  font-weight: 500;
}

.course-actions {
  flex-shrink: 0;
}

.code-btn, .add-btn, .enrolled-btn {
  background: rgba(124,58,237,0.15);
  color: #c4b5fd;
  border: 1px solid rgba(124,58,237,0.35);
  border-radius: 8px;
  padding: 0.35rem 0.6rem;
  cursor: pointer;
  font-size: 0.9rem;
  transition: all 0.2s ease;
}

.add-btn {
  background: linear-gradient(135deg, #7c3aed, #6b21a8);
  color: #fff;
  border-color: rgba(255,255,255,0.12);
}

.enrolled-btn {
  background: rgba(64,64,64,0.6);
  color: #9ca3af;
  border-color: rgba(255,255,255,0.08);
  cursor: not-allowed;
  opacity: 0.7;
}

.code-btn:hover, .add-btn:hover {
  transform: translateY(-1px);
}

.section {
  margin-bottom: 1.5rem;
  flex-shrink: 0; /* section이 압축되지 않도록 */
}

.section-title {
  color: #f3f4f6;
  font-family: 'dongle', sans-serif;
  font-size: 1.3rem;
  margin: 0 0 0.75rem 0;
  border-bottom: 1px solid rgba(255,255,255,0.1);
  padding-bottom: 0.5rem;
}

.my-courses-list {
  display: flex;
  flex-direction: column;
  gap: 0.5rem;
  margin-bottom: 1rem;
  max-height: 200px; /* 최대 높이 제한 */
  overflow-y: auto;
}

.my-course-item {
  background: rgba(76, 175, 80, 0.1);
  border: 1px solid rgba(76, 175, 80, 0.2);
  border-radius: 10px;
  padding: 0.75rem;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.withdraw-btn {
  background: rgba(239, 68, 68, 0.15);
  color: #fca5a5;
  border: 1px solid rgba(239, 68, 68, 0.35);
  border-radius: 8px;
  padding: 0.35rem 0.6rem;
  cursor: pointer;
  font-size: 0.9rem;
  transition: all 0.2s ease;
}

.withdraw-btn:hover:not(:disabled) {
  background: rgba(239, 68, 68, 0.25);
  transform: translateY(-1px);
}

.withdraw-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.no-courses {
  text-align: center;
  color: #9ca3af;
  font-size: 0.95rem;
  padding: 1rem 0;
  font-style: italic;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  margin-top: auto; /* 하단에 고정 */
  padding-top: 1rem;
  border-top: 1px solid rgba(255,255,255,0.08);
  flex-shrink: 0; /* 액션 버튼이 압축되지 않도록 */
}
.cancel-btn, .save-btn {
  padding: 0.6rem 1rem;
  border-radius: 8px;
  border: 1px solid rgba(255,255,255,0.14);
  cursor: pointer;
  font-family: 'dongle', sans-serif;
  font-size: 1rem;
}
.cancel-btn {
  background: rgba(255,255,255,0.06);
  color: #e5e7eb;
}
.save-btn {
  background: linear-gradient(135deg, #7c3aed, #6b21a8);
  color: #fff;
}

/* 스크롤바 스타일링 */
.modal-content::-webkit-scrollbar,
.schedule-list::-webkit-scrollbar,
.my-courses-list::-webkit-scrollbar {
  width: 8px;
}

.modal-content::-webkit-scrollbar-track,
.schedule-list::-webkit-scrollbar-track,
.my-courses-list::-webkit-scrollbar-track {
  background: #2a2a2a;
  border-radius: 4px;
}

.modal-content::-webkit-scrollbar-thumb,
.schedule-list::-webkit-scrollbar-thumb,
.my-courses-list::-webkit-scrollbar-thumb {
  background: #555;
  border-radius: 4px;
}

.modal-content::-webkit-scrollbar-thumb:hover,
.schedule-list::-webkit-scrollbar-thumb:hover,
.my-courses-list::-webkit-scrollbar-thumb:hover {
  background: #777;
}

/* 페이지네이션 스타일 */
.pagination {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 1rem;
  margin-top: 1rem;
  padding: 0.75rem;
  background: rgba(255, 255, 255, 0.05);
  border-radius: 8px;
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.pagination-btn {
  background: rgba(124, 58, 237, 0.2);
  color: #c4b5fd;
  border: 1px solid rgba(124, 58, 237, 0.35);
  border-radius: 6px;
  padding: 0.5rem 0.75rem;
  cursor: pointer;
  font-size: 0.9rem;
  transition: all 0.2s ease;
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 40px;
}

.pagination-btn:hover:not(:disabled) {
  background: rgba(124, 58, 237, 0.3);
  transform: translateY(-1px);
}

.pagination-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
  background: rgba(255, 255, 255, 0.1);
  border-color: rgba(255, 255, 255, 0.2);
}

.page-info {
  color: #d1d5db;
  font-size: 0.9rem;
  font-weight: 500;
  min-width: 60px;
  text-align: center;
}

@media (max-width: 640px) {
  .calendar-modal { width: 95vw; }
  
  .pagination {
    gap: 0.5rem;
    padding: 0.5rem;
  }
  
  .pagination-btn {
    padding: 0.4rem 0.6rem;
    font-size: 0.8rem;
    min-width: 35px;
  }
  
  .page-info {
    font-size: 0.8rem;
    min-width: 50px;
  }
}
</style>
