import { apiRequest, refreshAccessToken, setAccessToken } from './apiClient';

export const authService = {
  async register({ username, email, password }) {
    const data = await apiRequest(
      '/auth/register',
      { method: 'POST', body: { username, email, password } },
      { skipAuthRefresh: true }
    );
    setAccessToken(data.accessToken);
    return data;
  },

  async login({ identifier, password }) {
    const data = await apiRequest(
      '/auth/login',
      { method: 'POST', body: { identifier, password } },
      { skipAuthRefresh: true }
    );
    setAccessToken(data.accessToken);
    return data;
  },

  async restoreSession() {
    return refreshAccessToken();
  },

  async logout() {
    try {
      await apiRequest('/auth/logout', { method: 'POST' }, { skipAuthRefresh: true });
    } finally {
      setAccessToken(null);
    }
  },
};
