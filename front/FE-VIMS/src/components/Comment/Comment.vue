<template>
  <div class="comment-container">
    <!-- 댓글 목록 -->
    <div class="comments-list">
      <h3 class="comments-title">댓글 {{ comments.length }}개</h3>

      <!-- 댓글 입력 폼 -->
      <div class="comment-form">
        <!-- 에러 메시지 표시 -->
        <div v-if="error" class="error-message">
          {{ error }}
        </div>

        <textarea
            v-model="newComment"
            placeholder="댓글을 입력하세요..."
            rows="3"
            class="comment-input"
            :disabled="isLoading"
            maxlength="200"
        ></textarea>
        <div class="character-count" :class="{ 'over-limit': newComment.length > 200 }">
          {{ newComment.length }}/200
        </div>
        <button @click="addComment" class="comment-submit-btn" :disabled="!newComment.trim() || isLoading || newComment.length > 200">
          {{ isLoading ? '작성 중...' : '댓글 작성' }}
        </button>
      </div>

      <!-- 댓글 목록 -->
      <div v-if="comments.length > 0" class="comments">
        <div v-for="comment in comments" :key="comment.id" class="comment-item">
          <!-- 댓글 내용 -->
          <div class="comment-content">
            <div class="comment-header">
              <span class="comment-author">{{ comment.username }}</span>
              <button 
                v-if="comment.writerId === currentUserId" 
                @click="deleteComment(comment.id)" 
                class="delete-btn" 
                title="댓글 삭제"
              >
                ✕
              </button>
            </div>
            <div class="comment-text">{{ comment.content }}</div>

            <!-- 대댓글 버튼 -->
            <div class="comment-actions">
              <button @click="toggleReplies(comment.id)" class="reply-toggle-btn">
                {{ showReplies[comment.id] ? '대댓글 숨기기' : '대댓글 보기' }}
              </button>
              <button @click="showReplyForm(comment.id)" class="reply-btn">
                답글 쓰기
              </button>
            </div>
          </div>

          <!-- 대댓글 입력 폼 -->
          <div v-if="replyFormVisible[comment.id]" class="reply-form">
            <textarea
                v-model="replyText[comment.id]"
                placeholder="답글을 입력하세요..."
                rows="2"
                class="reply-input"
                maxlength="200"
            ></textarea>
            <div class="character-count" :class="{ 'over-limit': (replyText[comment.id] || '').length > 200 }">
              {{ (replyText[comment.id] || '').length }}/200
            </div>
            <div class="reply-form-actions">
              <button @click="addReply(comment.id)" class="reply-submit-btn"
                      :disabled="!replyText[comment.id]?.trim() || isLoading || (replyText[comment.id] || '').length > 200">
                {{ isLoading ? '작성 중...' : '답글 작성' }}
              </button>
              <button @click="cancelReply(comment.id)" class="reply-cancel-btn" :disabled="isLoading">
                취소
              </button>
            </div>
          </div>

          <!-- 대댓글 목록 -->
          <div v-if="showReplies[comment.id]" class="replies-container">
            <div v-if="replies[comment.id] && replies[comment.id].length > 0">
              <div v-for="reply in replies[comment.id]" :key="reply.id" class="reply-item">
                <div class="reply-content">
                  <div class="reply-header">
                    <span class="reply-author">{{ reply.username }}</span>
                    <span class="reply-date">{{ formatDate(reply.createdAt) }}</span>
                    <button 
                      v-if="reply.writerId === currentUserId" 
                      @click="deleteComment(reply.id)" 
                      class="delete-btn" 
                      title="댓글 삭제"
                    >
                      ✕
                    </button>
                  </div>
                  <div class="reply-text">{{ reply.content }}</div>
                </div>
              </div>
            </div>
            <div v-else class="no-replies">
              대댓글이 없습니다.
            </div>
          </div>
        </div>
      </div>

      <!-- 댓글 없음 메시지 -->
      <div v-else class="no-comments">
        아직 댓글이 없습니다. 첫 번째 댓글을 작성해보세요!
      </div>
    </div>
  </div>
