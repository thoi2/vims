<script setup>
import { ref, computed, onMounted } from 'vue'
import { useAuthStore } from '@/stores/auth.js'
import NavigationBar from '../../components/main/NavigationBar.vue'
import CalendarModal from '@/components/calendar/CalendarModal.vue'
import SearchResultModal from '@/components/calendar/SearchResultModal.vue'
import JoinCourseModal from '@/components/calendar/JoinCourseModal.vue'

// Reactive data
const currentDate = ref(new Date())
const selectedDate = ref(new Date())
// 참석 여부(점 표시)와 별도로 날짜별 수업/체크 상태를 저장
// 구조: { [dateString]: { courses: Array<{id,title,checked}> } }
const dayCoursesMap = ref({})


// 달력 데이터
const calendarDays = ref([])

// 현재 월의 달력 생성
const generateCalendar = () => {
  const year = currentDate.value.getFullYear()
  const month = currentDate.value.getMonth()
  
  const firstDay = new Date(year, month, 1)
  const lastDay = new Date(year, month + 1, 0)
  const startDate = new Date(firstDay)
  startDate.setDate(startDate.getDate() - firstDay.getDay())

  const days = []
  
  for (let i = 0; i < 42; i++) {
    const date = new Date(startDate)
    date.setDate(date.getDate() + i)
    
    const dateString = date.toDateString()
    const courseInfo = dayCoursesMap.value[dateString]

    days.push({
      date: new Date(date),
      isCurrentMonth: date.getMonth() === month,
      isToday: date.toDateString() === new Date().toDateString(),
      isSelected: date.toDateString() === selectedDate.value.toDateString(),
      hasAttendance: !!(courseInfo && courseInfo.courses && courseInfo.courses.some(c => c.checked)),
      // 셀에는 체크된 코스만 표시
      courses: courseInfo && Array.isArray(courseInfo.courses)
        ? courseInfo.courses.filter(c => c.checked)
        : []

    })
  }
  
  calendarDays.value = days
}

// 날짜 선택
const selectDate = (day) => {
  selectedDate.value = day.date
  generateCalendar()
  // 날짜 클릭 시 해당 날짜 모달 오픈
  isCalendarModalOpen.value = true

}

// 이전 월
const previousMonth = () => {
  currentDate.value.setMonth(currentDate.value.getMonth() - 1)
  generateCalendar()
}

// 다음 월
const nextMonth = () => {
  currentDate.value.setMonth(currentDate.value.getMonth() + 1)
  generateCalendar()
}

// 불필요한 함수 제거 (캘린더 기능으로 변경됨)

// 월 이름 가져오기
const getMonthName = (date) => {
  return date.toLocaleDateString('ko-KR', { month: 'long' })
}

// 요일 이름
const weekDays = ['일', '월', '화', '수', '목', '금', '토']

// 캘린더 모달
const isCalendarModalOpen = ref(false)
const openCalendarModal = () => {
  isCalendarModalOpen.value = true
}
const closeCalendarModal = () => {
  isCalendarModalOpen.value = false
}

// 검색 결과에서 선택된 코스를 캘린더에 추가
const handleAddFromSearch = (e) => {
  const payload = Array.isArray(e.detail) ? e.detail : []
  payload.forEach(({ dateString, course }) => {
    if (!dayCoursesMap.value[dateString]) {
      dayCoursesMap.value[dateString] = { courses: [] }
    }
    const list = dayCoursesMap.value[dateString].courses
    const exists = list.some(c => c.title === course.title)
    if (!exists) {
      list.push({ id: course.id, title: course.title, checked: true })
    }
  })
  generateCalendar()
}


onMounted(() => {
  // 내 수강 코스 로딩 후 달력 구성
  (async () => {
    await loadEnrolledCourses()
    populateDayCoursesFromEnrolled()
    generateCalendar()
  })()
  window.addEventListener('search-add-to-calendar', handleAddFromSearch)
})

// 강사명 검색
const instructorKeyword = ref('')
const authStore = useAuthStore()
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')
const API_PREFIX = import.meta.env.VITE_API_PREFIX || '/api'
const apiUrl = (path) => `${API_BASE_URL}${API_PREFIX}${path}`

