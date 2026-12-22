import apiClient from './apiClient';
import { getStoredToken } from 'app/core/auth/tokenStorage';
import { Path } from 'app/core/router/paths';
import { notifyError } from 'app/common/utils/notify';
import store, { history } from 'app/store';
import { clearAuth } from 'app/store/auth/actions';

/** 登入流程（帳密、OTP）自己處理 401，不視為登入逾時 */
const AUTH_URL_PREFIX = '/api/auth/';
const API_TOKEN = process.env.REACT_APP_API_TOKEN;

apiClient.interceptors.request.use((config) => {
  config.headers = config.headers ?? {};
  if (API_TOKEN) {
    config.headers.Authorization = `Bearer ${API_TOKEN}`;
  }
  const token = getStoredToken();
  if (token) {
    config.headers.AUTO_Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const url: string = error?.config?.url || '';
    if (status === 401 && !url.includes(AUTH_URL_PREFIX)) {
      store.dispatch(clearAuth());
      notifyError('登入逾時，請重新登入');
      history.push(Path.LOGIN);
    }
    return Promise.reject(error);
  }
);
