import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios';

const TOKEN_KEY = 'cms_token';
const REFRESH_KEY = 'cms_refresh_token';

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string | null) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

export function getRefreshToken(): string | null {
  return localStorage.getItem(REFRESH_KEY);
}

export function setRefreshToken(token: string | null) {
  if (token) {
    localStorage.setItem(REFRESH_KEY, token);
  } else {
    localStorage.removeItem(REFRESH_KEY);
  }
}

export function clearSession() {
  setToken(null);
  setRefreshToken(null);
  localStorage.removeItem('cms_user');
}

// Single origin in dev thanks to the Vite proxy; in prod point VITE_API_BASE_URL
// at the backend.
export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
});

api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

/** Endpoints that must never trigger a refresh-and-retry cycle. */
const AUTH_PATHS = ['/api/auth/login', '/api/auth/refresh', '/api/auth/register'];

function redirectToLogin() {
  clearSession();
  if (!window.location.pathname.startsWith('/login')) {
    window.location.href = '/login';
  }
}

// One refresh at a time: concurrent 401s queue behind the first attempt rather
// than each burning a refresh token and tripping the reuse detection.
let refreshInFlight: Promise<string> | null = null;

async function refreshAccessToken(): Promise<string> {
  const refreshToken = getRefreshToken();
  if (!refreshToken) {
    throw new Error('No refresh token');
  }

  const { data } = await axios.post(
    `${import.meta.env.VITE_API_BASE_URL ?? ''}/api/auth/refresh`,
    { refreshToken },
  );
  setToken(data.token);
  setRefreshToken(data.refreshToken);
  return data.token as string;
}

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const original = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined;

    const isAuthCall = original?.url ? AUTH_PATHS.some((p) => original.url!.includes(p)) : false;
    const canRetry =
      error.response?.status === 401 && original && !original._retried && !isAuthCall && getRefreshToken();

    if (canRetry) {
      original._retried = true;
      try {
        refreshInFlight = refreshInFlight ?? refreshAccessToken().finally(() => {
          refreshInFlight = null;
        });
        const token = await refreshInFlight;
        original.headers.Authorization = `Bearer ${token}`;
        return api(original);
      } catch {
        redirectToLogin();
        return Promise.reject(error);
      }
    }

    if (error.response?.status === 401) {
      redirectToLogin();
    }
    return Promise.reject(error);
  },
);

/** Extracts a human-readable message from an Axios error. */
export function errorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as { message?: string; error?: string } | undefined;
    return data?.message || data?.error || err.message;
  }
  return err instanceof Error ? err.message : 'Unexpected error';
}

/**
 * Fetches a protected binary endpoint (PDF, attachment) and opens it in a new
 * tab. A plain link cannot carry the Authorization header, so the bytes are
 * pulled through axios and handed to the browser as an object URL.
 */
export async function openProtectedFile(url: string) {
  const response = await api.get(url, { responseType: 'blob' });
  const blobUrl = URL.createObjectURL(response.data as Blob);
  window.open(blobUrl, '_blank', 'noopener');
  // Give the new tab time to claim the URL before releasing it.
  setTimeout(() => URL.revokeObjectURL(blobUrl), 60_000);
}