// 내가 수강 중인 코스 불러오기 → 달력 반영
const enrolledCourses = ref([])
const loadEnrolledCourses = async () => {
  try {
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    const res = await fetch(apiUrl('/course/me/enrolled'), {
      headers: { 'Authorization': accessToken ? `Bearer ${accessToken}` : undefined },
      credentials: 'include'
    })
    if (!res.ok) return
    const data = await res.json()
    enrolledCourses.value = Array.isArray(data) ? data : []
  } catch (e) {
    console.error('내 수강 코스 조회 실패', e)
  }
}

// 수강중인 강의 ID 목록 (computed)
const enrolledCourseIds = computed(() => {
  return enrolledCourses.value.map(course => String(course.id || course.courseId))
})

const addCourseToMap = (dateString, title) => {
  if (!dayCoursesMap.value[dateString]) {
    dayCoursesMap.value[dateString] = { courses: [] }
  }
  const list = dayCoursesMap.value[dateString].courses
  if (!list.some(c => c.title === title)) {
    list.push({ id: `${title}:${dateString}`, title, checked: true })
  }
}

const populateDayCoursesFromEnrolled = () => {
  for (const c of enrolledCourses.value) {
    if (!Array.isArray(c.schedules)) continue
    for (const s of c.schedules) {
      if (!s || !s.startDatetime) continue
      const d = new Date(s.startDatetime)
      const dateString = d.toDateString()
      addCourseToMap(dateString, c.title)
    }
  }
}
const searchCoursesByInstructor = async () => {
  const keyword = instructorKeyword.value.trim()
  if (!keyword) return
  try {
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    let url = apiUrl(`/course/search/by-username?q=${encodeURIComponent(keyword)}`)
    let res = await fetch(url, {
      headers: {
        'Authorization': accessToken ? `Bearer ${accessToken}` : undefined
      },
      credentials: 'include'
    })
    if (!res.ok) return
    const list = await res.json()
    searchResults.value = Array.isArray(list) ? list : []
    isSearchModalOpen.value = true
  } catch (e) {
    console.error('검색 실패', e)
  }
}

const isSearchModalOpen = ref(false)
const searchResults = ref([])
const closeSearchModal = () => { isSearchModalOpen.value = false }

// 참여 코드 모달 상태
const isJoinModalOpen = ref(false)
const joinCourseId = ref('')
const joinCourseTitle = ref('')
const joinInstructorId = ref('')
// 참여 코드 검증 통과한 코스 목록
const verifiedCourseIds = ref([])
const addVerified = (cid) => {
  const idStr = String(cid)
  if (!verifiedCourseIds.value.includes(idStr)) verifiedCourseIds.value.push(idStr)
}
const openJoinModal = (courseId, title, instructorId = null) => {
  joinCourseId.value = courseId
  joinCourseTitle.value = title
  joinInstructorId.value = instructorId
  isJoinModalOpen.value = true
}
const closeJoinModal = () => { isJoinModalOpen.value = false }

// 코스 참여 성공 후 캘린더 즉시 업데이트
const handleJoinSuccess = async () => {
  addVerified(joinCourseId.value)
  closeJoinModal()
  
  // 수강 코스 다시 불러와서 캘린더 업데이트
  await loadEnrolledCourses()
  populateDayCoursesFromEnrolled()
  generateCalendar()
}

// CalendarModal에서 개별 코스 추가 처리
const handleCourseAdded = ({ dateString, course }) => {
  if (!dayCoursesMap.value[dateString]) {
    dayCoursesMap.value[dateString] = { courses: [] }
  }
  const list = dayCoursesMap.value[dateString].courses
  const exists = list.some(c => c.title === course.title)
  if (!exists) {
    list.push(course)
  }
  generateCalendar()
}

// CalendarModal에서 수강 취소 처리
const handleCourseWithdrawn = async ({ courseId, courseTitle, dateString }) => {
  // 캘린더에서 해당 코스 제거
  if (dayCoursesMap.value[dateString]) {
    const list = dayCoursesMap.value[dateString].courses
    const index = list.findIndex(c => c.title === courseTitle)
    if (index !== -1) {
      list.splice(index, 1)
    }
    // 해당 날짜에 코스가 없으면 전체 객체 삭제
    if (list.length === 0) {
      delete dayCoursesMap.value[dateString]
    }
  }
  
  // 수강 중인 코스 목록 다시 불러오기
  await loadEnrolledCourses()
  populateDayCoursesFromEnrolled()
  generateCalendar()
}
</script>

