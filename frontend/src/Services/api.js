import axios from 'axios';
import { clearAuthSession, getToken } from '../Utils/auth';

const PUBLIC_AUTH_PATHS = ['/user/login', '/user/register'];

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL,
});

api.interceptors.request.use(
  (config) => {
    const token = getToken();
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const requestUrl = error.config?.url || '';
    const isPublicAuthRequest = PUBLIC_AUTH_PATHS.some((path) => requestUrl.includes(path));
    const isWrongCurrentPassword =
      requestUrl.includes('/user/update-pwd') &&
      error.response?.data?.message === 'Password update denied';

    if (error.response?.status === 401 && !isPublicAuthRequest && !isWrongCurrentPassword) {
      const authHeader =
        error.config?.headers?.Authorization || error.config?.headers?.authorization;
      const requestToken =
        typeof authHeader === 'string' && authHeader.startsWith('Bearer ')
          ? authHeader.slice(7)
          : null;
      const currentToken = getToken();
      const matchesCurrentSession = !requestToken || (currentToken && requestToken === currentToken);

      if (matchesCurrentSession) {
        clearAuthSession();
        if (window.location.pathname !== '/login') {
          window.location.replace('/login');
        }
      }
    }

    return Promise.reject(error);
  }
);

export default api;
