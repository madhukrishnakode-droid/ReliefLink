import axios from 'axios';

export const TOKEN_STORAGE_KEY = 'relieflink_token';
export const USER_STORAGE_KEY = 'relieflink_user';

const axiosClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

axiosClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

axiosClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const requestUrl = error?.config?.url || '';
    if (status === 401 && !requestUrl.includes('/api/auth/')) {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(USER_STORAGE_KEY);
      window.dispatchEvent(new CustomEvent('relieflink:unauthorized'));
    }
    return Promise.reject(error);
  }
);

/**
 * Extracts a human-readable error message and HTTP status from an Axios error.
 */
export function extractApiError(error, statusHints = {}) {
  if (!error) {
    return { status: null, message: 'An unexpected error occurred.' };
  }

  if (!error.response) {
    return {
      status: null,
      message: 'Unable to reach the server. Verify the backend is running on port 8080.',
    };
  }

  const { status, data } = error.response;
  let detail = '';

  if (typeof data === 'string' && data.trim()) {
    detail = data.trim();
  } else if (data && typeof data === 'object') {
    if (Array.isArray(data.errors) && data.errors.length > 0) {
      detail = data.errors
        .map((err) => (typeof err === 'string' ? err : err.defaultMessage || err.message || JSON.stringify(err)))
        .join('; ');
    } else {
      detail = data.message || data.error || data.detail || '';
    }
  }

  const hint = statusHints[status];
  const fallbackByStatus = {
    400: 'Invalid request data. Please review the form fields.',
    401: 'Authentication failed or session expired. Please sign in again.',
    403: 'Access denied (403 Forbidden). Your current account role is not authorized for this action.',
    404: 'Requested resource was not found.',
    409: 'Conflict (409). The operation conflicts with the current state or remaining quantity.',
    422: 'Validation failed (422 Unprocessable Entity). Check quantity limits or delivery preconditions.',
    500: 'Server error (500). Please check backend logs.',
  };

  const message = detail
    ? hint && !detail.toLowerCase().includes(hint.toLowerCase())
      ? `${detail} (${hint})`
      : detail
    : hint || fallbackByStatus[status] || `Request failed with status ${status}.`;

  return { status, message };
}

export default axiosClient;
