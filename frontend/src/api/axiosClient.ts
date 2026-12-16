import { clearSession, currentToken } from './session';
import axios, { AxiosInstance, InternalAxiosRequestConfig, AxiosResponse, AxiosError } from 'axios';

const axiosClient: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 10000,
});

// Request Interceptor
axiosClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = currentToken();
    if (token && !['/api/users/google', '/api/users/login', '/api/users/register',
      '/api/users/forgot-password', '/api/users/reset-password', '/api/users/verify-email'].includes(config.url ?? '')) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error: AxiosError) => {
    return Promise.reject(error);
  }
);

// Response Interceptor
axiosClient.interceptors.response.use(
  (response: AxiosResponse) => {
    return response.data;
  },
  (error: AxiosError) => {
    if (error.response?.status === 401 && error.config?.headers?.Authorization === `Bearer ${localStorage.getItem('token')}`) {
      // Xử lý logout khi token hết hạn
      clearSession();
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

export default axiosClient;
