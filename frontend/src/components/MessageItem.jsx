import { Code2, Copy, Check } from 'lucide-react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import StructuredResponse from './StructuredResponse';
import CodeBlock from './CodeBlock';
import { useCopyToClipboard } from '../hooks/useCopyToClipboard';
import { structuredResponseToMarkdown } from '../utils/formatters';

export default function MessageItem({ message }) {
  const { copied, copy } = useCopyToClipboard();

  if (message.role === 'USER') {
    return (
      <div className="msg-row msg-row--user">
        <div className={`msg-user-bubble ${message.pending ? 'msg-user-bubble--pending' : ''}`}>
          {message.content}
        </div>
      </div>
    );
  }

  const structured = message.structuredContent || (() => {
    try {
      const parsed = JSON.parse(message.content);
      return parsed && parsed.responseType ? parsed : null;
    } catch {
      return null;
    }
  })();

  const copyPayload = structured
    ? structuredResponseToMarkdown(structured)
    : message.content;

  return (
    <div className="msg-row">
      <div className="msg-assistant-avatar" aria-hidden="true">
        <Code2 size={16} />
      </div>
      <div className="msg-assistant-body">
        {structured ? (
          <StructuredResponse data={structured} />
        ) : (
          <div className="tutor-markdown">
            <ReactMarkdown
              remarkPlugins={[remarkGfm]}
              components={{
                code({ inline, className, children, ...props }) {
                  const match = /language-(\w+)/.exec(className || '');
                  const content = String(children).replace(/\n$/, '');
                  if (!inline && (match || content.includes('\n'))) {
                    return <CodeBlock code={content} language={match ? match[1] : 'java'} />;
                  }
                  return (
                    <code className={className} {...props}>
                      {children}
                    </code>
                  );
                },
              }}
            >
              {message.content}
            </ReactMarkdown>
          </div>
        )}

        <div className="msg-actions">
          <button
            type="button"
            className="copy-pill"
            onClick={() => copy(copyPayload)}
            aria-label="Copy response"
          >
            {copied ? (
              <>
                <Check size={13} />
                <span>Copied response</span>
              </>
            ) : (
              <>
                <Copy size={13} />
                <span>Copy response</span>
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
