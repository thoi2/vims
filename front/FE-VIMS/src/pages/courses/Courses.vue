<script setup>
import { ref, onMounted, watch, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth.js'
import NavigationBar from '@/components/main/NavigationBar.vue'

const router = useRouter()
const authStore = useAuthStore()
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL

const isAuthenticated = ref(false)
const loading = ref(false)
const title = ref('')
const description = ref('')
const createdCourse = ref(null)
// 탭: one(1회성) | recurring(주기)
const activeTab = ref('one')
const isRecurring = ref(false) // legacy flag, normalize에서 activeTab으로 대체
const schedules = ref([])
// 간편 생성 UI 상태
const weekStartDate = ref('')
const selectedDays = ref([]) // ['0'..'6'] 문자열 배열로 관리
const commonStartTime = ref('')
const commonEndTime = ref('')
const recurrenceEndDateUnified = ref('')

// 내가 만든 코스 목록 상태
const myCourses = ref([])
const myCoursesLoading = ref(false)
const deletingCourseId = ref(null) // 삭제 중인 코스 ID

// 페이지네이션 상태
const currentPage = ref(1)
const itemsPerPage = 8

// 날짜 포맷팅 유틸리티
const formatDisplayDate = (dateTimeStr) => {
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

// 요일 계산 유틸리티
const getDayOfWeekFromDate = (dateTimeStr) => {
  if (!dateTimeStr) return null
  try {
    const date = new Date(dateTimeStr)
    return date.getDay()
  } catch (e) {
    return null
  }
}

// 시간 포맷팅 유틸리티
const formatTimeFromDateTime = (dateTimeStr) => {
  if (!dateTimeStr) return ''
  try {
    const date = new Date(dateTimeStr)
    const hours = String(date.getHours()).padStart(2, '0')
    const minutes = String(date.getMinutes()).padStart(2, '0')
    return `${hours}:${minutes}`
  } catch (e) {
    return ''
  }
}

// 요일 표시 유틸리티
const getDisplayDayOfWeek = (schedule) => {
  // 먼저 dayOfWeek 필드 확인 (숫자나 문자열일 수 있음)
  if (schedule.dayOfWeek !== null && schedule.dayOfWeek !== undefined) {
    const dayNum = Number(schedule.dayOfWeek)
    if (!isNaN(dayNum) && dayOptions[dayNum]) {
      return dayOptions[dayNum]
    }
  }
  
  // dayOfWeek가 없거나 유효하지 않으면 startDatetime에서 계산
  if (schedule.startDatetime) {
    const calculatedDay = getDayOfWeekFromDate(schedule.startDatetime)
    if (calculatedDay !== null && dayOptions[calculatedDay]) {
      return dayOptions[calculatedDay]
    }
  }
  
  return '-'
}

// 코스의 스케줄을 날짜순으로 정렬하는 함수
const sortCourseSchedules = (course) => {
  if (!course.schedules || !course.schedules.length) return course
  
  const sortedSchedules = [...course.schedules].sort((a, b) => {
    const dateA = new Date(a.startDatetime || '9999-12-31')
    const dateB = new Date(b.startDatetime || '9999-12-31')
    return dateA - dateB
  })
  
  return { ...course, schedules: sortedSchedules }
}

const loadMyCourses = async () => {
  try {
    myCoursesLoading.value = true
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    if (!accessToken) return
    let res = await fetch(`${API_BASE_URL}/api/course/me`, {
      method: 'GET',
      headers: { 'Authorization': `Bearer ${accessToken}` },
      credentials: 'include'
    })
    if (!res.ok) throw new Error('코스 목록을 불러오지 못했습니다.')
    const coursesData = await res.json()
    // 각 코스의 스케줄을 날짜순으로 정렬
    myCourses.value = coursesData.map(course => sortCourseSchedules(course))
    // 코스 목록 변경 시 첫 페이지로 이동
    currentPage.value = 1
  } catch (e) {
    console.error('내 코스 목록 조회 오류:', e)
  } finally {
    myCoursesLoading.value = false
  }
}

// 코스 삭제
const deleteCourse = async (courseId, courseTitle) => {
  if (!confirm(`"${courseTitle}" 코스를 완전히 삭제하시겠습니까?\n\n ***** 주의사항 ****** \n• 이 작업은 되돌릴 수 없습니다\n• 해당 코스에 등록된 모든 수강생 정보도 함께 삭제됩니다\n• 코스의 모든 스케줄 정보도 함께 삭제됩니다`)) {
    return
  }

  try {
    deletingCourseId.value = courseId
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    
    if (!accessToken) {
      await authStore.logout()
      router.push('/')
      return
    }
    
    const res = await fetch(`${API_BASE_URL}/api/course/delete/${courseId}`, {
      method: 'DELETE',
      headers: {
        'Authorization': `Bearer ${accessToken}`
      },
      credentials: 'include'
    })
    
    if (!res.ok) {
      const text = await res.text().catch(() => '')
      if (res.status === 404) {
        throw new Error('존재하지 않는 코스입니다.')
      } else if (res.status === 403) {
        throw new Error('해당 코스를 삭제할 권한이 없습니다.')
      } else if (res.status === 500) {
        throw new Error('서버 오류로 인해 코스 삭제에 실패했습니다.\n잠시 후 다시 시도해주세요.')
      } else {
        throw new Error(text || `코스 삭제 실패 [${res.status}]`)
      }
    }
    
    // 성공시 목록에서 제거
    myCourses.value = myCourses.value.filter(c => (c.id || c.courseId) !== courseId)
    
    // 현재 페이지에 코스가 없으면 이전 페이지로 이동
    const totalPages = Math.ceil(myCourses.value.length / itemsPerPage)
    if (currentPage.value > totalPages && totalPages > 0) {
      currentPage.value = totalPages
    }
    
    alert('코스가 성공적으로 삭제되었습니다.')
    
  } catch (e) {
    console.error('코스 삭제 실패:', e)
    alert(e.message || '코스 삭제에 실패했습니다.')
  } finally {
    deletingCourseId.value = null
  }
}

// 코드 옵션
const generateCode = ref(true) // 자동 생성 여부
const manualCode = ref('') // 직접 입력 시 사용

const validate = () => {
  // 공백만으로 30자를 채운 경우를 먼저 체크
  if (title.value.length === 30 && title.value.trim() === '') {
    alert('코스 제목은 공백만으로 이루어질 수 없습니다.')
    return false
  }
  
  if (!title.value.trim()) {
    alert('코스 제목을 입력해주세요.')
    return false
  }
  
  if (activeTab.value === 'one') {
    if (!oneDate.value || !oneStartTime.value || !oneEndTime.value) {
      alert('1회성 강의의 날짜/시간을 모두 입력해주세요.')
      return false
    }
  } else if (activeTab.value === 'recurring') {
    // 간편 생성 값을 schedules에 반영
    buildSchedulesFromPattern()
    if (!schedules.value.length) {
      alert('요일과 시간/기간을 선택해 스케줄을 생성해주세요.')
      return false
    }
    if (!weekStartDate.value || !recurrenceEndDateUnified.value || !commonStartTime.value || !commonEndTime.value || selectedDays.value.length === 0) {
      alert('정기 강의 간편 생성 필드를 모두 입력해주세요.')
      return false
    }
  }
  return true
}

const handleCreateCourse = async () => {
  if (!validate()) return
  try {
    loading.value = true
    // 토큰 확보
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
    if (!accessToken) {
      await authStore.logout()
      router.push('/')
      return
    }

    const payload = normalizePayload()
    if (payload.isRecurring && (!payload.schedules || payload.schedules.length === 0)) {
      alert('정기 강의 스케줄이 비어 있습니다. 스케줄을 먼저 생성해주세요.')
      loading.value = false
      return
    }
    // 생성 전 시간 겹침 검사
    const conflict = hasConflictWithMyCourses(payload)
    if (conflict) {
      alert(`"${conflict.title}" 코스와 시간이 겹칩니다.\n 다른 시간으로 다시 시도해주세요.`)
      loading.value = false
      return
    }
    console.log('[Courses] create payload', payload)
    let res = await fetch(`${API_BASE_URL}/api/course/create`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${accessToken}`
      },
      credentials: 'include',
      body: JSON.stringify(payload)
    })
    

    if (!res.ok) {
      const text = await res.text()
      throw new Error(text || `코스 생성에 실패했습니다. [${res.status}]`)
    }

    const data = await res.json()
    createdCourse.value = data
    title.value = ''
    description.value = ''
    isRecurring.value = false
    activeTab.value = 'one'
    schedules.value = []
    weekStartDate.value = ''
    selectedDays.value = []
    commonStartTime.value = ''
    commonEndTime.value = ''
    recurrenceEndDateUnified.value = ''
    oneDate.value = ''
    oneStartTime.value = ''
    oneEndTime.value = ''
    generateCode.value = true
    manualCode.value = ''
    alert('코스가 생성되었습니다.')
    // 생성 후 목록 갱신
    loadMyCourses()
  } catch (err) {
    console.error('코스 생성 오류:', err)
    alert(err.message || '서버 오류가 발생했습니다.')
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  const ok = await authStore.checkAuth(true, router)
  isAuthenticated.value = ok
  if (ok) {
    loadMyCourses()
  }
})

const dayOptions = {
  0: '일요일',
  1: '월요일',
  2: '화요일',
  3: '수요일',
  4: '목요일',
  5: '금요일',
  6: '토요일',
}

// 1회성 강의 필드
const oneDate = ref('') // YYYY-MM-DD
const oneStartTime = ref('') // HH:mm
const oneEndTime = ref('') // HH:mm





const toTimeWithSeconds = (time) => {
  if (!time) return ''
  return time.length === 5 ? `${time}:00` : time
}

const toDateTimeWithSeconds = (dt) => {
  if (!dt) return ''
  // input datetime-local returns 'YYYY-MM-DDTHH:mm'
  return dt.length === 16 ? `${dt}:00` : dt
}

const normalizePayload = () => {
  const payload = {
    title: title.value,
    description: description.value,
    code: generateCode.value ? '' : (manualCode.value || ''),
    isRecurring: activeTab.value === 'recurring',
    schedules: []
  }
  if (activeTab.value === 'recurring') {
    payload.schedules = schedules.value.map((s) => ({
      startDatetime: toDateTimeWithSeconds(s.startDatetime),
      endDatetime: toDateTimeWithSeconds(s.endDatetime),
      dayOfWeek: typeof s.dayOfWeek === 'string' ? Number(s.dayOfWeek) : s.dayOfWeek,
      startTime: toTimeWithSeconds(s.startTime),
      endTime: toTimeWithSeconds(s.endTime),
      recurrenceEndDate: s.recurrenceEndDate,
    }))
  } else {
    // 1회성
    const sd = oneDate.value ? `${oneDate.value}T${toTimeWithSeconds(oneStartTime.value)}` : ''
    const ed = oneDate.value ? `${oneDate.value}T${toTimeWithSeconds(oneEndTime.value)}` : ''
    payload.schedules = [{
      startDatetime: sd,
      endDatetime: ed,
      dayOfWeek: null,
      startTime: null,
      endTime: null,
      recurrenceEndDate: null,
    }]
  }
  return payload
}

// ===== 시간 겹침(충돌) 검사 유틸 =====
const toMinutesFromTime = (timeStr) => {
  if (!timeStr) return null
  const m = timeStr.match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?$/)
  if (!m) return null
  const h = Number(m[1])
  const min = Number(m[2])
  return h * 60 + min
}

const timeRangesOverlapHHMM = (startA, endA, startB, endB) => {
  const a1 = toMinutesFromTime(startA)
  const a2 = toMinutesFromTime(endA)
  const b1 = toMinutesFromTime(startB)
  const b2 = toMinutesFromTime(endB)
  if ([a1, a2, b1, b2].some(v => v === null)) return false
  return a1 < b2 && a2 > b1
}

const rangesOverlapDateTime = (startA, endA, startB, endB) => {
  if (!startA || !endA || !startB || !endB) return false
  try {
    const sA = new Date(startA)
    const eA = new Date(endA)
    const sB = new Date(startB)
    const eB = new Date(endB)
    if (isNaN(sA) || isNaN(eA) || isNaN(sB) || isNaN(eB)) return false
    return sA < eB && eA > sB
  } catch {
    return false
  }
}

const getDateOnly = (iso) => {
  if (!iso) return null
  const d = new Date(iso)
  if (isNaN(d)) return null
  d.setHours(0, 0, 0, 0)
  return d
}

const isDateInRange = (target, startDate, endDateNullable) => {
  if (!target || !startDate) return false
  const t = getDateOnly(target)
  const s = getDateOnly(startDate)
  if (!t || !s) return false
  const e = endDateNullable ? getDateOnly(endDateNullable) : null
  if (e) return t >= s && t <= e
  return t >= s
}

// 내 코스와 새 코스(페이로드)의 시간 겹침 여부 검사
const hasConflictWithMyCourses = (payload) => {
  if (!Array.isArray(myCourses.value) || !payload || !Array.isArray(payload.schedules)) return null

  const checkOneConflict = (newS, oldS, oldCourseTitle) => {
    const oldHasDateTimes = !!(oldS?.startDatetime && oldS?.endDatetime)
    const newHasDateTimes = !!(newS?.startDatetime && newS?.endDatetime)

    // 1) 1회성 vs 1회성
    if (newHasDateTimes && oldHasDateTimes) {
      if (rangesOverlapDateTime(newS.startDatetime, newS.endDatetime, oldS.startDatetime, oldS.endDatetime)) {
        return { title: oldCourseTitle, type: 'one-time vs one-time' }
      }
      return null
    }

    // 2) 1회성(신규) vs 주기적(기존)
    if (newHasDateTimes && !oldHasDateTimes) {
      const targetDow = getDayOfWeekFromDate(newS.startDatetime)
      if (Number(oldS.dayOfWeek) !== Number(targetDow)) return null
      if (!isDateInRange(newS.startDatetime, oldS.startDatetime, oldS.recurrenceEndDate)) return null
      const ns = newS.startTime || formatTimeFromDateTime(newS.startDatetime)
      const ne = newS.endTime || formatTimeFromDateTime(newS.endDatetime)
      if (timeRangesOverlapHHMM(ns, ne, oldS.startTime, oldS.endTime)) {
        return { title: oldCourseTitle, type: 'one-time vs recurring' }
      }
      return null
    }

    // 3) 주기적(신규) vs 1회성(기존)
    if (!newHasDateTimes && oldHasDateTimes) {
      const targetDow = getDayOfWeekFromDate(oldS.startDatetime)
      if (Number(newS.dayOfWeek) !== Number(targetDow)) return null
      if (!isDateInRange(oldS.startDatetime, newS.startDatetime, newS.recurrenceEndDate)) return null
      const os = oldS.startTime || formatTimeFromDateTime(oldS.startDatetime)
      const oe = oldS.endTime || formatTimeFromDateTime(oldS.endDatetime)
      if (timeRangesOverlapHHMM(newS.startTime, newS.endTime, os, oe)) {
        return { title: oldCourseTitle, type: 'recurring vs one-time' }
      }
      return null
    }

    // 4) 주기적 vs 주기적
    if (!newHasDateTimes && !oldHasDateTimes) {
      if (Number(newS.dayOfWeek) !== Number(oldS.dayOfWeek)) return null
      const overlapDateRange = isDateInRange(newS.startDatetime, oldS.startDatetime, oldS.recurrenceEndDate) ||
                               isDateInRange(oldS.startDatetime, newS.startDatetime, newS.recurrenceEndDate)
      if (!overlapDateRange) return null
      if (timeRangesOverlapHHMM(newS.startTime, newS.endTime, oldS.startTime, oldS.endTime)) {
        return { title: oldCourseTitle, type: 'recurring vs recurring' }
      }
      return null
    }

    return null
  }

  for (const course of myCourses.value) {
    const title = course?.title || '(제목 없음)'
    const scheds = Array.isArray(course?.schedules) ? course.schedules : []
    for (const newS of payload.schedules) {
      for (const oldS of scheds) {
        const result = checkOneConflict(newS, oldS, title)
        if (result) return result
      }
    }
  }
  return null
}

// 시간 검증 함수들
const validateOneEndTime = () => {
  if (oneDate.value && oneStartTime.value && oneEndTime.value) {
    const startDateTime = `${oneDate.value}T${oneStartTime.value}`
    const endDateTime = `${oneDate.value}T${oneEndTime.value}`
    
    const startTime = new Date(startDateTime)
    const endTime = new Date(endDateTime)
    
    if (endTime <= startTime) {
      alert(' 종료 시간은 시작 시간보다 늦어야 합니다.')
      oneEndTime.value = ''
      return false
    }
  }
  return true
}



const validateCommonTimes = () => {
  if (commonStartTime.value && commonEndTime.value) {
    const startTime = new Date(`2000-01-01T${commonStartTime.value}`)
    const endTime = new Date(`2000-01-01T${commonEndTime.value}`)
    
    if (endTime <= startTime) {
      alert('종료 시간은 시작 시간보다 늦어야 합니다.')
      commonEndTime.value = ''
      return false
    }
  }
  return true
}

const validateUnifiedRecurrenceEndDate = () => {
  if (weekStartDate.value && recurrenceEndDateUnified.value) {
    const startDate = new Date(weekStartDate.value)
    const endDate = new Date(recurrenceEndDateUnified.value)
    
    // 날짜만 비교 (시간 제외)
    startDate.setHours(0, 0, 0, 0)
    endDate.setHours(0, 0, 0, 0)
    
    if (endDate < startDate) {
      alert('⚠️ 반복 종료일은 기준 날짜(첫 주)와 같거나 늦어야 합니다.')
      recurrenceEndDateUnified.value = ''
      return false
    }
  }
  return true
}



// 간편 생성 유틸
const addDays = (date, days) => {
  const d = new Date(date)
  d.setDate(d.getDate() + days)
  return d
}
const formatDate = (d) => {
  const yyyy = d.getFullYear()
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${yyyy}-${mm}-${dd}`
}
const findFirstOccurrence = (baseDateStr, dayOfWeek) => {
  const base = new Date(baseDateStr + 'T00:00:00')
  const diff = (Number(dayOfWeek) - base.getDay() + 7) % 7
  return addDays(base, diff)
}
const buildSchedulesFromPattern = () => {
  if (activeTab.value !== 'recurring') return
  const result = []
  for (const dow of selectedDays.value) {
    const firstDate = findFirstOccurrence(weekStartDate.value, dow)
    const dateStr = formatDate(firstDate)
    const startDt = `${dateStr}T${toTimeWithSeconds(commonStartTime.value)}`
    const endDt = `${dateStr}T${toTimeWithSeconds(commonEndTime.value)}`
    result.push({
      startDatetime: startDt,
      endDatetime: endDt,
      dayOfWeek: Number(dow),
      startTime: toTimeWithSeconds(commonStartTime.value),
      endTime: toTimeWithSeconds(commonEndTime.value),
      recurrenceEndDate: recurrenceEndDateUnified.value,
    })
  }
  schedules.value = result
}

// 참여코드 복사 함수
const copyCode = async (code) => {
  try {
    await navigator.clipboard.writeText(code)
    alert('참여코드가 클립보드에 복사되었습니다!')
  } catch (err) {
    console.error('복사 실패:', err)
    // 폴백: 구버전 브라우저를 위한 방법
    const textArea = document.createElement('textarea')
    textArea.value = code
    document.body.appendChild(textArea)
    textArea.select()
    try {
      document.execCommand('copy')
      alert('참여코드가 클립보드에 복사되었습니다!')
    } catch (fallbackErr) {
      console.error('폴백 복사도 실패:', fallbackErr)
      alert('복사에 실패했습니다. 수동으로 복사해주세요: ' + code)
    }
    document.body.removeChild(textArea)
  }
}

// 페이지네이션 관련 computed 및 함수들
const totalPages = computed(() => {
  return Math.ceil(myCourses.value.length / itemsPerPage)
})

const paginatedCourses = computed(() => {
  const start = (currentPage.value - 1) * itemsPerPage
  const end = start + itemsPerPage
  return myCourses.value.slice(start, end)
})

const changePage = (page) => {
  if (page >= 1 && page <= totalPages.value) {
    currentPage.value = page
  }
}
</script>

<template>
  <div class="courses-page">
    <NavigationBar />
    <div class="container">
      <div class="header">
        <h3>코스</h3>
      </div>

      <div class="create-card">
        <div class="tabs">
          <button class="tab" :class="{active: activeTab==='one'}" @click="activeTab='one'">1회성 강의</button>
          <button class="tab" :class="{active: activeTab==='recurring'}" @click="activeTab='recurring'">주기적 강의</button>
        </div>

        <div class="form-group">
          <div class="label-with-counter">
            <label for="title">코스 제목</label>
            <span class="char-counter" :class="{ 'char-limit-warning': title.length >= 25, 'char-limit-error': title.length >= 30 }">
              {{ title.length }}/30
            </span>
          </div>
          <input 
            id="title" 
            type="text" 
            v-model="title" 
            maxlength="30"
            placeholder="코스 제목을 입력해주세요(30자 이내)" 
            :disabled="loading"
          />
        </div>
        <div class="form-group">
          <div class="label-with-counter">
            <label for="desc">설명(선택)</label>
            <span class="char-counter" :class="{ 'char-limit-warning': description.length >= 170, 'char-limit-error': description.length >= 200 }">
              {{ description.length }}/200
            </span>
          </div>
          <textarea 
            id="desc" 
            rows="4" 
            v-model="description" 
            maxlength="200"
            placeholder="코스에 대한 설명을 입력하세요(200자 이내)"
            :disabled="loading"
          ></textarea>
        </div>
        <div class="form-row code-row">
          <label class="checkbox">
            <input type="checkbox" v-model="generateCode" />
            참여 코드 자동 생성
          </label>
          <div v-if="!generateCode" class="code-input">
            <input type="text" v-model="manualCode" placeholder="직접 코드 입력 (선택)" />
          </div>
        </div>

        <div v-if="activeTab==='one'" class="one-time">
          <div class="grid-3">
            <div class="field">
              <label>날짜</label>
              <input type="date" v-model="oneDate" />
            </div>
            <div class="field">
              <label>시작 시간</label>
              <input 
                type="time" 
                v-model="oneStartTime"
                @input="validateOneEndTime"
                @change="validateOneEndTime"
              />
            </div>
            <div class="field">
              <label>종료 시간</label>
              <input 
                type="time" 
                v-model="oneEndTime" 
                @input="validateOneEndTime"
                @change="validateOneEndTime"
                @blur="validateOneEndTime"
                :disabled="!oneDate || !oneStartTime"
                :placeholder="oneDate && oneStartTime ? '종료 시간을 선택하세요' : '먼저 날짜와 시작 시간을 선택하세요'"
              />
            </div>
          </div>
        </div>

        <div v-if="activeTab==='recurring'" class="schedules">
          <div class="simple-builder">
            <div class="grid-4">
              <div class="field">
                <label>기준 날짜(첫 주)</label>
                <input 
                  type="date" 
                  v-model="weekStartDate"
                  @input="validateUnifiedRecurrenceEndDate"
                  @change="validateUnifiedRecurrenceEndDate"
                />
              </div>
              <div class="field">
                <label>시작 시간</label>
                <input 
                  type="time" 
                  v-model="commonStartTime"
                  @input="validateCommonTimes"
                  @change="validateCommonTimes"
                />
              </div>
              <div class="field">
                <label>종료 시간</label>
                <input 
                  type="time" 
                  v-model="commonEndTime"
                  @input="validateCommonTimes"
                  @change="validateCommonTimes"
                  @blur="validateCommonTimes"
                  :disabled="!commonStartTime"
                  :placeholder="commonStartTime ? '종료 시간을 선택하세요' : '먼저 시작 시간을 선택하세요'"
                />
              </div>
              <div class="field">
                <label>반복 종료일</label>
                <input 
                  type="date" 
                  v-model="recurrenceEndDateUnified"
                  @input="validateUnifiedRecurrenceEndDate"
                  @change="validateUnifiedRecurrenceEndDate"
                  @blur="validateUnifiedRecurrenceEndDate"
                  :disabled="!weekStartDate"
                  :min="weekStartDate"
                  :placeholder="weekStartDate ? '반복 종료일을 선택하세요' : '먼저 기준 날짜를 선택하세요'"
                />
              </div>
            </div>
            <div class="days-picker">
              <label>요일 선택</label>
              <div class="chips">
                <button type="button" class="day-chip" :class="{ active: selectedDays.includes('0') }" @click="selectedDays.includes('0') ? selectedDays = selectedDays.filter(v=>v!=='0') : selectedDays.push('0')">일</button>
                <button type="button" class="day-chip" :class="{ active: selectedDays.includes('1') }" @click="selectedDays.includes('1') ? selectedDays = selectedDays.filter(v=>v!=='1') : selectedDays.push('1')">월</button>
                <button type="button" class="day-chip" :class="{ active: selectedDays.includes('2') }" @click="selectedDays.includes('2') ? selectedDays = selectedDays.filter(v=>v!=='2') : selectedDays.push('2')">화</button>
                <button type="button" class="day-chip" :class="{ active: selectedDays.includes('3') }" @click="selectedDays.includes('3') ? selectedDays = selectedDays.filter(v=>v!=='3') : selectedDays.push('3')">수</button>
                <button type="button" class="day-chip" :class="{ active: selectedDays.includes('4') }" @click="selectedDays.includes('4') ? selectedDays = selectedDays.filter(v=>v!=='4') : selectedDays.push('4')">목</button>
                <button type="button" class="day-chip" :class="{ active: selectedDays.includes('5') }" @click="selectedDays.includes('5') ? selectedDays = selectedDays.filter(v=>v!=='5') : selectedDays.push('5')">금</button>
                <button type="button" class="day-chip" :class="{ active: selectedDays.includes('6') }" @click="selectedDays.includes('6') ? selectedDays = selectedDays.filter(v=>v!=='6') : selectedDays.push('6')">토</button>
              </div>
            </div>
            <div class="add-row">
              <button class="add-btn" @click="buildSchedulesFromPattern">
                <i class="fa-solid fa-wand-magic-sparkles"></i>
                스케줄 생성/갱신
              </button>
            </div>

            <div v-if="schedules.length" class="preview">
              <div class="preview-item" v-for="(s, idx) in schedules" :key="idx">
                <span class="dot"></span>
                <span>{{ dayOptions[s.dayOfWeek] }} · {{ s.startTime }} ~ {{ s.endTime }} (수업 일자: {{ s.startDatetime }})</span>
              </div>
            </div>
          </div>
        </div>
        <div class="actions">
          <button class="create-btn" :disabled="loading" @click="handleCreateCourse">
            <i class="fa-solid fa-plus"></i>
            {{ loading ? '생성 중...' : '코스 생성' }}
          </button>
        </div>
      </div>
<!-- 생성된 코스 정보 표시 -->
<!--      <div v-if="createdCourse" class="result-card">-->
<!--        <h4><i class="fa-solid fa-circle-check"></i> 생성된 코스</h4>-->
<!--        <p class="result-title">{{ createdCourse.title }}</p>-->
<!--        <p class="result-desc" v-if="createdCourse.description">{{ createdCourse.description }}</p>-->
<!--        <p class="result-id">ID: {{ createdCourse.id || createdCourse.courseId }}</p>-->
<!--      </div>-->

      <div class="my-courses">
        <h4 class="section-title">내 코스</h4>
        <div v-if="myCoursesLoading" class="loading">불러오는 중...</div>
        <div v-else-if="!myCourses.length" class="empty">아직 생성된 코스가 없습니다.</div>
        <div v-else class="course-list-container">
          <div class="course-list">
            <div class="course-item" v-for="c in paginatedCourses" :key="c.id || c.courseId">
              <div class="course-header">
                <div class="course-head">
                  <div class="course-title">{{ c.title }}</div>
                  <span v-if="c.recurring" class="badge">정기</span>
                </div>
                <button 
                  class="delete-btn" 
                  @click="deleteCourse(c.id || c.courseId, c.title)"
                  :disabled="deletingCourseId === (c.id || c.courseId)"
                  title="코스 삭제"
                >
                  <i class="fa-solid fa-trash"></i>
                  {{ deletingCourseId === (c.id || c.courseId) ? '삭제 중...' : '삭제' }}
                </button>
              </div>
              <div v-if="c.description" class="course-desc">강의 설명 : {{ c.description }}</div>
              <div v-if="c.code" class="course-code">
                참여코드: {{ c.code }}
                <button 
                  class="copy-btn" 
                  @click="copyCode(c.code)"
                  title="참여코드 복사"
                >
                  <i class="fa-regular fa-copy"></i>
                </button>
              </div>
              <div v-if="c.schedules && c.schedules.length" class="course-schedules">
                <div class="sched" v-for="(s, i) in c.schedules" :key="i">
                  <!-- 1회성 강의인 경우: 날짜와 시간 표시 -->
                  <template v-if="!c.recurring">
                    <span class="chip date-chip">{{ formatDisplayDate(s.startDatetime) }}</span>
                    <span class="time">{{ formatTime(s.startTime) || formatTime(formatTimeFromDateTime(s.startDatetime)) }} ~ {{ formatTime(s.endTime) || formatTime(formatTimeFromDateTime(s.endDatetime)) }}</span>
                  </template>
                  <!-- 주기적 강의인 경우: 요일, 시간, 수업 일자 표시 -->
                  <template v-else>
                    <span class="chip">{{ getDisplayDayOfWeek(s) }}</span>
                    <span class="time">{{ formatTime(s.startTime) }} ~ {{ formatTime(s.endTime) }}</span>
                    <span class="first">수업 일자: {{ formatDisplayDate(s.startDatetime) }}</span>
                  </template>
                </div>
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
              {{ currentPage }} / {{ totalPages }} 페이지 (총 {{ myCourses.length }}개)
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
      </div>
    </div>
  </div>
</template>

<style scoped>
@import './Courses.css';
</style>


