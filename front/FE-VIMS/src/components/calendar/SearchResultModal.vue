<template>
  <div v-if="isOpen" class="modal-overlay" @click="$emit('close')">
    <div class="result-modal" @click.stop @keydown="handleKeydown" tabindex="0">
      <div class="modal-header">
        <h3>검색 결과</h3>
        <button class="close-btn" @click="$emit('close')">×</button>
      </div>

      <div class="modal-content">
        <div v-if="!results || results.length === 0" class="empty">검색 결과가 없습니다.</div>

        <div v-else class="content-wrapper">
          <!-- 탭 메뉴 -->
          <div class="tab-menu">
            <button 
              class="tab-btn" 
              :class="{ active: activeTab === 'recurring' }"
              @click="activeTab = 'recurring'"
            >
              정기 강의 ({{ recurringCourses.length }})
            </button>
            <button 
              class="tab-btn" 
              :class="{ active: activeTab === 'onetime' }"
              @click="activeTab = 'onetime'"
            >
              일회성 강의 ({{ onetimeCourses.length }})
            </button>
          </div>

          <!-- 현재 탭 결과 리스트 -->
          <div class="result-list">
            <div class="course-item" v-for="(c, idx) in currentPageCourses" :key="c.id || c.courseId || idx">
            <div class="course-header">
              <div class="title-section">
                <div class="title">{{ c.title }}</div>
                <span v-if="c.isRecurring" class="badge">정기</span>
              </div>
              <div class="course-actions">
                <button 
                  v-if="isEnrolled(getCourseId(c))" 
                  class="enrolled-btn" 
                  disabled
                >
                  이미 추가된 강의입니다
                </button>
                <button 
                  v-else-if="!isVerified(getCourseId(c))" 
                  class="code-btn" 
                  @click="emitJoinCourse(c, idx)"
                >
                  코드 확인
                </button>
                <button 
                  v-else 
                  class="add-btn-course" 
                  @click="addCourseToCalendar(c, idx)"
                >
                  캘린더에 추가
                </button>
              </div>
            </div>
            <div v-if="c.description" class="desc">강의 설명 : {{ c.description }}</div>

            <div v-if="c.schedules && c.schedules.length" class="schedules">
              <template v-if="isRecurringCourse(c)">
                <!-- 정기 강의: 통합된 정보 표시 -->
                <div class="sched recurring-summary">
                  <div class="recurring-info">
                    <div class="recurring-days">
                      <template v-for="day in getUniqueDays(c)" :key="day">
                        <span class="chip">{{ dayOptions[day] }}요일</span>
                      </template>
                    </div>
                    <div class="time">{{ getRecurringTimeRange(c) }}</div>
                  </div>
                  <div class="recurring-dates">
                    <span class="first">시작: {{ getRecurringStartDate(c) }}</span>
                    <span class="until">종료: {{ getRecurringEndDate(c) }}</span>
                  </div>
                </div>
              </template>
              <template v-else>
                <!-- 일회성 강의: 기존 방식 유지 -->
                <div class="sched onetime" v-for="(s, i) in sortedSchedules(c)" :key="i">
                  <span class="when">{{ formatDateTimeRange(s) }}</span>
                </div>
              </template>
            </div>
          </div>
        </div>

          <!-- 페이지네이션 -->
          <div v-if="totalPages > 1" class="pagination">
            <button 
              class="page-btn prev" 
              @click="changePage(currentPage - 1)" 
              :disabled="currentPage === 1"
            >
              이전
            </button>
            
            <span class="page-info">
              {{ currentPage }} / {{ totalPages }} 페이지
            </span>
            
            <button 
              class="page-btn next" 
              @click="changePage(currentPage + 1)" 
              :disabled="currentPage === totalPages"
            >
              다음
            </button>
          </div>
        </div>

        <div class="modal-actions">
          <button class="close-only" @click="$emit('close')">닫기</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'

const props = defineProps({
  isOpen: { type: Boolean, default: false },
  results: { type: Array, default: () => [] },
  verifiedIds: { type: Array, default: () => [] },
  enrolledCourseIds: { type: Array, default: () => [] }
})

const emit = defineEmits(['close', 'open-join'])