</template>

<script>
import { ref, reactive, onMounted, computed } from 'vue'
import { useAuthStore } from '@/stores/auth.js'

export default {
  name: 'Comment',
  props: {
    recordingId: {
      type: Number,
      required: true
    }
  },
  setup(props) {
    // 스토어 사용
    const authStore = useAuthStore()

    // 반응형 데이터
    const comments = ref([])
    const replies = reactive({})
    const newComment = ref('')
    const replyText = reactive({})
    const showReplies = reactive({})
    const replyFormVisible = reactive({})
    const isLoading = ref(false)
    const error = ref('')

    // 현재 사용자 ID 계산
    const currentUserId = computed(() => authStore.user?.id || null)

    const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'

    // 댓글 목록 조회
    const fetchComments = async () => {
      try {
        const tokens = authStore.getTokens()
        const headers = {
          'Content-Type': 'application/json'
        }

        // 토큰이 있으면 Authorization 헤더 추가
        if (tokens.accessToken) {
          headers['Authorization'] = `Bearer ${tokens.accessToken}`
        }

        const response = await fetch(`${APPLICATION_SERVER_URL}api/recording/${props.recordingId}/comments`, {
          method: 'GET',
          headers: headers
        })

        if (response.ok) {
          comments.value = await response.json()
        } else {
          console.error('댓글 조회 실패:', response.statusText)
        }
      } catch (error) {
        console.error('댓글 조회 중 오류:', error)
      }
    }

    // 대댓글 목록 조회
    const fetchReplies = async (parentCommentId) => {
      try {
        const tokens = authStore.getTokens()
        const headers = {
          'Content-Type': 'application/json'
        }

        // 토큰이 있으면 Authorization 헤더 추가
        if (tokens.accessToken) {
          headers['Authorization'] = `Bearer ${tokens.accessToken}`
        }

        const response = await fetch(`${APPLICATION_SERVER_URL}api/recording/comments/${parentCommentId}/replies`, {
          method: 'GET',
          headers: headers
        })

        if (response.ok) {
          const replyList = await response.json()
          replies[parentCommentId] = replyList
        } else {
          console.error('대댓글 조회 실패:', response.statusText)
        }
      } catch (error) {
        console.error('대댓글 조회 중 오류:', error)
      }
    }

    // 댓글 작성
    const addComment = async () => {
      if (!newComment.value.trim()) return

      isLoading.value = true
      error.value = ''

      try {
        const tokens = authStore.getTokens()
        if (!tokens.accessToken) {
          throw new Error('로그인이 필요합니다.')
        }

        const response = await fetch(`${APPLICATION_SERVER_URL}api/recording/${props.recordingId}/comments`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${tokens.accessToken}`
          },
          body: JSON.stringify({
            content: newComment.value.trim(),
            parentCommentId: null // 일반 댓글이므로 null
          })
        })

        if (!response.ok) {
          const errorText = await response.text()
          throw new Error(errorText || '댓글 작성에 실패했습니다.')
        }

        const createdComment = await response.json()
        console.log('댓글 작성 성공:', createdComment)

        // 새로운 댓글을 목록에 추가
        comments.value.push(createdComment)
        newComment.value = ''

      } catch (error) {
        console.error('댓글 작성 중 오류:', error)
        error.value = error.message || '댓글 작성에 실패했습니다.'
      } finally {
        isLoading.value = false
      }
    }

    // 대댓글 작성
    const addReply = async (parentCommentId) => {
      const replyContent = replyText[parentCommentId]
      if (!replyContent?.trim()) return

      isLoading.value = true
      error.value = ''

      try {
        const tokens = authStore.getTokens()
        if (!tokens.accessToken) {
          throw new Error('로그인이 필요합니다.')
        }

        const response = await fetch(`${APPLICATION_SERVER_URL}api/recording/${props.recordingId}/comments`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${tokens.accessToken}`
          },
          body: JSON.stringify({
            content: replyContent.trim(),
            parentCommentId: parentCommentId // 대댓글이므로 부모 댓글 ID 포함
          })
        })

        if (!response.ok) {
          const errorText = await response.text()
          throw new Error(errorText || '대댓글 작성에 실패했습니다.')
        }

        const createdReply = await response.json()
        console.log('대댓글 작성 성공:', createdReply)

        // 새로운 대댓글을 목록에 추가
        if (!replies[parentCommentId]) {
          replies[parentCommentId] = []
        }
        replies[parentCommentId].push(createdReply)

        replyText[parentCommentId] = ''
        replyFormVisible[parentCommentId] = false

        // 대댓글이 작성되면 자동으로 대댓글 목록을 보여줌
        showReplies[parentCommentId] = true

      } catch (error) {
        console.error('대댓글 작성 중 오류:', error)
        error.value = error.message || '대댓글 작성에 실패했습니다.'
      } finally {
        isLoading.value = false
      }
    }

    // 대댓글 토글
    const toggleReplies = async (commentId) => {
      if (showReplies[commentId]) {
        showReplies[commentId] = false
      } else {
        if (!replies[commentId]) {
          await fetchReplies(commentId)
        }
        showReplies[commentId] = true
      }
    }

    // 대댓글 폼 표시
    const showReplyForm = (commentId) => {
      replyFormVisible[commentId] = true
    }

    // 대댓글 폼 취소
    const cancelReply = (commentId) => {
      replyFormVisible[commentId] = false
      replyText[commentId] = ''
    }

    // 댓글 삭제
    const deleteComment = async (commentId) => {
      if (confirm('정말로 이 댓글을 삭제하시겠습니까?')) {
        try {
          const tokens = authStore.getTokens()
          if (!tokens.accessToken) {
            throw new Error('로그인이 필요합니다.')
          }

          const response = await fetch(`${APPLICATION_SERVER_URL}api/recording/${commentId}/comments/delete`, {
            method: 'GET',
            headers: {
              'Authorization': `Bearer ${tokens.accessToken}`
            }
          })

          if (response.ok) {
            comments.value = comments.value.filter(comment => comment.id !== commentId)
            // 해당 댓글의 대댓글도 삭제
            delete replies[commentId]
            console.log('댓글 삭제 성공')
          } else {
            console.error('댓글 삭제 실패:', response.statusText)
          }
        } catch (error) {
          console.error('댓글 삭제 중 오류:', error)
        }
      }
    }

    // 날짜 포맷팅
    const formatDate = (dateString) => {
      const date = new Date(dateString)
      return date.toLocaleDateString('ko-KR')
    }

    // 컴포넌트 마운트 시 댓글 조회
    onMounted(() => {
      fetchComments()
    })

    return {
      comments,
      replies,
      newComment,
      replyText,
      showReplies,
      replyFormVisible,
      isLoading,
      error,
      currentUserId,
      addComment,
      addReply,
      toggleReplies,
      showReplyForm,
      cancelReply,
      deleteComment,
      formatDate
    }
  }
}
</script>

