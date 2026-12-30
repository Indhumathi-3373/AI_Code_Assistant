import { apiRequest } from './apiClient';

export const chatService = {
  sendMessage({ conversationId = null, message }) {
    return apiRequest('/chat', {
      method: 'POST',
      body: { conversationId, message },
    });
  },
};
