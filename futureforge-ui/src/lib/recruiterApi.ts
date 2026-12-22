import axios, { type InternalAxiosRequestConfig } from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080';

const RECRUITER_ACCESS_KEY = 'recruiterAccessToken';
const RECRUITER_REFRESH_KEY = 'recruiterRefreshToken';

/**
 * Fully isolated Axios client and token storage for the Recruiter Portal.
 * Never reads or writes Student Workspace tokens (`accessToken` / `refreshToken`).
 */
export const recruiterApi = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

export const getRecruiterAccessToken = () => localStorage.getItem(RECRUITER_ACCESS_KEY);

export const setRecruiterAuthTokens = (accessToken: string, refreshToken?: string | null) => {
  localStorage.setItem(RECRUITER_ACCESS_KEY, accessToken);
  if (refreshToken) {
    localStorage.setItem(RECRUITER_REFRESH_KEY, refreshToken);
  }
};

export const clearRecruiterAuthTokens = () => {
  localStorage.removeItem(RECRUITER_ACCESS_KEY);
  localStorage.removeItem(RECRUITER_REFRESH_KEY);
};

interface RetryableConfig extends InternalAxiosRequestConfig {
  _retry?: boolean;
}

let recruiterRefreshPromise: Promise<string | null> | null = null;

async function refreshRecruiterToken(): Promise<string | null> {
  const storedRefresh = localStorage.getItem(RECRUITER_REFRESH_KEY);
  if (!storedRefresh) return null;

  if (!recruiterRefreshPromise) {
    recruiterRefreshPromise = axios
      .post<{ data?: { token?: string; refreshToken?: string } }>(
        `${API_BASE_URL}/api/auth/refresh`,
        { refreshToken: storedRefresh },
        { headers: { 'Content-Type': 'application/json' } }
      )
      .then((res) => {
        const nextAccess = res.data?.data?.token;
        const nextRefresh = res.data?.data?.refreshToken;
        if (!nextAccess) return null;
        setRecruiterAuthTokens(nextAccess, nextRefresh);
        return nextAccess;
      })
      .catch(() => null)
      .finally(() => {
        recruiterRefreshPromise = null;
      });
  }

  return recruiterRefreshPromise;
}

recruiterApi.interceptors.request.use(
  (config) => {
    const token = getRecruiterAccessToken();
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

recruiterApi.interceptors.response.use(
  (response) => response,
  async (error: unknown) => {
    if (!axios.isAxiosError(error) || error.response?.status !== 401) {
      return Promise.reject(error);
    }

    const originalRequest = error.config as RetryableConfig | undefined;
    if (originalRequest && !originalRequest._retry) {
      originalRequest._retry = true;
      const newToken = await refreshRecruiterToken();
      if (newToken) {
        originalRequest.headers.set('Authorization', `Bearer ${newToken}`);
        return recruiterApi(originalRequest);
      }
    }

    clearRecruiterAuthTokens();
    if (window.location.pathname.startsWith('/recruiter')) {
      window.location.href = '/auth/login?portal=recruiter&expired=true';
    }
    return Promise.reject(error);
  }
);

export default recruiterApi;
