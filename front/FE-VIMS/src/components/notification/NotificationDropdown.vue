<template>
  <!-- 알림 드롭다운 패널 -->
  <div v-if="open" class="notification-panel">
    <div class="panel-header">
      <h4>알림</h4>
      <button
        class="btn-all-read"
        :disabled="!hasUnread || loadingAll"
        @click="handleReadAll"
        title="모두 읽음"
      >
        {{ loadingAll ? '처리중…' : '모두 읽음' }}
      </button>
    </div>
    
    <div class="notification-list">
      <div
        v-for="(notif, index) in visible"
        :key="notif.id ?? index"
        class="notification-item"
        :class="{ read: notif.isRead }"
        @click.stop="handleReadOne(notif)"
        @click="handleSelect(notif)"     
        
        role="button"
        tabindex="0"
      >
        <div class="notif-main">
          <span class="notif-type">{{ typeLabel(notif.type) }}</span>
          <p class="notif-message">{{ notif.message }}</p>
        </div>

        <!-- 개별 읽음 버튼 -->
        <button
          class="btn-read-one"
          :disabled="notif.isRead || loadingOneId === notif.id"
          @click.stop="handleReadOne(notif)"
          :title="notif.isRead ? '이미 읽음' : '읽음 처리'"
          aria-label="읽음 처리"
        >
          {{ loadingOneId === notif.id ? '…' : '×' }}
        </button>
      </div>

   
      <div v-if="visible.length === 0" class="empty">
       아직 알림이 없습니다.
     </div>
    </div>
  </div>
</template>

<script setup>
// ✅ 추가: API 호출/상태 관리를 위해 import 보강
import { computed, ref } from 'vue'
import { useAuthStore } from '@/stores/auth'

// ✅ 기존 props/emit 유지 (부모 호환)
//  - 단, 이제 이 컴포넌트가 직접 API를 호출하므로
//    부모의 @readOne/@readAll 에서 API를 또 호출하면 "중복"됨 → 부모에서는 제거 권장
const props = defineProps({
  open: { type: Boolean, default: false },
  notifications: { type: Array, default: () => [] },
})
const emit = defineEmits(['select', 'readOne', 'readAll']) // 완료 후 알림용(호환)
const normalized = computed(() =>
  (props.notifications || []).map(n => ({ ...n, id: n?.id != null ? Number(n.id) : null }))
)
import { useRouter } from 'vue-router'
const router = useRouter()

const visible = computed(() => normalized.value.filter(n => !n?.isRead))
// ===== 공통 유틸 / 상태 =====
const authStore = useAuthStore()
const loadingOneId = ref(null)   // 개별 버튼 로딩
const loadingAll = ref(false)    // 일괄 버튼 로딩

// ✅ 네 코드 패턴과 동일한 API 유틸
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')
const API_PREFIX   = import.meta.env.VITE_API_PREFIX || '/api'
const apiUrl = (path) => `${API_BASE_URL}${API_PREFIX}${path}`

const authHeaders = () => {
  const tokens = authStore.getTokens?.() || {}
  const accessToken = tokens?.accessToken
  return { ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}) }
}

// ===== 기존 선택/타입 라벨/미읽음 계산 유지 =====
const handleSelect = async (notif) => {
  if (!notif) return
  if (notif.type === 'CREATE_ROOM') {                        // [추가]
    const code = notif?.payload?.roomCode || notif?.payload?.room_code
   if (code) {      // SPA 라우터가 있다면 router.push(`/room/${code}`) 로 바꿔도 됨
      await router.push({ path: '/room', query: { roomcode: code } })
    }
  }
  emit('select', notif)
}

const hasUnread = computed(() =>
  Array.isArray(props.notifications) &&
  props.notifications.some((n) => !n?.isRead)
)

const typeLabel = (t) => ({
  ENROLL_REQUEST: '수강 신청',
  QUESTION_COMMENT: '질문 댓글',
  REPLY_COMMENT: '대댓글',
  CREATE_ROOM: '수업 시작',
}[t] || (t || '알림'))

// ===== 변경: 이 컴포넌트에서 직접 API 호출 + UI 반영 =====