<style scoped>
.comment-container {
  max-width: 800px;
  margin: 0 auto;
  padding: 20px;
  background-color: transparent;
  color: white;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.comments-list {
  flex: 1;
  overflow-y: auto;
  padding-right: 10px;
}

/* 스크롤바 스타일링 */
.comments-list::-webkit-scrollbar {
  width: 8px;
}

.comments-list::-webkit-scrollbar-track {
  background: #2a2a2a;
  border-radius: 4px;
}

.comments-list::-webkit-scrollbar-thumb {
  background: #555;
  border-radius: 4px;
}

.comments-list::-webkit-scrollbar-thumb:hover {
  background: #777;
}

.comments-title {
  font-size: 1.5rem;
  font-weight: bold;
  margin-bottom: 20px;
  color: white;
}

.comment-form {
  margin-bottom: 30px;
  padding: 20px;
  border: 1px solid #444;
  border-radius: 8px;
  background-color: #3a3a3a;
}

.error-message {
  background-color: #dc3545;
  color: white;
  padding: 10px;
  border-radius: 4px;
  margin-bottom: 15px;
  font-size: 0.9rem;
}

.character-count {
  text-align: right;
  font-size: 0.8rem;
  color: #bbb;
  margin-top: 5px;
  margin-bottom: 10px;
}

.character-count.over-limit {
  color: #dc3545;
  font-weight: bold;
}

.comment-input {
  width: 100%;
  padding: 12px;
  border: 1px solid #555;
  border-radius: 4px;
  resize: vertical;
  font-family: inherit;
  margin-bottom: 10px;
  background-color: #4a4a4a;
  color: white;
}

.comment-submit-btn {
  background-color: #007bff;
  color: white;
  border: none;
  padding: 10px 20px;
  border-radius: 4px;
  cursor: pointer;
  font-weight: bold;
}

.comment-submit-btn:hover:not(:disabled) {
  background-color: #0056b3;
}

.comment-submit-btn:disabled {
  background-color: #ccc;
  cursor: not-allowed;
}

.comment-item {
  border-bottom: 1px solid #444;
  padding: 20px 0;
}

.comment-content {
  margin-bottom: 15px;
}

.comment-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
}

