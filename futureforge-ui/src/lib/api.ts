import axios, { type InternalAxiosRequestConfig } from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';

// Create a centralized Axios instance
export const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

export const setAuthTokens = (accessToken: string, refreshToken?: string | null) => {
  localStorage.setItem('accessToken', accessToken);
  if (refreshToken) {
    localStorage.setItem('refreshToken', refreshToken);
  }
};

export const clearAuthTokens = () => {
  localStorage.removeItem('accessToken');
  localStorage.removeItem('refreshToken');
};

export function getApiErrorMessage(error: unknown, fallback: string): string {
  if (axios.isAxiosError<{ message?: string }>(error)) {
    return error.response?.data?.message || error.message || fallback;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}

interface RetryableRequestConfig extends InternalAxiosRequestConfig {
  _retry?: boolean;
}

let refreshPromise: Promise<string | null> | null = null;

async function performSingleFlightRefresh(): Promise<string | null> {
  const storedRefresh = localStorage.getItem('refreshToken');
  if (!storedRefresh) {
    return null;
  }

  if (!refreshPromise) {
    refreshPromise = axios
      .post<{ data?: { token?: string; refreshToken?: string } }>(
        `${API_BASE_URL}/api/auth/refresh`,
        { refreshToken: storedRefresh },
        { headers: { 'Content-Type': 'application/json' } }
      )
      .then((res) => {
        const nextAccess = res.data?.data?.token;
        const nextRefresh = res.data?.data?.refreshToken;
        if (!nextAccess) {
          return null;
        }
        setAuthTokens(nextAccess, nextRefresh);
        return nextAccess;
      })
      .catch(() => null)
      .finally(() => {
        refreshPromise = null;
      });
  }

  return refreshPromise;
}

// Intercept outgoing requests to attach the Bearer token
api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken');
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Intercept incoming responses to refresh tokens silently on 401 before redirecting
api.interceptors.response.use(
  (response) => response,
  async (error: unknown) => {
    if (!axios.isAxiosError(error) || error.response?.status !== 401) {
      return Promise.reject(error);
    }

    const originalRequest = error.config as RetryableRequestConfig | undefined;
    const reqUrl = originalRequest?.url || '';
    const isAuthMutation =
      reqUrl.includes('/api/auth/login') ||
      reqUrl.includes('/api/auth/refresh') ||
      reqUrl.includes('/api/auth/verify-otp') ||
      reqUrl.includes('/api/auth/reset-password');

    if (originalRequest && !originalRequest._retry && !isAuthMutation) {
      originalRequest._retry = true;
      const newAccessToken = await performSingleFlightRefresh();
      if (newAccessToken) {
        originalRequest.headers.set('Authorization', `Bearer ${newAccessToken}`);
        return api(originalRequest);
      }
    }

    if (!isAuthMutation) {
      clearAuthTokens();
      const path = window.location.pathname;
      if (!path.startsWith('/auth') && path !== '/forgot-password') {
        window.location.href = '/auth/login?expired=true';
      }
    }

    return Promise.reject(error);
  }
);

export default api;
