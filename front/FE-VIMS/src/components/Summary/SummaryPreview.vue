<template>
  <div class="summary-preview">
    <div class="preview-header">
      <h3 class="preview-title">미리보기</h3>
      <SummaryDownload :recordingId="recordingId" />
    </div>
    
    <div class="preview-content">
      <div v-if="isLoading" class="loading">
        요약본을 불러오는 중...
      </div>
      
      <div v-else-if="error" class="error-message">
        {{ error }}
      </div>
      
      <div v-else-if="summaryText" class="summary-text">
        {{ summaryText }}
      </div>
      
      <div v-else class="no-summary">
        요약본이 없습니다.
      </div>
    </div>
  </div>
</template>

<script>
import axios from 'axios'
import SummaryDownload from './SummaryDownload.vue'

export default {
  name: 'SummaryPreview',
  components: {
    SummaryDownload
  },
  props: {
    recordingId: {
      type: Number,
      required: true
    }
  },
  data() {
    return {
      isLoading: false,
      error: null,
      summaryText: ''
    }
  },
  mounted() {
    this.loadSummary()
  },
  methods: {
    async loadSummary() {
      this.isLoading = true
      this.error = null
      
      try {
        // 백엔드 API 호출
        const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'
        const response = await axios.get(`${APPLICATION_SERVER_URL}api/recordings/${this.recordingId}/summary`)
        
        const summaryData = response.data
        
        if (!summaryData.summary) {
          this.summaryText = ''
          return
        }
        
        // 500자로 자르기
        this.summaryText = this.truncateText(summaryData.summary, 200)
        
      } catch (error) {
        console.error('요약본 로드 실패:', error)
        
        if (error.response?.status === 404) {
          this.error = '녹화 파일을 찾을 수 없습니다.'
        } else if (error.response?.status === 500) {
          this.error = '서버 오류가 발생했습니다.'
        } else {
          this.error = '요약본을 불러오는데 실패했습니다.'
        }
      } finally {
        this.isLoading = false
      }
    },
    
    truncateText(text, maxLength) {
      if (text.length <= maxLength) {
        return text
      }
      
      // 500자에서 가장 가까운 단어 경계에서 자르기
      const truncated = text.substring(0, maxLength)
      const lastSpaceIndex = truncated.lastIndexOf(' ')
      
      if (lastSpaceIndex > maxLength * 0.8) { // 80% 이상이면 단어 경계에서 자르기
        return truncated.substring(0, lastSpaceIndex) + '...'
      }
      
      return truncated + '...'
    }
  }
}
</script>

<style scoped>
.summary-preview {
  background: rgb(255 255 255 / 70%);
    border-radius: 8px;
    padding: 10px;
    border: 1px solid white;
    max-width: 100%;
    max-height: 150px;
    box-sizing: border-box;
    overflow: hidden;
}

.preview-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.preview-title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #495057;
}

.preview-content {
  min-height: 80px;
  max-height: 150px;
  overflow-y: auto;
}

.loading {
  color: #6c757d;
  text-align: center;
  padding: 20px 0;
  font-style: italic;
}

.error-message {
  color: #e74c3c;
  background: #fdf2f2;
  border: 1px solid #fecaca;
  padding: 12px;
  border-radius: 6px;
  text-align: center;
}

.no-summary {
  color: #6c757d;
  text-align: center;
  padding: 20px 0;
  font-style: italic;
}

.summary-text {
  color: #495057;
  line-height: 1.5;
  font-size: 13px;
  text-align: left;
  white-space: pre-wrap;
  word-break: break-word;
  overflow-wrap: break-word;
}
</style>