// 탭 및 페이지네이션 상태
const activeTab = ref('recurring')
const currentPage = ref(1)
const itemsPerPage = 5

const dayOptions = {
  0: '일', 1: '월', 2: '화', 3: '수', 4: '목', 5: '금', 6: '토'
}

const handleKeydown = (e) => {
  if (e.key === 'Escape') emit('close')
}

const getCourseId = (c) => c.id ?? c.courseId

// 코드 검증 완료 여부 확인
const isVerified = (courseId) => {
  return props.verifiedIds.includes(String(courseId))
}

// 이미 수강신청된 강의인지 확인
const isEnrolled = (courseId) => {
  return props.enrolledCourseIds.includes(String(courseId))
}

const toDateString = (dt) => {
  try { return new Date(dt).toDateString() } catch { return '' }
}

const generateOccurrences = (s) => {
  const dates = []
  if (!s || !s.startDatetime) return dates
  const start = new Date(s.startDatetime)
  if (!s.recurrenceEndDate) {
    dates.push(toDateString(start))
    return dates
  }
  const end = new Date(`${s.recurrenceEndDate}T23:59:59`)
  let cur = new Date(start)
  while (cur <= end) {
    dates.push(toDateString(cur))
    // 주 단위 반복
    cur = new Date(cur)
    cur.setDate(cur.getDate() + 7)
  }
  return dates
}

// 개별 코스를 캘린더에 추가
const addCourseToCalendar = (c, idx) => {
  const payload = []
  const cKey = `${getCourseId(c) || 'c'+idx}`
  
  if (Array.isArray(c.schedules)) {
    c.schedules.forEach((s, i) => {
      const dateStrings = generateOccurrences(s)
      dateStrings.forEach((ds) => {
        payload.push({ dateString: ds, course: { id: `${cKey}:${i}`, title: c.title, checked: true } })
      })
    })
  }
  
  emit('close')
  // 부모에서 수신해 캘린더에 반영
  const evt = new CustomEvent('search-add-to-calendar', { detail: payload })
  window.dispatchEvent(evt)
}
// JoinCourseModal 열기 요청 (부모가 열어줌)
const emitJoinCourse = (c, idx) => {
  const cid = getCourseId(c)
  if (cid == null) return
  const getInstructorId = (course) => course.instructorId ?? course.instructor_id ?? course.instructor?.id ?? null
  emit('open-join', { courseId: cid, title: c.title, instructorId: getInstructorId(c) })
}

// join 검증이 완료되어야만 추가 가능하게 잠금 (부모에서 언락해줄 수도 있음)
const canAdd = false

// 단발성 스케줄을 날짜/시간 순으로 정렬하고 표시 문자열 생성
// CalendarModal 스타일 시간 포맷팅 함수
const formatTime = (timeStr) => {
  if (!timeStr) return ''
  try {
    // HH:MM 또는 HH:MM:SS 형태인지 확인
    if (/^\d{1,2}:\d{2}(:\d{2})?$/.test(timeStr)) {
      const timeParts = timeStr.split(':')
      const hours = parseInt(timeParts[0])
      const minutes = parseInt(timeParts[1])
      const date = new Date()
      date.setHours(hours, minutes, 0, 0)
      if (isNaN(date.getTime())) {
        return timeStr
      }
      return date.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
    }
    return timeStr // 포맷팅 불가시 원본 반환
  } catch (e) {
    return timeStr
  }
}

// 날짜만 표시하는 포맷팅 함수
const formatDateOnly = (dateTimeStr) => {
  if (!dateTimeStr) return ''
  try {
    const date = new Date(dateTimeStr)
    const year = date.getFullYear()
    const month = String(date.getMonth() + 1).padStart(2, '0')
    const day = String(date.getDate()).padStart(2, '0')
    return `${year}.${month}.${day}`
  } catch (e) {
    return dateTimeStr
  }
}

const sortedSchedules = (c) => {
  if (!Array.isArray(c.schedules)) return []
  // 정기 강의와 단발성 강의 모두 날짜 기준으로 정렬
  return [...c.schedules].sort((a, b) => {
    const dateA = new Date(a.startDatetime || '9999-12-31')
    const dateB = new Date(b.startDatetime || '9999-12-31')
    return dateA - dateB
  })
}

