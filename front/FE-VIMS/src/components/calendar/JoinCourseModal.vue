<template>
  <div v-if="isOpen" class="modal-overlay" @click="$emit('close')">
    <div class="join-modal" @click.stop @keydown="onKey" tabindex="0">
      <div class="modal-header">
        <h3>코스 참여</h3>
        <button class="close-btn" @click="$emit('close')">×</button>
      </div>
      <div class="modal-content">
        <div class="course-title">{{ courseTitle }}</div>
        <p class="hint">담당자에게 받은 참여코드를 입력하면, 해당 코스를 내 캘린더에 추가할 수 있어요.</p>
        <div class="form">
          <label for="join-code">참여코드</label>
          <input id="join-code" type="text" v-model="code" placeholder="예: A1B2C3D4" />
        </div>
        <div v-if="error" class="error">{{ error }}</div>
        <div class="actions">
          <button class="confirm" :disabled="loading || !code.trim()" @click="join">{{ loading ? '확인 중...' : '코드 확인' }}</button>
          <button class="cancel" @click="$emit('close')">취소</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useAuthStore } from '@/stores/auth.js'

const props = defineProps({
  isOpen: { type: Boolean, default: false },
  courseId: { type: [Number, String], required: true },
  courseTitle: { type: String, default: '' },
  instructorId: { type: [Number, String], default: null }
})

const emit = defineEmits(['close', 'joined'])

const authStore = useAuthStore()
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')
const API_PREFIX = import.meta.env.VITE_API_PREFIX || '/api'
const apiUrl = (p) => `${API_BASE_URL}${API_PREFIX}${p}`

const code = ref('')
const loading = ref(false)
const error = ref('')

const onKey = (e) => {
  if (e.key === 'Escape') emit('close')
  if (e.key === 'Enter') join()
}

const join = async () => {
  if (!code.value.trim()) return
  try {
    loading.value = true
    error.value = ''
    const tokens = authStore.getTokens()
    const accessToken = tokens?.accessToken
  const res = await fetch(apiUrl('/course/student/join'), {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': accessToken ? `Bearer ${accessToken}` : undefined
      },
      credentials: 'include',
      body: JSON.stringify({ 
        courseId: Number(props.courseId), 
        code: code.value.trim(),
        instructorId: props.instructorId ? Number(props.instructorId) : null
      })
    })
    if (!res.ok) {
      const text = await res.text().catch(() => '')
      if (res.status === 400) {
        if (text.includes('instructorId는 필수입니다')) {
          throw new Error('강사 정보를 찾을 수 없습니다. 다시 시도해주세요.')
        } else {
          throw new Error('참여코드가 올바르지 않습니다.')
        }
      } else if (res.status === 401 || res.status === 403) {
        throw new Error('참여코드가 올바르지 않습니다.')
      } else if (res.status === 409) {
        throw new Error('이미 참여한 강의입니다.')
      } else {
        throw new Error(text || `참여코드 검증 실패 [${res.status}]`)
      }
    }
    
    // 성공 시 입력 필드 초기화
    code.value = ''
    error.value = ''
    emit('joined')
  } catch (e) {
    error.value = e.message || '참여에 실패했습니다.'
    // 실패 시에도 코드 초기화 (보안상 좋음)
    code.value = ''
  } finally {
    loading.value = false
  }
}

// 모달이 열릴 때마다 입력 필드 초기화
watch(() => props.isOpen, (newValue) => {
  if (newValue) {
    code.value = ''
    error.value = ''
  }
})
</script>

<style scoped>
.modal-overlay { position: fixed; inset: 0; background: rgba(0,0,0,0.65); display:flex; align-items:center; justify-content:center; z-index:1000; }
.join-modal { background: #1f1f1f; border:1px solid rgba(255,255,255,0.1); border-radius:12px; width: 420px; max-width: 95vw; outline:none; }
.modal-header { display:flex; align-items:center; justify-content:space-between; padding: 0.9rem 1.1rem; border-bottom:1px solid rgba(255,255,255,0.08); }
.modal-header h3 { margin:0; color:#fff; font-family:'dongle', sans-serif; font-size:1.5rem; }
.close-btn { background:transparent; border:none; color:#bbb; font-size:1.3rem; cursor:pointer; }
.modal-content { padding: 1rem 1.1rem 1.1rem; }
.course-title { color:#e5e7eb; margin-bottom:0.6rem; font-family:'dongle', sans-serif; font-size:1.2rem; }
.hint { color:#9ca3af; font-size:0.95rem; margin: 0 0 0.5rem 0; }
.form { display:flex; flex-direction:column; gap:0.35rem; margin:0.5rem 0; }
.form label { color:#d1d5db; font-size:0.95rem; }
.form input { border-radius:8px; border:1px solid rgba(255,255,255,0.12); background: rgba(26,26,26,0.8); color:#e5e7eb; padding:0.55rem 0.65rem; }
.error { color:#fca5a5; font-size:0.9rem; margin-top:0.3rem; }
.actions { display:flex; justify-content:flex-end; gap:0.5rem; margin-top:0.8rem; }
.confirm { background: linear-gradient(135deg, #7c3aed, #6b21a8); color:#fff; border:1px solid rgba(255,255,255,0.12); border-radius:8px; padding:0.5rem 0.9rem; cursor:pointer; }
.cancel { background: rgba(255,255,255,0.06); border:1px solid rgba(255,255,255,0.12); color:#e5e7eb; border-radius:8px; padding:0.5rem 0.9rem; cursor:pointer; }
</style>


