import { useRef, useEffect } from 'react';
import { Mic, MicOff, Send, Square } from 'lucide-react';
import { useVoiceInput } from '../hooks/useVoiceInput';

export default function ChatInput({ value, onChange, onSend, disabled, focusTrigger }) {
  const textareaRef = useRef(null);

  const voice = useVoiceInput({
    onTranscript: (transcript) => {
      onChange((prev) => {
        if (!prev.trim()) return transcript;
        const needsSpace = !/\s$/.test(prev);
        return `${prev}${needsSpace ? ' ' : ''}${transcript}`;
      });
      textareaRef.current?.focus();
    },
  });

  useEffect(() => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = 'auto';
    el.style.height = `${Math.min(el.scrollHeight, 220)}px`;
  }, [value]);

  useEffect(() => {
    if (focusTrigger !== undefined) {
      textareaRef.current?.focus();
    }
  }, [focusTrigger]);

  const handleSubmit = (e) => {
    if (e) e.preventDefault();
    if (disabled || !value.trim()) return;
    if (voice.isRecording) {
      voice.stop();
    }
    voice.clearError();
    onSend();
  };

  const handleKeyDown = (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleSubmit();
    }
  };

  return (
    <div className="composer-wrap">
      {voice.isRecording && (
        <div className="voice-status voice-status--active" role="status" aria-live="polite">
          <span>Listening…</span>
          {voice.interimText ? (
            <span className="voice-interim">&ldquo;{voice.interimText}&rdquo;</span>
          ) : (
            <span>Speak your question, then review and press Send.</span>
          )}
        </div>
      )}
      {voice.error && !voice.isRecording && (
        <div className="voice-status voice-status--error" role="alert">
          {voice.error}
        </div>
      )}

      <form className="composer-box" onSubmit={handleSubmit}>
        <textarea
          ref={textareaRef}
          className="composer-textarea"
          value={value}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={handleKeyDown}
          placeholder="Ask a DSA question or paste Java code to debug…"
          rows={1}
          disabled={disabled}
          aria-label="Message input"
        />

        <div className="composer-toolbar">
          <span className="composer-hint">Enter to send · Shift+Enter for new line</span>
          <div className="composer-actions">
            {voice.isSupported ? (
              <button
                type="button"
                className={`mic-btn ${voice.isRecording ? 'mic-btn--recording' : ''}`}
                onClick={voice.isRecording ? voice.stop : voice.start}
                disabled={disabled}
                aria-label={voice.isRecording ? 'Stop voice recording' : 'Start voice input'}
                title={voice.isRecording ? 'Stop recording' : 'Voice input (editable before sending)'}
              >
                {voice.isRecording ? (
                  <>
                    <Square size={14} fill="currentColor" />
                    <span>Stop</span>
                  </>
                ) : (
                  <Mic size={16} />
                )}
              </button>
            ) : (
              <button
                type="button"
                className="mic-btn"
                disabled
                aria-label="Voice input not supported in this browser"
                title="Voice input is unavailable in this browser"
              >
                <MicOff size={15} />
              </button>
            )}

            <button
              type="submit"
              className="send-btn"
              disabled={disabled || !value.trim()}
              aria-label="Send message"
              title="Send message"
            >
              <Send size={16} />
            </button>
          </div>
        </div>
      </form>
    </div>
  );
}
