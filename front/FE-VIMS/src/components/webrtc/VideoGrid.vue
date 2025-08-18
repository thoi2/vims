<script setup>
import { computed, ref } from 'vue';
import VideoComponent from './VideoComponent.vue';

const props = defineProps({
  videoTracks: {
    type: Array,
    default: () => []
  },
  activeSpeakers: {
    type: Set,
    default: () => new Set()
  },
  room: Object,
  participantName: String,
  remoteTracksMap: Map,
  allVideoTracks: Array,
  layoutMode: {
    type: String,
    default: 'top-bottom'
  }
});

const emit = defineEmits(['update-main-video']);

// 페이지네이션 상태
const currentPage = ref(0);
const itemsPerPage = 4;

// 전체 비디오 트랙들
const allGridTracks = computed(() => {
  return props.videoTracks || [];
});

// 총 페이지 수 계산
const totalPages = computed(() => {
  return Math.max(1, Math.ceil(allGridTracks.value.length / itemsPerPage));
});
// 현재 페이지의 비디오 트랙들
const gridVideoTracks = computed(() => {
  const startIndex = currentPage.value * itemsPerPage;
  const endIndex = startIndex + itemsPerPage;
  const tracks = allGridTracks.value.slice(startIndex, endIndex);

  console.log('📊 [VideoGrid] Grid tracks for page', currentPage.value, ':',
      tracks.map(t => ({ participant: t?.participantIdentity, sid: t?.track?.sid })));

  return tracks.filter(track => track); // null 제거
});

// 현재 페이지의 실제 참가자 수
const currentPageCount = computed(() => {
  return gridVideoTracks.value.length;
});

// ✅ 페이지네이션 표시 여부 (화살표만)
const showPagination = computed(() => {
  return totalPages.value > 1;
});

// ✅ 이전/다음 페이지 가능 여부
const canGoPrev = computed(() => {
  return currentPage.value > 0;
});

const canGoNext = computed(() => {
  return currentPage.value < totalPages.value - 1;
});

// 그리드 레이아웃 클래스
const gridLayoutClass = computed(() => {
  const count = currentPageCount.value;
  const mode = props.layoutMode;

  if (mode === 'left-right') {
    return `vertical-layout count-${count}`;
  } else {
    return `horizontal-single-row count-${count}`;
  }
});

// 페이지 변경 함수들
function nextPage() {
  if (canGoNext.value) {
    currentPage.value++;
    console.log('➡️ Next page:', currentPage.value + 1);
  }
}

function prevPage() {
  if (canGoPrev.value) {
    currentPage.value--;
    console.log('⬅️ Previous page:', currentPage.value + 1);
  }
}
function handleVideoDoubleClick(track, participant, isLocal, positionInfo) {
  console.log('🖱️ [VideoGrid] Video double-clicked:', {
    participantIdentity: participant,
    trackSid: track?.sid,
    trackSource: track?.source,
    isLocal: isLocal,
    isScreenShare: positionInfo?.isScreenShare,
    positionInfo: positionInfo
  });
  emit('update-main-video', track, participant, isLocal, {
    gridIndex: positionInfo?.gridIndex || 0,
    absoluteIndex: positionInfo?.absoluteIndex || 0,
    currentPage: currentPage.value,
    isScreenShare: positionInfo?.isScreenShare || track?.source === 'screen-share'
  });
}
</script>

<template>
  <div class="video-grid-container">
    <!-- ✅ 왼쪽 화살표 (이전 페이지) -->
    <button
        v-if="showPagination"
        @click="prevPage"
        :disabled="!canGoPrev"
        :class="['nav-arrow', 'nav-arrow-left', { 'disabled': !canGoPrev }]"
        title="이전 페이지"
    >
      <i class="fas fa-chevron-left"></i>
    </button>

    <!-- ✅ 비디오 그리드 - 완전 여백 제거 -->
    <div :class="['video-grid', gridLayoutClass, `layout-${layoutMode}`]">
      <div
          v-for="(trackInfo, index) in gridVideoTracks"
          :key="trackInfo.key"
          class="video-item"
      >
        <VideoComponent
            :track="trackInfo.track"
            :participantIdentity="trackInfo.participantIdentity"
            :isLocal="trackInfo.isLocal"
            :isScreenShare="trackInfo.isScreenShare"
            :isSpeaking="activeSpeakers.has(trackInfo.participantIdentity)"
            :isMainVideo="false"
            @update-main-video="(track, participant, isLocal, positionInfo) => handleVideoDoubleClick(track, participant, isLocal, positionInfo)"
        />
      </div>
    </div>

    <!-- ✅ 오른쪽 화살표 (다음 페이지) -->
    <button
        v-if="showPagination"
        @click="nextPage"
        :disabled="!canGoNext"
        :class="['nav-arrow', 'nav-arrow-right', { 'disabled': !canGoNext }]"
        title="다음 페이지"
    >
      <i class="fas fa-chevron-right"></i>
    </button>

    <!-- ✅ 페이지 인디케이터 (하단 중앙) -->
    <div v-if="showPagination" class="page-indicator">
      <span>{{ currentPage + 1 }} / {{ totalPages }}</span>
    </div>
  </div>