.comment-author {
  font-weight: bold;
  color: white;
}

.comment-date {
  color: #bbb;
  font-size: 0.9rem;
}

.comment-text {
  line-height: 1.5;
  color: #ddd;
  margin-bottom: 10px;
  white-space: pre-wrap;
}

.comment-actions {
  display: flex;
  gap: 10px;
}

.reply-toggle-btn, .reply-btn {
  background: none;
  border: none;
  color: #007bff;
  cursor: pointer;
  font-size: 0.9rem;
  padding: 5px;
}

.reply-toggle-btn:hover, .reply-btn:hover {
  text-decoration: underline;
}

.delete-btn {
  background: none;
  border: none;
  color: white;
  cursor: pointer;
  font-size: 1.2rem;
  padding: 5px;
  font-weight: bold;
}

.delete-btn:hover {
  color: #f8f9fa;
}

.reply-form {
  margin: 15px 0;
  padding: 15px;
  background-color: #3a3a3a;
  border-radius: 4px;
  border-left: 3px solid #007bff;
}

.reply-input {
  width: 100%;
  padding: 8px;
  border: 1px solid #555;
  border-radius: 4px;
  resize: vertical;
  font-family: inherit;
  margin-bottom: 10px;
  background-color: #4a4a4a;
  color: white;
}

.reply-form-actions {
  display: flex;
  gap: 10px;
}

.reply-submit-btn {
  background-color: #28a745;
  color: white;
  border: none;
  padding: 8px 16px;
  border-radius: 4px;
  cursor: pointer;
  font-size: 0.9rem;
}

.reply-submit-btn:hover:not(:disabled) {
  background-color: #218838;
}

.reply-submit-btn:disabled {
  background-color: #ccc;
  cursor: not-allowed;
}

.reply-cancel-btn {
  background-color: #6c757d;
  color: white;
  border: none;
  padding: 8px 16px;
  border-radius: 4px;
  cursor: pointer;
  font-size: 0.9rem;
}

.reply-cancel-btn:hover {
  background-color: #5a6268;
}

.replies-container {
  margin-left: 30px;
  padding-left: 20px;
  border-left: 2px solid #555;
}

.reply-item {
  padding: 15px 0;
  border-bottom: 1px solid #444;
}

.reply-item:last-child {
  border-bottom: none;
}

.reply-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 5px;
}

.reply-author {
  font-weight: bold;
  color: white;
  font-size: 0.9rem;
}

.reply-date {
  color: #bbb;
  font-size: 0.8rem;
}

.reply-text {
  line-height: 1.4;
  color: #ddd;
  font-size: 0.9rem;
  white-space: pre-wrap;
}

.no-comments {
  text-align: center;
  color: #888;
  font-style: italic;
  padding: 40px 20px;
}

.no-replies {
  text-align: center;
  color: #888;
  font-style: italic;
  padding: 10px 0;
}
</style>
