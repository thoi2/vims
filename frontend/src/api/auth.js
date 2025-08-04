import axios from 'axios';

const API_BASE_URL = 'http://localhost:8080/api';

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000, // 15초 타임아웃
});

apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    console.log('API Request:', config.method?.toUpperCase(), config.url, config.data || config.params);
    return config;
  },
  (error) => {
    console.error('Request interceptor error:', error);
    return Promise.reject(error);
  }
);

apiClient.interceptors.response.use(
  (response) => {
    console.log('API Response:', response.status, response.config.url, response.data);
    return response;
  },
  (error) => {
    console.error('API Response Error:', {
      status: error.response?.status,
      statusText: error.response?.statusText,
      url: error.config?.url,
      data: error.response?.data,
      message: error.message
    });
    return Promise.reject(error);
  }
);

export const authAPI = {
  // Health check for backend server
  healthCheck: () => {
    return apiClient.get('/health');
  },

  login: (credentials) => {
    return apiClient.post('/auth/login', credentials);
  },

  signup: (userData) => {
    return apiClient.post('/auth/signup', userData);
  },

  sendVerificationCode: (email) => {
    return apiClient.post(`/auth/send-code?email=${encodeURIComponent(email)}`);
  },

  verifyCode: (email, code) => {
    return apiClient.post(`/auth/verify-code?email=${encodeURIComponent(email)}&code=${encodeURIComponent(code)}`);
  },

  googleLogin: (code) => {
    return apiClient.get(`/oauth/google/login?code=${code}`);
  },

  logout: () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
  },

  getCurrentUser: () => {
    const user = localStorage.getItem('user');
    return user ? JSON.parse(user) : null;
  },

  isAuthenticated: () => {
    return !!localStorage.getItem('token');
  },

  // Helper method to validate email format
  validateEmail: (email) => {
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    return emailRegex.test(email);
  },

  // Helper method to validate password strength
  validatePassword: (password) => {
    return password.length >= 8;
  },

  // Helper method to validate username
  validateUsername: (username) => {
    return username.length >= 2 && username.length <= 20;
  }
};

export default apiClient;