</template>
<style scoped>
.video-grid-container {
  position: relative;
  display: flex;
  align-items: center;
  height: calc(100% - 200px); /* 높이를 20px 더 줄여서 테두리가 보이도록 */
  width: 100%;
  margin-top: 10px; /* 상단 여백을 20px 늘려서 아래 모서리 위치 고정 */
  padding: 0;
  overflow: hidden;
  background-color: #1a1a1a !important;
}

.video-grid {
  flex: 1;
  display: flex;
  width: 100%;
  height: calc(100% - 20px); /* 컨테이너에서 이미 높이 조정했으므로 여백 줄임 */
  gap: 1px; /* 비디오 간 간격을 늘려서 테두리가 더 잘 보이도록 */
  padding: 0px; /* 전체 여백 추가로 테두리가 잘리지 않도록 */
  margin-bottom: 0; /* control-panel과의 간격은 container에서 처리 */
  align-items: stretch;
  justify-content: stretch;
  overflow: hidden;
  background-color: #1a1a1a;
}

/* ✅ 화살표 z-index 최고 우선순위 */
.nav-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 35px;
  height: 50px;
  border: none;
  background-color: rgba(0, 0, 0, 0.8);
  color: white;
  cursor: pointer;
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 20; /* ✅ 최고 우선순위 */
  transition: all 0.3s ease;
}

.nav-arrow-left {
  left: 2px;
  border-radius: 0 6px 6px 0;
}

.nav-arrow-right {
  right: 2px;
  border-radius: 6px 0 0 6px;
}

.nav-arrow:hover:not(.disabled) {
  background-color: rgba(0, 123, 255, 0.9);
  transform: translateY(-50%) scale(1.05);
}

.nav-arrow.disabled {
  background-color: rgba(0, 0, 0, 0.3);
  color: #666;
  cursor: not-allowed;
}

.page-indicator {
  position: absolute;
  bottom: 4px;
  left: 50%;
  transform: translateX(-50%);
  background-color: rgba(0, 0, 0, 0.8);
  color: white;
  padding: 2px 8px;
  border-radius: 8px;
  font-size: 10px;
  font-weight: bold;
  z-index: 15;
}

/* 기존 레이아웃 */
.horizontal-single-row {
  flex-direction: row;
  flex-wrap: nowrap;
  align-items: stretch;
  justify-content: stretch;
  background-color: #1a1a1a;
}

.vertical-layout {
  flex-direction: column;
  align-items: stretch;
  justify-content: stretch;
  background-color: #1a1a1a;
}

.horizontal-single-row.count-1 .video-item {
  width: 100%;
  height: 100%;
  flex-shrink: 0; /* 크기 축소 방지 */
  flex-grow: 0; /* 크기 확장 방지 */
  min-width: 100%; /* 최소 너비 고정 */
  max-width: 100%; /* 최대 너비 고정 */
  margin-bottom: 10px;
  padding-right: 2px;
}
.horizontal-single-row.count-2 .video-item {
  width: 50%;
  height: 100%;
  flex-shrink: 0; /* 크기 축소 방지 */
  flex-grow: 0; /* 크기 확장 방지 */
  min-width: 50%; /* 최소 너비 고정 */
  max-width: 50%; /* 최대 너비 고정 */
}
.horizontal-single-row.count-3 .video-item {
  width: 33.333%;
  height: 100%;
  flex-shrink: 0; /* 크기 축소 방지 */
  flex-grow: 0; /* 크기 확장 방지 */
  min-width: 33.333%; /* 최소 너비 고정 */
  max-width: 33.333%; /* 최대 너비 고정 */
}
.horizontal-single-row.count-4 .video-item {
  width: 25%;
  height: 100%;
  flex-shrink: 0; /* 크기 축소 방지 */
  flex-grow: 0; /* 크기 확장 방지 */
  min-width: 25%; /* 최소 너비 고정 */
  max-width: 25%; /* 최대 너비 고정 */
  margin-top: -1px !important;
  background-color: #1a1a1a;

}

