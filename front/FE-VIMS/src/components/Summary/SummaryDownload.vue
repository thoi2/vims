<template>
  <div class="summary-download">
    <button 
      @click="downloadSummary" 
      :disabled="isLoading"
      class="download-btn"
      :title="isLoading ? '다운로드 중...' : '요약본 다운로드'"
    >
      <svg 
        v-if="!isLoading"
        class="download-icon" 
        viewBox="0 0 24 24" 
        fill="currentColor"
      >
        <path d="M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"/>
      </svg>
      <div v-else class="loading-spinner"></div>
    </button>
    
    <div v-if="error" class="error-message">
      {{ error }}
    </div>
  </div>
</template>

<script>
import axios from 'axios'

export default {
  name: 'SummaryDownload',
  props: {
    recordingId: {
      type: Number,
      required: true
    }
  },
  data() {
    return {
      isLoading: false,
      error: null
    }
  },
  methods: {
    async downloadSummary() {
      this.isLoading = true
      this.error = null
      
      try {
        // 백엔드 API 호출
        const APPLICATION_SERVER_URL = import.meta.env.VITE_API_BASE_URL + '/'
        const response = await axios.get(`${APPLICATION_SERVER_URL}api/recordings/${this.recordingId}/summary`)
        
        const summaryData = response.data
        
        if (!summaryData.summary) {
          throw new Error('요약본이 아직 준비되지 않았습니다.')
        }
        
        // 텍스트 파일로 다운로드
        this.downloadTextFile(summaryData.summary, `recording_${this.recordingId}_summary.txt`)
        
      } catch (error) {
        console.error('요약본 다운로드 실패:', error)
        
        if (error.response?.status === 404) {
          this.error = '녹화 파일을 찾을 수 없습니다.'
        } else if (error.response?.status === 500) {
          this.error = '서버 오류가 발생했습니다.'
        } else {
          this.error = error.message || '요약본 다운로드에 실패했습니다.'
        }
      } finally {
        this.isLoading = false
      }
    },
    
    downloadTextFile(content, filename) {
      // Blob 생성
      const blob = new Blob([content], { type: 'text/plain;charset=utf-8' })
      
      // 다운로드 링크 생성
      const url = window.URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = filename
      
      // 링크 클릭하여 다운로드 시작
      document.body.appendChild(link)
      link.click()
      
      // 정리
      document.body.removeChild(link)
      window.URL.revokeObjectURL(url)
    }
  }
}
</script>

<style scoped>
.summary-download {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1rem;
}

.download-btn {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  border: none;
  background: #4CAF50;
  color: white;
  cursor: pointer;
  transition: all 0.3s ease;
  box-shadow: 4px 4px 8px rgba(0, 0, 0, 0.3);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
}

.download-btn:hover:not(:disabled) {
  transform: translateY(-2px);
  box-shadow: 6px 6px 12px rgba(0, 0, 0, 0.4);
}

.download-btn:active:not(:disabled) {
  transform: translateY(0);
  box-shadow: 2px 2px 4px rgba(0, 0, 0, 0.3);
}

.download-btn:disabled {
  background: #ccc;
  cursor: not-allowed;
  transform: none;
  box-shadow: none;
}

.download-icon {
  width: 24px;
  height: 24px;
  color: white;
  z-index: 1;
  position: relative;
}

.loading-spinner {
  width: 20px;
  height: 20px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-top: 2px solid white;
  border-radius: 50%;
  animation: spin 1s linear infinite;
  z-index: 1;
  position: relative;
}

@keyframes spin {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

.error-message {
  color: #e74c3c;
  background: #fdf2f2;
  border: 1px solid #fecaca;
  padding: 12px 16px;
  border-radius: 6px;
  font-size: 14px;
  text-align: center;
  max-width: 300px;
}
</style>