const formatDateTimeRange = (s) => {
  try {
    const sd = new Date(s.startDatetime)
    const ed = new Date(s.endDatetime)
    const pad = (n) => String(n).padStart(2, '0')
    const y = sd.getFullYear(), m = pad(sd.getMonth()+1), d = pad(sd.getDate())
    
    // 시간 포맷을 오전/오후 형태로 변경
    const startTimeStr = sd.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
    const endTimeStr = ed.toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit'})
    
    return `${y}.${m}.${d} ${startTimeStr} ~ ${endTimeStr}`
  } catch { return '' }
}

const isRecurringCourse = (c) => {
  // 백엔드 응답 호환: isRecurring 또는 recurring 필드 둘 다 고려
  return !!(c.isRecurring ?? c.recurring)
}

const dayLabel = (dow) => {
  const n = Number(dow)
  if (Number.isNaN(n)) return '-'
  return dayOptions[n] ?? '-'
}

// 날짜 기준 정렬 함수 (정기: 생성일, 일회성: 강의 시작일)
const sortByDate = (courses, isRecurring = false) => {
  return [...courses].sort((a, b) => {
    if (isRecurring) {
      // 정기 강의: 생성일자 기준 최신순
      const dateA = new Date(a.createdAt || a.created_at || 0)
      const dateB = new Date(b.createdAt || b.created_at || 0)
      return dateB - dateA
    } else {
      // 일회성 강의: 강의 시작일 기준 오름차순
      const getFirstStartDate = (course) => {
        if (course.schedules && course.schedules.length > 0) {
          return new Date(course.schedules[0].startDatetime || '9999-12-31')
        }
        return new Date('9999-12-31')
      }
      const dateA = getFirstStartDate(a)
      const dateB = getFirstStartDate(b)
      return dateA - dateB
    }
  })
}

// 정기 강의 목록 (생성일자 순 정렬)
const recurringCourses = computed(() => {
  const recurring = props.results.filter(c => isRecurringCourse(c))
  return sortByDate(recurring, true) // 정기 강의: 생성일 기준
})

// 일회성 강의 목록 (강의 시작일 순 정렬)
const onetimeCourses = computed(() => {
  const onetime = props.results.filter(c => !isRecurringCourse(c))
  return sortByDate(onetime, false) // 일회성 강의: 강의 시작일 기준
})

// 현재 활성 탭의 강의 목록
const currentTabCourses = computed(() => {
  return activeTab.value === 'recurring' ? recurringCourses.value : onetimeCourses.value
})

// 총 페이지 수
const totalPages = computed(() => {
  return Math.ceil(currentTabCourses.value.length / itemsPerPage)
})

// 현재 페이지의 강의 목록
const currentPageCourses = computed(() => {
  const start = (currentPage.value - 1) * itemsPerPage
  const end = start + itemsPerPage
  return currentTabCourses.value.slice(start, end)
})

// 페이지 변경 함수
const changePage = (page) => {
  if (page >= 1 && page <= totalPages.value) {
    currentPage.value = page
  }
}

// 탭 변경 시 페이지 초기화
watch(activeTab, () => {
  currentPage.value = 1
})

// 정기 강의의 시간 범위 가져오기
const getRecurringTimeRange = (course) => {
  if (!course.schedules || course.schedules.length === 0) return ''
  const firstSchedule = course.schedules[0]
  if (firstSchedule.startTime && firstSchedule.endTime) {
    return `${formatTime(firstSchedule.startTime)} ~ ${formatTime(firstSchedule.endTime)}`
  }
  return ''
}

// 정기 강의의 시작 날짜 가져오기
const getRecurringStartDate = (course) => {
  if (!course.schedules || course.schedules.length === 0) return ''
  const earliestSchedule = [...course.schedules].sort((a, b) => {
    const dateA = new Date(a.startDatetime || '9999-12-31')
    const dateB = new Date(b.startDatetime || '9999-12-31')
    return dateA - dateB
  })[0]
  return formatDateOnly(earliestSchedule.startDatetime)
}

