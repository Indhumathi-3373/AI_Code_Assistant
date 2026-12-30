import { createContext, useContext, useState, useCallback, useEffect } from 'react';
import { conversationService } from '../services/conversationService';
import { chatService } from '../services/chatService';
import { useAuth } from './AuthContext';

const ConversationContext = createContext(null);

export function ConversationProvider({ children }) {
  const { user } = useAuth();
  const [conversations, setConversations] = useState([]);
  const [page, setPage] = useState(0);
  const [hasMore, setHasMore] = useState(false);
  const [loadingList, setLoadingList] = useState(false);

  const [activeConversationId, setActiveConversationId] = useState(null);
  const [messages, setMessages] = useState([]);
  const [messagesPage, setMessagesPage] = useState(0);
  const [hasMoreMessages, setHasMoreMessages] = useState(false);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const [focusCounter, setFocusCounter] = useState(0);

  const loadConversations = useCallback(async (nextPage = 0, append = false) => {
    setLoadingList(true);
    try {
      const data = await conversationService.list(nextPage, 20);
      setConversations((prev) => (append ? [...prev, ...data.items] : data.items));
      setPage(data.page);
      setHasMore(Boolean(data.hasNext));
    } catch (err) {
      setError(err.message || 'Could not load conversations.');
    } finally {
      setLoadingList(false);
    }
  }, []);

  useEffect(() => {
    if (user) {
      loadConversations(0, false);
    } else {
      setConversations([]);
      setActiveConversationId(null);
      setMessages([]);
      setMessagesPage(0);
      setHasMoreMessages(false);
      setError('');
      setHasMore(false);
    }
  }, [user, loadConversations]);

  const startNewChat = useCallback(() => {
    setActiveConversationId(null);
    setMessages([]);
    setMessagesPage(0);
    setHasMoreMessages(false);
    setError('');
    setFocusCounter((c) => c + 1);
  }, []);

  const selectConversation = useCallback(async (conversationId) => {
    setActiveConversationId(conversationId);
    setError('');
    setLoadingMessages(true);
    try {
      const data = await conversationService.getMessages(conversationId, 0, 50);
      setMessages(data.items || []);
      setMessagesPage(data.page || 0);
      setHasMoreMessages(Boolean(data.hasNext));
    } catch (err) {
      setError(err.message || 'Could not load conversation messages.');
      setMessages([]);
      setHasMoreMessages(false);
    } finally {
      setLoadingMessages(false);
    }
  }, []);

  const loadMoreMessages = useCallback(async () => {
    if (!activeConversationId || !hasMoreMessages || loadingMessages) return;
    setLoadingMessages(true);
    try {
      const nextPage = messagesPage + 1;
      const data = await conversationService.getMessages(activeConversationId, nextPage, 50);
      setMessages((prev) => {
        const seen = new Set(prev.map((m) => m.id));
        const additions = (data.items || []).filter((m) => !seen.has(m.id));
        return [...prev, ...additions];
      });
      setMessagesPage(data.page || nextPage);
      setHasMoreMessages(Boolean(data.hasNext));
    } catch (err) {
      setError(err.message || 'Could not load additional messages.');
    } finally {
      setLoadingMessages(false);
    }
  }, [activeConversationId, hasMoreMessages, loadingMessages, messagesPage]);

  const renameConversation = useCallback(async (conversationId, title) => {
    const updated = await conversationService.rename(conversationId, title);
    setConversations((prev) =>
      prev.map((conv) => (conv.id === conversationId ? updated : conv))
    );
    return updated;
  }, []);

  const deleteConversation = useCallback(async (conversationId) => {
    await conversationService.remove(conversationId);
    setConversations((prev) => prev.filter((conv) => conv.id !== conversationId));
    if (activeConversationId === conversationId) {
      setActiveConversationId(null);
      setMessages([]);
      setMessagesPage(0);
      setHasMoreMessages(false);
    }
  }, [activeConversationId]);

  const sendMessage = useCallback(async (text) => {
    const trimmed = text.trim();
    if (!trimmed || sending) return false;

    setSending(true);
    setError('');
    const optimisticId = `temp-${Date.now()}`;
    const optimisticMsg = {
      id: optimisticId,
      conversationId: activeConversationId,
      role: 'USER',
      content: trimmed,
      createdAt: new Date().toISOString(),
      pending: true,
    };
    setMessages((prev) => [...prev, optimisticMsg]);

    try {
      const exchange = await chatService.sendMessage({
        conversationId: activeConversationId,
        message: trimmed,
      });

      setActiveConversationId(exchange.conversation.id);
      setMessages((prev) => [
        ...prev.filter((m) => m.id !== optimisticId),
        exchange.userMessage,
        exchange.assistantMessage,
      ]);

      setConversations((prev) => {
        const filtered = prev.filter((c) => c.id !== exchange.conversation.id);
        return [exchange.conversation, ...filtered];
      });
      return true;
    } catch (err) {
      setMessages((prev) => prev.filter((m) => m.id !== optimisticId));
      setError(err.message || 'Failed to get a response from CodeMentor AI.');
      return false;
    } finally {
      setSending(false);
    }
  }, [activeConversationId, sending]);

  return (
    <ConversationContext.Provider
      value={{
        conversations,
        hasMore,
        loadingList,
        activeConversationId,
        messages,
        hasMoreMessages,
        loadingMessages,
        sending,
        error,
        focusCounter,
        clearError: () => setError(''),
        loadMoreConversations: () => loadConversations(page + 1, true),
        loadMoreMessages,
        startNewChat,
        selectConversation,
        renameConversation,
        deleteConversation,
        sendMessage,
      }}
    >
      {children}
    </ConversationContext.Provider>
  );
}

export function useConversations() {
  const ctx = useContext(ConversationContext);
  if (!ctx) {
    throw new Error('useConversations must be used inside ConversationProvider');
  }
  return ctx;
}