<template>
  <div class="attendance-page">
    <NavigationBar />
    
    <div class="attendance-container">
      <div class="calendar-card">
        <div class="calendar-header">
          <h3>시간표 관리</h3>
          <div class="month-navigation">
            <button @click="previousMonth" class="nav-btn">‹</button>
            <span class="current-month">{{ getMonthName(currentDate) }} {{ currentDate.getFullYear() }}</span>
            <button @click="nextMonth" class="nav-btn">›</button>
          </div>
        </div>
<!-- 강사명 검색 -->
<div class="search-bar">
  <input 
    v-model="instructorKeyword"
    type="text" 
    placeholder="강사명으로 코스 검색"
    @keydown.enter="searchCoursesByInstructor"
  />
  <button class="search-btn" @click="searchCoursesByInstructor">
    <i class="fa-solid fa-magnifying-glass"></i>
    검색
  </button>
</div>
        
        <div class="calendar">
          <div class="weekdays">
            <div v-for="day in weekDays" :key="day" class="weekday">{{ day }}</div>
          </div>
          
          <div class="days">
            <div 
              v-for="day in calendarDays" 
              :key="day.date.toDateString()"
              :class="[
                'day',
                { 'other-month': !day.isCurrentMonth },
                { 'today': day.isToday },
                { 'selected': day.isSelected },
                { 'has-courses': day.hasAttendance }
              ]"
              @click="selectDate(day)"
            >
              <div class="day-head">
                <span class="day-number">{{ day.date.getDate() }}</span>
                <div v-if="day.hasAttendance" class="course-mark">✓</div>
              </div>

              <div class="course-list" v-if="day.courses && day.courses.length">
                <div class="course-pill checked" v-for="c in day.courses" :key="c.id" :title="c.title">
                  {{ c.title }}
                </div>
              </div>

            </div>
          </div>
        </div>


        <!-- 캘린더 모달 -->
        <CalendarModal
            :isOpen="isCalendarModalOpen"
            :date="selectedDate"
            :verifiedIds="verifiedCourseIds"
            :enrolledCourseIds="enrolledCourseIds"
            @close="closeCalendarModal"
            @course-added="handleCourseAdded"
            @course-withdrawn="handleCourseWithdrawn"
            @open-join="({ courseId, title, instructorId }) => { openJoinModal(courseId, title, instructorId) }"
        />

        <SearchResultModal
          :isOpen="isSearchModalOpen"
          :results="searchResults"
          @close="closeSearchModal"
          @open-join="({ courseId, title, instructorId }) => { openJoinModal(courseId, title, instructorId) }"
          :verifiedIds="verifiedCourseIds"
          :enrolledCourseIds="enrolledCourseIds"
        />

        <JoinCourseModal
          :isOpen="isJoinModalOpen"
          :courseId="joinCourseId"
          :courseTitle="joinCourseTitle"
          :instructorId="joinInstructorId"
          @close="closeJoinModal"
          @joined="handleJoinSuccess"
        />

      </div>
    </div>
  </div>
</template>

<style scoped>
.attendance-page {
  background-color: #151515;
  color: #e5e7eb;
  min-height: 100vh;
  width: 100%;
  overflow-x: hidden;
}

.attendance-container {
  display: flex;
  justify-content: center;
  align-items: flex-start;
  min-height: calc(100vh - 80px);
  padding: 2rem;
}

.calendar-card {
  background: #1b1b1b;
  border-radius: 16px;
  padding: 1.5rem 1.25rem;
  width: 100%;
  max-width: 800px;
  box-shadow: 0 10px 24px rgba(0, 0, 0, 0.6);
  border: 1px solid rgba(255, 255, 255, 0.06);

}

.calendar-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 2rem;
}

.calendar-header h3 {
  font-family: 'dongle', sans-serif;
  font-size: 2rem;
  margin: 0;
  color: #f5f5f5;
}

