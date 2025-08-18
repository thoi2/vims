// src/composables/useCoursePicker.js
// 내 코스 목록을 불러와 스크롤 리스트로 보여주고 선택하는 로직 (Composition API)

import { ref } from 'vue'

/**
 * @param {Object} opts
 * @param {() => string | null | undefined} opts.getToken   // [필수] 현재 액세스 토큰 getter
 * @param {string} opts.baseUrl                              // [필수] API Base URL (예: import.meta.env.VITE_API_BASE_URL + '/')
 * @param {(code:string) => void} opts.onPick                // [선택] 코스 선택 시 호출되는 콜백 (예: (code)=>form.courseCode=code)
 */
export function useCoursePicker({ getToken, baseUrl, onPick }) {
  // [추가] UI 상태
  const showCoursePicker = ref(false)
  const isLoadingCourses = ref(false)
  const coursesError = ref('')
  const myCourses = ref([])

  // [추가] URL 정규화 + 엔드포인트 구성
  const apiBase = (baseUrl || '').replace(/\/+$/, '')
  const COURSES_ME_URL = `${apiBase}/api/course/me`

  // [추가] 안전 JSON 파서
  async function safeJson(res) {
    try { return await res.json() } catch { return null }
  }

  // [추가] 목록 조회
  async function fetchMyCourses() {
    isLoadingCourses.value = true
    coursesError.value = ''
    try {
      const token = getToken?.()
      const res = await fetch(COURSES_ME_URL, {
        method: 'GET',
        headers: {
          'Content-Type': 'application/json',
          ...(token && { Authorization: `Bearer ${token}` })
        }
      })
      if (!res.ok) {
        if (res.status === 401) {
          coursesError.value = '로그인이 필요합니다.'
        } else {
          const err = await safeJson(res)
          coursesError.value = err?.message || `목록 조회 실패 (코드 ${res.status})`
        }
        myCourses.value = []
        return
      }
      const data = await res.json()
      myCourses.value = Array.isArray(data) ? data : []
    } catch (e) {
      coursesError.value = '네트워크 오류로 목록을 불러올 수 없습니다.'
      myCourses.value = []
    } finally {
      isLoadingCourses.value = false
    }
  }

  // [추가] 토글(최초 열 때 1회 로드)
  async function toggleCoursePicker() {
    if (!getToken?.()) {
      // 미로그인 시 열지 않음
      return
    }
    showCoursePicker.value = !showCoursePicker.value
    if (showCoursePicker.value && myCourses.value.length === 0) {
      await fetchMyCourses()
    }
  }

  // [추가] 선택 핸들러: code 또는 courseCode를 우선 적용
  function selectCourse(course) {
    const picked = (course && (course.courseCode || course.code || '').toString().trim()) || ''
    if (!picked) {
      alert('이 코스에는 코드가 없습니다.')
      return
    }
    onPick?.(picked, course) // [변경] code와 함께 전체 course도 전달
    showCoursePicker.value = false
  }

  return {
    showCoursePicker,
    isLoadingCourses,
    coursesError,
    myCourses,
    fetchMyCourses,
    toggleCoursePicker,
    selectCourse,
  }
}
