<script setup>
const props = defineProps({
  open: { type: Boolean, default: false },
  roomName: { type: String, default: '' },
  roomCode: { type: String, default: '' },
  roomLink: { type: String, default: '' }
})

const emit = defineEmits(['close', 'copy-code', 'copy-link'])
</script>

<template>
  <div v-if="open" class="share-modal-overlay" @click="emit('close')">
    <div class="share-modal" @click.stop>
      <div class="share-modal-header">
        <h3><i class="fa-solid fa-share-from-square"></i> 회의실 공유</h3>
        <button @click="emit('close')" class="close-btn">×</button>
      </div>

      <div class="share-modal-body">
        <div class="share-info">
          <div class="share-item">
            <label>회의실 이름</label>
            <div class="info-display">
              {{ roomName || '[이름 없음]' }}
            </div>
          </div>

          <div class="share-item">
            <label>참여 코드</label>
            <div class="info-display code-display">
              <span>{{ roomCode || '[코드 없음]' }}</span>
              <button @click.stop="emit('copy-code')" class="copy-btn">
                <i class="fa-regular fa-copy"></i>
              </button>
            </div>
          </div>

          <div class="share-item">
            <label>참여 링크</label>
            <div class="info-display link-display">
              <span>{{ roomLink || '[링크 생성 불가]' }}</span>
              <button @click.stop="emit('copy-link')" class="copy-btn">
                <i class="fa-regular fa-copy"></i>
              </button>
            </div>
          </div>
        </div>

        <!-- 추가 빠른 공유 영역은 필요 시 활성화 -->
        <!--
        <div class="share-actions">
          <h4>빠른 공유</h4>
          <div class="share-buttons">
            <button class="share-action-btn email">📧 이메일</button>
            <button class="share-action-btn share">📤 공유하기</button>
            <button class="share-action-btn copy">📋 링크 복사</button>
          </div>
        </div>
        -->
      </div>
    </div>
  </div>
  
</template>

<style scoped>
.share-modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.7) !important;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 2000;
}

.share-modal,
.share-modal *,
.share-modal-header,
.share-modal-header *,
.share-modal-body,
.share-modal-body *,
.share-info,
.share-info *,
.share-actions,
.share-actions * {
  opacity: 1 !important;
  visibility: visible !important;
}

.share-modal {
  background: #061e5d !important;
  color: #ffffff !important;
  border-radius: 12px;
  width: 90%;
  max-width: 500px;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.3);
}

.share-modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20px 24px;
  border-bottom: 1px solid #e9ecef;
}

.share-modal-header h3 {
  margin: 0;
  color: #ffffff !important;
  font-size: 1.2rem;
}

.close-btn {
  background: none;
  border: none;
  font-size: 24px;
  cursor: pointer;
  color: #ffffff !important;
}

.close-btn:hover {
  color: #e5e7eb !important;
}

.share-modal-body {
  padding: 24px;
}

.share-info {
  margin-bottom: 24px;
}

.share-item {
  margin-bottom: 16px;
}

.share-item label {
  display: block;
  margin-bottom: 6px;
  font-weight: 600;
  color: #ffffff !important;
  font-size: 14px;
}

.info-display {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  background-color: #000c2b !important;
  border: 1px solid #dee2e6 !important;
  border-radius: 6px;
  font-family: 'Courier New', monospace;
  color: #ffffff !important;
}

.code-display {
  border: 2px solid #007bff !important;
}

.code-display span {
  font-size: 16px;
  font-weight: bold;
  color: #007bff !important;
}

.link-display {
  font-size: 12px;
  border: 2px solid #28a745 !important;
}

.link-display span {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: #ffffff !important;
}

.copy-btn {
  background: none !important;
  border: none !important;
  cursor: pointer;
  font-size: 14px;
  padding: 4px 8px !important;
  border-radius: 4px !important;
  transition: background-color 0.2s;
  opacity: 1 !important;
}

.copy-btn:hover {
  opacity: 0.8 !important;
}

/* Font Awesome copy icon을 흰색으로 설정 */
.copy-btn .fa-regular.fa-copy {
  color: #ffffff !important;
}

/* 모든 Font Awesome copy 아이콘을 흰색으로 설정 */
.fa-regular.fa-copy,
.fa-solid.fa-copy,
.fas.fa-copy {
  color: #ffffff !important;
}

.share-actions h4 {
  margin: 0 0 12px 0;
  color: #ffffff !important;
  font-size: 14px;
}

.share-buttons {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 8px;
}

.share-action-btn {
  padding: 10px 12px;
  border: 1px solid #dee2e6 !important;
  border-radius: 6px;
  background: white !important;
  cursor: pointer;
  font-size: 12px;
  transition: all 0.2s;
  text-align: center;
  opacity: 1 !important;
}

.share-action-btn:hover {
  background-color: #f8f9fa !important;
  transform: translateY(-1px);
}

.share-action-btn.email { border-color: #dc3545 !important; color: #dc3545 !important; }
.share-action-btn.share { border-color: #28a745 !important; color: #28a745 !important; }
.share-action-btn.copy { border-color: #007bff !important; color: #007bff !important; }

@media (max-width: 768px) {
  .share-modal {
    width: 95%;
    margin: 20px;
  }

  .share-buttons {
    grid-template-columns: 1fr;
  }
}
</style>


