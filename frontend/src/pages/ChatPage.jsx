import { useState, useRef, useEffect } from 'react';
import { X, Code2 } from 'lucide-react';
import AppLayout from '../layouts/AppLayout';
import WelcomeScreen from '../components/WelcomeScreen';
import MessageItem from '../components/MessageItem';
import ChatInput from '../components/ChatInput';
import { useAuth } from '../context/AuthContext';
import { useConversations } from '../context/ConversationContext';

export default function ChatPage() {
  const { user } = useAuth();
  const {
    conversations,
    activeConversationId,
    messages,
    hasMoreMessages,
    loadingMessages,
    sending,
    error,
    focusCounter,
    clearError,
    loadMoreMessages,
    sendMessage,
  } = useConversations();

  const [draft, setDraft] = useState('');
  const bottomRef = useRef(null);

  const activeConversation = conversations.find((c) => c.id === activeConversationId);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length, sending]);

  const handleSend = async (overrideText) => {
    const text = overrideText !== undefined ? overrideText : draft;
    if (!text.trim() || sending) return;
    if (overrideText === undefined) {
      setDraft('');
    }
    const ok = await sendMessage(text);
    if (!ok) {
      setDraft(text);
    }
  };

  return (
    <AppLayout title={activeConversation?.title || 'New Chat'}>
      <div className="chat-scroll">
        <div className="chat-container">
          {loadingMessages && messages.length === 0 ? (
            <div className="thinking-indicator" role="status">
              <div className="thinking-dots">
                <span />
                <span />
                <span />
              </div>
              <span>Loading conversation…</span>
            </div>
          ) : messages.length === 0 ? (
            <WelcomeScreen
              username={user?.username}
              onPickPrompt={(prompt) => handleSend(prompt)}
            />
          ) : (
            <>
              {messages.map((msg) => (
                <MessageItem key={msg.id} message={msg} />
              ))}
              {hasMoreMessages && (
                <button
                  type="button"
                  className="load-more-btn"
                  onClick={loadMoreMessages}
                  disabled={loadingMessages}
                >
                  {loadingMessages ? 'Loading more messages…' : 'Load more messages'}
                </button>
              )}
            </>
          )}

          {sending && (
            <div className="msg-row" role="status" aria-live="polite">
              <div className="msg-assistant-avatar" aria-hidden="true">
                <Code2 size={16} />
              </div>
              <div className="thinking-indicator">
                <div className="thinking-dots">
                  <span />
                  <span />
                  <span />
                </div>
                <span>Thinking…</span>
              </div>
            </div>
          )}

          <div ref={bottomRef} />
        </div>
      </div>

      {error && (
        <div className="error-banner" role="alert">
          <span>{error}</span>
          <div className="error-banner-actions">
            {draft.trim() && (
              <button
                type="button"
                className="btn-retry"
                onClick={() => handleSend()}
                disabled={sending}
              >
                Retry
              </button>
            )}
            <button
              type="button"
              className="icon-btn"
              onClick={clearError}
              aria-label="Dismiss error"
              style={{ width: 24, height: 24, color: 'var(--danger)' }}
            >
              <X size={15} />
            </button>
          </div>
        </div>
      )}

      <ChatInput
        value={draft}
        onChange={setDraft}
        onSend={() => handleSend()}
        disabled={sending}
        focusTrigger={focusCounter}
      />
    </AppLayout>
  );
}