// 개별 읽음
const handleReadOne = async (notif) => {
  if (!notif || notif.isRead) return
  loadingOneId.value = notif.id     // 버튼 로딩 on
  const prev = notif.isRead         // 롤백 대비
  try {
    // 1) 낙관적 반영 (즉시 UI 반응)
    notif.isRead = true
    console.log(apiUrl(`/notifications/${notif.id}/read`))
    // 2) 서버 호출
    const res = await fetch(apiUrl(`/notifications/${notif.id}/read`), {
      method: 'PATCH',
      credentials: 'include',
      headers: { ...authHeaders() },
    })
    if (!res.ok) throw new Error('read-one failed')

    // 3) 부모에게 "완료" 신호(선택 사용)
    emit('readOne', notif)
  } catch (e) {
    console.error('개별 읽음 실패:', e)
    notif.isRead = prev              // 실패 시 롤백
    // 필요하면 여기서 토스트/알럿
  } finally {
    loadingOneId.value = null        // 버튼 로딩 off
  }
}

// 일괄 읽음 (현재 목록의 최대 id까지)
const handleReadAll = async () => {
  const ids = (props.notifications || []).map(n => n.id || 0).filter(Boolean)
  if (ids.length === 0) return
  const maxId = Math.max(...ids)

  loadingAll.value = true
  // 롤백 대비: 바꾸는 대상 목록 보관
  const targets = props.notifications.filter(n => !n.isRead && n.id <= maxId)
  const prev = targets.map(n => [n, n.isRead])

  try {
    // 1) 낙관적 반영
    targets.forEach(n => { n.isRead = true })
    console.log(apiUrl(`/notifications/read-up-to?cursor=${maxId}`))
    // 2) 서버 호출
    const res = await fetch(apiUrl(`/notifications/read-up-to?cursor=${maxId}`), {
      method: 'PATCH',
      credentials: 'include',
      headers: { ...authHeaders() },
    })
    if (!res.ok) throw new Error('read-up-to failed')

    // 3) 부모에게 "완료" 신호(선택 사용)
    emit('readAll', { cursor: maxId, count: targets.length })
  } catch (e) {
    console.error('일괄 읽음 실패:', e)
    // 실패 시 롤백
    prev.forEach(([n, wasRead]) => { n.isRead = wasRead })
  } finally {
    loadingAll.value = false
  }
}
</script>

<style scoped>
.notification-panel {
  position: absolute;
  right: 0;
  top: 30px;
  width: 320px;
  max-height: 420px;
  background-color: #2c2c2c;
  border-radius: 8px;
  overflow: hidden;
  z-index: 1000;
  display: flex;
  flex-direction: column;
}
.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 10px 8px;
  border-bottom: 1px solid rgba(255,255,255,0.1);
}
.panel-header h4 { margin: 0; color: #fff; font-size: 14px; font-weight: 600; }
.btn-all-read {
  background: #444; color: #fff; border: none; padding: 6px 10px;
  font-size: 12px; border-radius: 6px; cursor: pointer;
}
.btn-all-read:disabled { opacity: 0.5; cursor: not-allowed; }

.notification-list { display: flex; flex-direction: column; gap: 8px; padding: 10px; overflow-y: auto; }
.notification-item {
  display: flex; align-items: start; gap: 8px; padding: 10px 12px;
  border-radius: 8px; background-color: #3a3a3a; color: #fff;
  cursor: pointer; transition: background-color .15s ease, opacity .15s ease;
}
.notification-item:hover { background-color: #454545; }
.notification-item.read { opacity: 0.65; background-color: #333; }

.notif-main { flex: 1; min-width: 0; }
.notif-type { display: inline-block; font-weight: 700; font-size: 12px; color: #FFD700; margin-bottom: 2px; }
.notif-message { font-size: 13px; line-height: 1.4; word-break: break-word; margin: 0; }

.btn-read-one {
  flex: 0 0 auto; border: none; background: transparent; color: #bbb;
  font-size: 16px; line-height: 1; width: 22px; height: 22px;
  border-radius: 6px; cursor: pointer;
}
.btn-read-one:hover { background: rgba(255,255,255,0.08); color: #fff; }
.btn-read-one:disabled { opacity: 0.4; cursor: not-allowed; }

.empty { color: rgba(255,255,255,0.75); text-align: center; padding: 12px 0; font-size: 13px; }
</style>
