// src/stores/notifStream.js
import { defineStore } from 'pinia'
import { EventSourcePolyfill } from 'event-source-polyfill'
import { useAuthStore } from '@/stores/auth'

// === 서버 URL 유틸 (네 코드 패턴과 동일) ==========================
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')
const API_PREFIX   = import.meta.env.VITE_API_PREFIX || '/api'
const apiUrl = (path) => `${API_BASE_URL}${API_PREFIX}${path}`

// SSE 엔드포인트
const SSE_ENDPOINT = apiUrl('/notifications/stream')

export const useNotifStream = defineStore('notifStream', {
  state: () => ({
    es: null,  // EventSource 인스턴스
    items: [],          
    isConnected: false,
    lastEventId: '',     // 서버가 event.id 를 주면 저장(재연결 시 헤더로 전달)
    unreadCount: 0,      // 상단 배지
    backoffMs: 1000,     // 재연결(지수 백오프)
  }),

  actions: {
    /** 로그인 후 전역에서 1번만 호출 */
    connect() {
      if (this.es || this.isConnected) return

      const options = this._buildEsOptions()

      // ★ 폴리필로 헤더 전송
      const es = new EventSourcePolyfill(SSE_ENDPOINT, options)
      this.es = es

      es.onopen = () => {
        this.isConnected = true
        this.backoffMs = 1000
        // 서버 카운트와 동기화(선택)
        // this.syncUnreadCount().catch(() => {})
      }

      es.onerror = () => {
        this.isConnected = false
        this._reconnectWithBackoff()
      }
    //   this.items.forEach(n => {console.log(n)})
      // 서버에서 name(type)으로 푸시하는 이벤트들
      es.addEventListener('ENROLL_REQUEST', this._onEvent)
      es.addEventListener('QUESTION_COMMENT', this._onEvent)
      es.addEventListener('REPLY_COMMENT', this._onEvent)
      es.addEventListener('CREATE_ROOM', this._onEvent)
      es.addEventListener('ping', () => {}) // keep-alive

      es.addEventListener('READ', (evt) => {
    try {
      const data = JSON.parse(evt.data) // { mode, id|cursor|ids, updated, unread }
      this.unreadCount = data.unread ?? this.unreadCount

    //   // 인박스 목록에도 반영 (간단한 예)
    //   if (data.mode === 'one' && data.id) {
    //     this.items.forEach(n => { if (n.id === data.id) n.isRead = true })
    //   } else if (data.mode === 'upto' && data.cursor) {
    //     this.items.forEach(n => { if (!n.isRead && n.id <= data.cursor) n.isRead = true })
    //   }
    if (data.mode === 'one' && data.id) {
     const id = Number(data.id)
     this.items = this.items.filter(n => Number(n.id) !== id)
   } else if (data.mode === 'upto' && data.cursor) {
     const cursor = Number(data.cursor)
     this.items = this.items.filter(n => Number(n.id) > cursor)
   } 
    } catch {}
  })

      // 기본 message 채널도 쓰면
    //   es.onmessage = this._onEvent
    },

    /** 폴리필 옵션 빌드: Authorization/Last-Event-ID 헤더 + 자격증명 */
    _buildEsOptions() {
      const auth = useAuthStore()
      const { accessToken } = auth.getTokens?.() || {}
      const headers = {}

      if (accessToken) headers['Authorization'] = `Bearer ${accessToken}`
      if (this.lastEventId) headers['Last-Event-ID'] = this.lastEventId

      return {
        withCredentials: true,     // 쿠키 세션 병행 시
        headers,                   // ★ 폴리필이 헤더를 붙여준다
        // heartbeatTimeout: 120000 // (옵션) 서버 keep-alive 간격에 맞춰 조정
      }
    },
    
    /** 모든 타입 공통 이벤트 핸들러 */
    _onEvent(evt) {
      try {
        const data = JSON.parse(evt.data)
       
        if (data && data.id) this.lastEventId = String(data.id)
        this.items.unshift(data)
        // 읽음 정보가 없으면 미읽음으로 간주 → 뱃지 +1
        if (!data || data.isRead === false || data.isRead === undefined) {
          this.unreadCount++
        }


      } catch (_) {
        // JSON 아님 → 무시
      }
    },

    /** 지수 백오프 재연결 (브라우저 기본 리트라이 보조) */
    _reconnectWithBackoff() {
      if (this.es) {
        try { this.es.close() } catch {}
        this.es = null
      }
      const wait = this.backoffMs
      this.backoffMs = Math.min(this.backoffMs * 2, 30000) // 최대 30s

      setTimeout(() => {
        // 재연결 시 최신 토큰/Last-Event-ID로 옵션 다시 구성
        const options = this._buildEsOptions()
        const es = new EventSourcePolyfill(SSE_ENDPOINT, options)
        this.es = es

        es.onopen = () => {
          this.isConnected = true
          this.backoffMs = 1000
        }
        es.onerror = () => {
          this.isConnected = false
          this._reconnectWithBackoff()
        }
        es.addEventListener('ENROLL_REQUEST', this._onEvent)
        es.addEventListener('QUESTION_COMMENT', this._onEvent)
        es.addEventListener('REPLY_COMMENT', this._onEvent)
        es.addEventListener('CREATE_ROOM', this._onEvent)
        es.addEventListener('ping', () => {})
        // es.onmessage = this._onEvent
      }, wait)
    },

    /** 수동 종료 */
    disconnect() {
      if (this.es) {
        try { this.es.close() } catch {}
      }
      this.es = null
      this.isConnected = false
    },

    /** 전부 리셋 (로그아웃 시) */
    reset() {
      this.disconnect()
      this.lastEventId = ''
      this.unreadCount = 0
      this.backoffMs = 1000
    },

    /** 서버의 미읽음 카운트와 동기화(선택) */
    // async syncUnreadCount() {
    //   const auth = useAuthStore()
    //   const { accessToken } = auth.getTokens?.() || {}

    //   const res = await fetch(apiUrl('/notifications/unread-count'), {
    //     headers: {
    //       ...(accessToken ? { 'Authorization': `Bearer ${accessToken}` } : {})
    //     },
    //     credentials: 'include',
    //   })
    //   if (!res.ok) return
    //   const data = await res.json()
    //   if (typeof data === 'number') this.unreadCount = data
    //   if (data && typeof data.count === 'number') this.unreadCount = data.count
    // },

    // /** 읽음 처리 후 배지 조정용 헬퍼 */
    // decrementUnread(n = 1) {
    //   this.unreadCount = Math.max(0, this.unreadCount - n)
    // },
    // setUnreadCount(n = 0) {
    //   this.unreadCount = Math.max(0, n)
    // },
  }
})