/* ✅ 가로 배치시 비디오 내용 최적화 - 화면 비율 유지하면서 중앙 배치 */
.horizontal-single-row .video-item .video-container video {
  object-fit: contain !important; /* cover → contain으로 변경하여 화면 비율 유지 */
  object-position: center center !important; /* 중앙 기준으로 배치 */
}

/* ✅ 4개 비디오일 때도 화면 비율 유지하면서 중앙 배치 */
.horizontal-single-row.count-4 .video-item .video-container video {
  object-fit: contain !important; /* 화면 비율 유지 */
  object-position: center center !important; /* 중앙 기준으로 배치 */
}

.vertical-layout.count-1 .video-item { width: 100%; height: 100%; }
.vertical-layout.count-2 .video-item { width: 100%; height: 50%; }
.vertical-layout.count-3 .video-item { width: 100%; height: 33.333%; }
.vertical-layout.count-4 .video-item { width: 100%; height: 25%; }

/* ✅ 비디오 아이템 개선 */
.video-item {
  flex-shrink: 0;
  border-radius: 6px; /* 테두리 반지름 약간 증가 */
  overflow: hidden;
  background-color: #2a2a2a !important;
  position: relative;
  margin: 0;
  padding: 0;
  cursor: pointer;
  transition: all 0.3s ease;
  border: 3px solid rgba(255, 255, 255, 0.1); /* 기본 테두리를 약간 보이게 */
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.3); /* 그림자 추가로 테두리 강조 */
}

.video-item.clickable-item:hover {
  transform: scale(1.01); /* 스케일을 약간 줄여서 테두리가 잘리지 않도록 */
  border-color: #0088aa;
  box-shadow: 0 4px 15px rgba(0, 136, 170, 0.4); /* 호버시 그림자 강화 */
}

.video-item.screen-share-item {
  border-color: #667eea;
}

.video-item.screen-share-item:hover {
  border-color: #4f46e5;
  box-shadow: 0 2px 15px rgba(102, 126, 234, 0.4);
}

/* ✅ 클릭 오버레이 - 전체 영역 덮기 */
.click-overlay {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0);
  transition: background 0.3s ease;
  cursor: pointer;
  margin-bottom: 10px;
}

.video-item:hover .click-overlay {
  background: rgba(0, 0, 0, 0.3);
}

.double-click-guide {
  opacity: 0;
  transition: opacity 0.3s ease;
  background: rgba(0, 0, 0, 0.8);
  color: white;
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 11px;
  font-weight: bold;
  text-align: center;
  display: flex;
  align-items: center;
  gap: 4px;
}

.video-item:hover .double-click-guide {
  opacity: 1;
}

.guide-icon {
  font-size: 14px;
}

.guide-text {
  font-size: 10px;
}

/* ✅ 화면공유 배지 */
.screen-share-badge {
  position: absolute;
  top: 8px;
  left: 8px;
  background: rgba(102, 126, 234, 0.9);
  color: white;
  padding: 4px 8px;
  border-radius: 12px;
  font-size: 10px;
  font-weight: bold;
  display: flex;
  align-items: center;
  gap: 4px;
  z-index: 12;
}

/* ✅ 위치 표시 (디버깅용) */
.position-indicator {
  position: absolute;
  top: 8px;
  right: 8px;
  background: rgba(255, 0, 0, 0.7);
  color: white;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 10px;
  font-weight: bold;
  z-index: 13;

}

/* 반응형 */
@media (max-width: 800px) {
  .nav-arrow {
    width: 30px;
    height: 40px;
    font-size: 14px;
  }

  .page-indicator {
    font-size: 9px;
    padding: 1px 6px;
    bottom: 2px;
  }
}

@media (max-width: 480px) {
  .nav-arrow {
    display: none;
  }

  .page-indicator {
    bottom: 1px;
    font-size: 8px;
    padding: 1px 4px;
  }

  .position-indicator {
    width: 16px;
    height: 16px;
    font-size: 8px;
  }
}
</style>