.month-navigation {
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.nav-btn {
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.12);
  color: #d1d5db;
  font-size: 1.1rem;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s ease;
}

.nav-btn:hover {
  background: rgba(255, 255, 255, 0.06);
  color: #ffffff;
}

.current-month {
  font-family: 'dongle', sans-serif;
  font-size: 1.6rem;
  color: #f3f4f6;
  min-width: 150px;
  text-align: center;
}

.calendar {
  margin-bottom: 1.25rem;
}

.search-bar {
  display: flex;
  gap: 0.5rem;
  margin: 0.25rem 0 0.75rem;
}
.search-bar input {
  flex: 1;
  border-radius: 8px;
  border: 1px solid rgba(255,255,255,0.12);
  background: rgba(26,26,26,0.8);
  color: #e5e7eb;
  padding: 0.5rem 0.7rem;
}
.search-btn {
  background: rgba(255,255,255,0.06);
  border: 1px solid rgba(255,255,255,0.12);
  color: #d1d5db;
  border-radius: 8px;
  padding: 0.45rem 0.8rem;
  cursor: pointer;
}
.weekdays {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 0.25rem;
  margin: 0 0 0.5rem 0;
  padding-bottom: 0.5rem;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);

}

.weekday {
  text-align: center;
  font-weight: 600;
  color: #a3a3a3;
  font-family: 'dongle', sans-serif;
  font-size: 0.95rem;
  padding: 0.25rem 0;

}

.days {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 0.5rem;
}

.day {
  aspect-ratio: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: flex-start;
  padding: 8px;
  border-radius: 10px;
  cursor: pointer;
  position: relative;
  font-family: 'dongle', sans-serif;
  font-size: 1rem;
  transition: all 0.15s ease;
  background: transparent;
  color: #d4d4d4;
  overflow: hidden;
  box-sizing: border-box;
}

.day .day-head {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.day .day-number { font-weight: 700; }


.day:hover {
  background: rgba(255, 255, 255, 0.04);
}

.day.other-month {
  color: #555;
  opacity: 0.6;
}

.day.today {
  background: #2e2e2e; /* 오늘 날짜 셀 전체를 회색으로 */
  border: 1px solid rgba(255, 255, 255, 0.14);
  color: #ffffff;
}

/* 선택된 날짜의 원형 하이라이트 (오늘 제외) */
.day.selected:not(.today)::after {
  content: '';
  position: absolute;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  left: 50%;
  top: 50%;
  transform: translate(-50%, -50%);
  z-index: -1;
}

.day.selected:not(.today)::after {
  background: #4a4a4a; /* 선택된 날짜는 더 진한 회색 */
}


.day.selected {
  color: #ffffff;
  font-weight: 700;
}


.course-mark {
  position: absolute;
  bottom: 6px;
  right: 8px;
  width: 4px;
  height: 4px;
  background: #7c3aed; /* 보라색 포인트 */
  border-radius: 50%;
  font-size: 0; /* 내부 텍스트 숨김 */

}

.course-list {
  margin-top: 6px;
  display: block;
  width: 100%;
  flex: 1;
  overflow: hidden;
}
.course-pill {
  display: block;
  max-width: 100%;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  border-radius: 6px;
  padding: 2px 6px;
  margin-bottom: 4px;
  font-size: 0.8rem;
  line-height: 1.2;
}
.course-pill.checked { color: #66bb6a; }
.course-pill.unchecked { color: #ff6b6b; }

/* 하단 컨트롤 제거 (모달 사용) */


.selected-date-info p {
  margin: 0.25rem 0;
  font-family: 'dongle', sans-serif;
  font-size: 1rem;
  color: #d1d5db;

}

/* 출석 관련 스타일 제거됨 - 캘린더 기능으로 변경 */

/* 반응형 디자인 */
@media (max-width: 768px) {
  .attendance-container {
    padding: 1rem;
  }
  
  .calendar-card {
    padding: 1.5rem;
  }
  
  .calendar-header {
    flex-direction: column;
    gap: 1rem;
    text-align: center;
  }
  
  /* 출석 관련 스타일 제거 */
  
  .day {
    font-size: 1rem;
  }
  
  .weekday {
    font-size: 1rem;
  }
}
</style>