// 정기 강의의 종료 날짜 가져오기
const getRecurringEndDate = (course) => {
  if (!course.schedules || course.schedules.length === 0) return ''
  const firstSchedule = course.schedules[0]
  return firstSchedule.recurrenceEndDate ? formatDateOnly(firstSchedule.recurrenceEndDate) : ''
}

// 정기 강의의 고유한 요일들 가져오기 (중복 제거)
const getUniqueDays = (course) => {
  if (!course.schedules || course.schedules.length === 0) return []
  const uniqueDaysSet = new Set()
  course.schedules.forEach(schedule => {
    if (schedule.dayOfWeek !== null && schedule.dayOfWeek !== undefined) {
      uniqueDaysSet.add(Number(schedule.dayOfWeek))
    }
  })
  // 요일 순서대로 정렬 (일요일=0, 월요일=1, ...)
  return Array.from(uniqueDaysSet).sort((a, b) => a - b)
}
</script>

<style scoped>
.modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.65); display:flex; align-items:center; justify-content:center; z-index:1000; }
.result-modal { background: linear-gradient(135deg, rgba(45,45,45,0.96), rgba(35,35,35,0.96)); border:1px solid rgba(255,255,255,0.08); border-radius:14px; width: 640px; height: 640px; max-width: 95vw; outline:none; }
.modal-header { display:flex; align-items:center; justify-content:space-between; padding: 1rem 1.25rem; border-bottom:1px solid rgba(255,255,255,0.08); }
.modal-header h3 { margin:0; color:#fff; font-family:'dongle', sans-serif; font-size:1.6rem; }
.close-btn { background:transparent; border:none; color:#bbb; font-size:1.4rem; cursor:pointer; }
.modal-content { 
  padding: 1rem 1.25rem 1.25rem; 
  height: calc(640px - 80px); /* 모달 높이에서 헤더 높이 제외 */
  overflow-y: auto;
  display: flex;
  flex-direction: column;
}
.empty { color:#9ca3af; font-size:0.95rem; text-align:center; padding:1rem 0; }
.result-list { 
  max-height: 300px; /* 고정된 최대 높이 */
  overflow-y: auto; 
  display:flex; 
  flex-direction:column; 
  gap:0.6rem; 
  padding-right: 10px; 
  flex: 1; /* 남은 공간을 차지 */
}
.course-item { background: rgba(255,255,255,0.03); border:1px solid rgba(255,255,255,0.06); border-radius:10px; padding:0.8rem; }
.course-header { display:flex; align-items:center; justify-content:space-between; gap:1rem; margin-bottom:0.5rem; }
.title-section { display:flex; align-items:center; gap:0.5rem; flex:1; }
.title { font-family:'dongle', sans-serif; font-size:1.3rem; color:#e5e7eb; margin:0; }
.course-actions { flex-shrink:0; }
.code-btn, .add-btn-course, .enrolled-btn { 
  background: rgba(124,58,237,0.15); 
  color:#c4b5fd; 
  border:1px solid rgba(124,58,237,0.35); 
  border-radius:8px; 
  padding:0.35rem 0.6rem; 
  cursor:pointer; 
  font-size:0.9rem;
  transition: all 0.2s ease;
}
.add-btn-course { 
  background: linear-gradient(135deg, #7c3aed, #6b21a8); 
  color:#fff; 
  border-color: rgba(255,255,255,0.12); 
}
.enrolled-btn {
  background: rgba(64,64,64,0.6);
  color: #9ca3af;
  border-color: rgba(255,255,255,0.08);
  cursor: not-allowed;
  opacity: 0.7;
}
.code-btn:hover, .add-btn-course:hover { transform: translateY(-1px); }
.badge { background: rgba(124,58,237,0.2); color:#c4b5fd; border:1px solid rgba(124,58,237,0.35); padding:0.05rem 0.4rem; border-radius:6px; font-size:0.8rem; }
.desc { 
  color:#cbd5e1; 
  margin-top:0.2rem; 
  word-break: break-all;
  white-space: pre-wrap;
  max-width: 40ch;
  line-height: 1.4;
}
.schedules { display:flex; flex-direction:column; gap:0.25rem; margin-top:0.35rem; }
.sched { display:flex; gap:0.45rem; flex-wrap:wrap; align-items:center; color:#d1d5db; font-size:0.95rem; }
.sched.onetime { gap:0.25rem; }
.sched.recurring-summary { 
  flex-direction: column; 
  align-items: flex-start; 
  gap: 0.5rem; 
}
.recurring-info {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
}
.recurring-days { 
  display:flex; 
  gap:0.3rem; 
  flex-wrap:wrap; 
}
.recurring-dates {
  display: flex;
  gap: 1rem;
  flex-wrap: wrap;
}
.when { color:#e5e7eb; }
.chip { background: rgba(255,255,255,0.06); border:1px solid rgba(255,255,255,0.12); color:#e5e7eb; padding:0.05rem 0.4rem; border-radius:999px; font-size:0.8rem; }
.time { color:#e5e7eb; }
.first, .until { color:#9ca3af; }
.modal-actions { 
  display:flex; 
  justify-content:flex-end; 
  margin-top: auto; /* 하단에 고정 */
  padding-top: 1rem;
  border-top: 1px solid rgba(255,255,255,0.08);
  flex-shrink: 0; /* 액션 버튼이 압축되지 않도록 */
}
.add-btn { background: linear-gradient(135deg, #7c3aed, #6b21a8); color:#fff; border:1px solid rgba(255,255,255,0.12); border-radius:8px; padding:0.5rem 0.9rem; cursor:pointer; margin-right:0.4rem; }
.close-only { background: rgba(255,255,255,0.06); border:1px solid rgba(255,255,255,0.12); color:#e5e7eb; border-radius:8px; padding:0.5rem 0.9rem; cursor:pointer; }

/* 탭 메뉴 스타일 */
.content-wrapper { 
  display: flex; 
  flex-direction: column; 
  gap: 1rem; 
  flex: 1; /* 남은 공간을 모두 차지 */
  overflow: hidden; /* 내용물이 넘치지 않도록 */
}
.tab-menu { 
  display: flex; 
  border-bottom: 1px solid rgba(255,255,255,0.12); 
  margin-bottom: 0.5rem; 
  flex-shrink: 0; /* 탭이 압축되지 않도록 */
}
.tab-btn { 
  background: transparent; 
  border: none; 
  color: #9ca3af; 
  padding: 0.75rem 1rem; 
  cursor: pointer; 
  transition: all 0.2s ease;
  border-bottom: 2px solid transparent;
  font-size: 0.95rem;
}
.tab-btn:hover { color: #e5e7eb; }
.tab-btn.active { 
  color: #c4b5fd; 
  border-bottom-color: #7c3aed; 
  background: rgba(124,58,237,0.1); 
}

/* 페이지네이션 스타일 */
.pagination { 
  display: flex; 
  align-items: center; 
  justify-content: center; 
  gap: 1rem; 
  margin-top: 1rem; 
  padding: 1rem 0; 
  border-top: 1px solid rgba(255,255,255,0.08); 
  flex-shrink: 0; /* 페이지네이션이 압축되지 않도록 */
}
.page-btn { 
  background: rgba(124,58,237,0.15); 
  color: #c4b5fd; 
  border: 1px solid rgba(124,58,237,0.35); 
  border-radius: 6px; 
  padding: 0.4rem 0.8rem; 
  cursor: pointer; 
  font-size: 0.9rem;
  transition: all 0.2s ease;
}
.page-btn:hover:not(:disabled) { 
  background: rgba(124,58,237,0.25); 
  transform: translateY(-1px); 
}
.page-btn:disabled { 
  opacity: 0.5; 
  cursor: not-allowed; 
  transform: none; 
}
.page-info { 
  color: #e5e7eb; 
  font-size: 0.9rem; 
  font-weight: 500; 
}
/* 스크롤바 스타일링 */
.result-list::-webkit-scrollbar {
  width: 8px;
}

.result-list::-webkit-scrollbar-track {
  background: #2a2a2a;
  border-radius: 4px;
}

.result-list::-webkit-scrollbar-thumb {
  background: #555;
  border-radius: 4px;
}

.result-list::-webkit-scrollbar-thumb:hover {
  background: #777;
}

@media (max-width: 640px) { .result-modal { width:95vw; } }
</style>


