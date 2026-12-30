import { apiRequest } from './apiClient';

export const conversationService = {
  list(page = 0, size = 20) {
    return apiRequest(`/conversations?page=${page}&size=${size}`);
  },

  create(title) {
    return apiRequest('/conversations', {
      method: 'POST',
      body: title ? { title } : {},
    });
  },

  rename(id, title) {
    return apiRequest(`/conversations/${id}`, {
      method: 'PATCH',
      body: { title },
    });
  },

  remove(id) {
    return apiRequest(`/conversations/${id}`, {
      method: 'DELETE',
    });
  },

  getMessages(id, page = 0, size = 50) {
    return apiRequest(`/conversations/${id}/messages?page=${page}&size=${size}`);
  },
};
