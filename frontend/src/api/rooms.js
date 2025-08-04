import apiClient from './auth';

export const roomsAPI = {
  createRoom: (roomData) => {
    return apiClient.post('/rooms/create', roomData);
  },

  getRoomByCode: (roomCode) => {
    return apiClient.get(`/rooms/${roomCode}`);
  },

  getOpenRooms: () => {
    return apiClient.get('/rooms/open');
  },

  getUserRooms: (hostUserId) => {
    return apiClient.get(`/rooms/user/${hostUserId}`);
  },

  searchRooms: (keyword) => {
    return apiClient.get(`/rooms/search?keyword=${encodeURIComponent(keyword)}`);
  }
};