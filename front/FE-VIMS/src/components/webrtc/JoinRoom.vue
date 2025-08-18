<script setup>
import { ref, onMounted } from 'vue';
import { Room } from 'livekit-client';
import { useAuthStore } from '@/stores/auth';

const emit = defineEmits(['room-joined']);

const participantName = ref('');
const roomName = ref('');
const isConnecting = ref(false);
const error = ref('');

// Pinia store 사용
const authStore = useAuthStore();

// 서버 설정
const LIVEKIT_URL = import.meta.env.VITE_LIVEKIT_URL;

onMounted(() => {
  generateFormValues();
});

function generateFormValues() {
  roomName.value = 'Test Room';
  participantName.value = 'Participant' + Math.floor(Math.random() * 100);
}

async function joinRoom() {
  const participantNameValue = participantName.value?.trim();
  const roomNameValue = roomName.value?.trim();

  if (!participantNameValue || !roomNameValue) {
    error.value = '참가자 이름과 방 이름을 입력해주세요.';
    return;
  }

  if (isConnecting.value) return;

  isConnecting.value = true;
  error.value = '';

  try {
    console.log('🎬 [JoinRoom] Creating room...');
    const room = new Room();

    // ✅ getToken 함수 호출 제거 - URL 쿼리 파라미터에서 토큰 받기
    const urlParams = new URLSearchParams(window.location.search);
    const token = urlParams.get('token');
    
    if (!token) {
      throw new Error('토큰이 필요합니다. 방 생성 또는 참여를 먼저 진행해주세요.');
    }

    console.log('🔗 [JoinRoom] Connecting to room...');
    await room.connect(LIVEKIT_URL, token);

    console.log('📹 [JoinRoom] Enabling camera and microphone...');
    await room.localParticipant.enableCameraAndMicrophone();

    // 트랙 발행 대기
    await waitForTracksPublished(room);

    console.log('🎉 [JoinRoom] Success! Emitting room-joined...');

    emit('room-joined', {
      room: room,
      participantName: participantNameValue,
      roomName: roomNameValue,
      timestamp: Date.now()
    });

    // ✅ RoomEntry.vue로 토큰과 함께 이동
    const params = new URLSearchParams({
      roomcode: roomNameValue,
      token: token,
      participantName: participantNameValue,
      isGuest: (!authStore.accessToken).toString()
    })
    
    window.location.href = `/room-entry?${params.toString()}`

  } catch (err) {
    console.error('❌ [JoinRoom] Join failed:', err);
    error.value = '방 입장에 실패했습니다: ' + err.message;
  } finally {
    isConnecting.value = false;
  }
}

async function waitForTracksPublished(room) {
  return new Promise((resolve) => {
    const checkTracks = () => {
      const videoTracks = room.localParticipant.videoTrackPublications;
      const audioTracks = room.localParticipant.audioTrackPublications;

      if (videoTracks?.size > 0 && audioTracks?.size > 0) {
        console.log('✅ [JoinRoom] All tracks published');
        resolve();
        return true;
      }
      return false;
    };

    if (checkTracks()) return;

    const onTrackPublished = () => {
      if (checkTracks()) {
        room.localParticipant.off('trackPublished', onTrackPublished);
      }
    };

    room.localParticipant.on('trackPublished', onTrackPublished);

    setTimeout(() => {
      room.localParticipant.off('trackPublished', onTrackPublished);
      resolve();
    }, 3000);
  });
}

// ✅ getToken 함수 삭제 - 더 이상 필요하지 않음
</script>

<template>
  <div class="join-room-container">
    <div class="join-form">
      <h1>Join a Video Room</h1>

      <form @submit.prevent="joinRoom">
        <div class="form-group">
          <label>Participant:</label>
          <input
              v-model="participantName"
              type="text"
              required
              :disabled="isConnecting"
              placeholder="참가자 이름을 입력하세요"
          />
        </div>

        <div class="form-group">
          <label>Room:</label>
          <input
              v-model="roomName"
              type="text"
              required
              :disabled="isConnecting"
              placeholder="방 이름을 입력하세요"
          />
        </div>

        <button
            type="submit"
            :disabled="isConnecting"
            class="join-button"
        >
          {{ isConnecting ? 'Joining...' : 'Join!' }}
        </button>
      </form>

      <div v-if="error" class="error-message">
        {{ error }}
      </div>
    </div>
  </div>
</template>


<style scoped>
.join-room-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #19181B;
}

.join-form {
  background: #061E5D;
  padding: 2rem;
  border-radius: 12px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.1);
  min-width: 400px;
}

h1 {
  text-align: center;
  margin-bottom: 1rem;
  color: #FFFFFF;
  font-family: Oleo Script;
  font-weight: 400;
  font-size: 48px;
}

.form-group {
  margin-bottom: 1rem;
}

label {
  display: block;
  margin-bottom: 0.5rem;
  font-weight: bold;
  color: #FFFFFF;
  text-align: center;
}

input {
  width: 100%;
  padding: 0.75rem;
  border: 2px solid #ddd;
  border-radius: 6px;
  font-size: 1rem;
  background-color: #000434;
}

input:focus {
  border-color: #0088aa;
  outline: none;
}

.join-button {
  width: 100%;
  padding: 1rem;
  background-color: #583ED2;
  color: white;
  border: none;
  border-radius: 6px;
  font-size: 1rem;
  font-weight: bold;
  cursor: pointer;
  transition: background-color 0.3s;
}

.join-button:hover:not(:disabled) {
  background-color: #218838;
}

.join-button:disabled {
  background-color: #6c757d;
  cursor: not-allowed;
}

.error-message {
  color: #dc3545;
  margin-top: 1rem;
  padding: 0.5rem;
  background-color: #f8d7da;
  border-radius: 4px;
  text-align: center;
}
</style>

