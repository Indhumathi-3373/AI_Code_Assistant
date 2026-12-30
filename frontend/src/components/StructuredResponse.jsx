import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import CodeBlock from './CodeBlock';
import { formatResponseTypeLabel } from '../utils/formatters';

function MarkdownContent({ text }) {
  if (!text) return null;
  return (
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
        {text}
      </ReactMarkdown>
    </div>
  );
}

function hasItems(arr) {
  return Array.isArray(arr) && arr.length > 0;
}

export default function StructuredResponse({ data }) {
  if (!data) return null;

  return (
    <div className="tutor-card">
      <div className="tutor-header">
        {data.responseType && (
          <span className="response-type-badge">
            {formatResponseTypeLabel(data.responseType)}
          </span>
        )}
        {data.topic && <h3 className="tutor-topic">{data.topic}</h3>}
      </div>

      {data.directAnswer && (
        <div className="tutor-direct">
          <MarkdownContent text={data.directAnswer} />
        </div>
      )}

      {data.definition && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">Definition</h4>
          <MarkdownContent text={data.definition} />
        </section>
      )}

      {data.purpose && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">Why It Is Needed</h4>
          <MarkdownContent text={data.purpose} />
        </section>
      )}

      {data.explanation && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">
            {data.responseType === 'DEBUGGING' ? 'Why It Happens & Fix' : 'Explanation'}
          </h4>
          <MarkdownContent text={data.explanation} />
        </section>
      )}

      {hasItems(data.approaches) && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">Approaches</h4>
          <div className="approach-list">
            {data.approaches.map((approach, idx) => (
              <div key={`${approach.name || 'approach'}-${idx}`} className="approach-card">
                <div className="approach-header">
                  {approach.name && <span className="approach-name">{approach.name}</span>}
                  {(approach.timeComplexity || approach.spaceComplexity) && (
                    <div className="complexity-row">
                      {approach.timeComplexity && (
                        <span className="complexity-chip">
                          <strong>Time</strong>
                          <code>{approach.timeComplexity}</code>
                        </span>
                      )}
                      {approach.spaceComplexity && (
                        <span className="complexity-chip">
                          <strong>Space</strong>
                          <code>{approach.spaceComplexity}</code>
                        </span>
                      )}
                    </div>
                  )}
                </div>
                {approach.explanation && <MarkdownContent text={approach.explanation} />}
                {approach.javaCode && <CodeBlock code={approach.javaCode} language="java" />}
              </div>
            ))}
          </div>
        </section>
      )}

      {hasItems(data.dryRun) && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">Step-by-Step Dry Run</h4>
          <ol className="tutor-list">
            {data.dryRun.map((step, idx) => (
              <li key={idx}>
                <MarkdownContent text={step} />
              </li>
            ))}
          </ol>
        </section>
      )}

      {data.javaCode && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">
            {data.responseType === 'DEBUGGING' ? 'Corrected Java Code' : 'Java Implementation'}
          </h4>
          <CodeBlock code={data.javaCode} language="java" />
        </section>
      )}

      {(data.timeComplexity || data.spaceComplexity) && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">Complexity</h4>
          <div className="complexity-row">
            {data.timeComplexity && (
              <span className="complexity-chip">
                <strong>Time:</strong>
                <code>{data.timeComplexity}</code>
              </span>
            )}
            {data.spaceComplexity && (
              <span className="complexity-chip">
                <strong>Space:</strong>
                <code>{data.spaceComplexity}</code>
              </span>
            )}
          </div>
        </section>
      )}

      {hasItems(data.edgeCases) && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">Edge Cases</h4>
          <ul className="tutor-list">
            {data.edgeCases.map((item, idx) => (
              <li key={idx}>
                <MarkdownContent text={item} />
              </li>
            ))}
          </ul>
        </section>
      )}

      {hasItems(data.hints) && (
        <section className="tutor-section hints-box">
          <h4 className="tutor-section-title">Step-by-Step Hints</h4>
          <ol className="tutor-list">
            {data.hints.map((hint, idx) => (
              <li key={idx}>
                <MarkdownContent text={hint} />
              </li>
            ))}
          </ol>
        </section>
      )}

      {hasItems(data.practiceQuestions) && (
        <section className="tutor-section">
          <h4 className="tutor-section-title">Practice Problems</h4>
          <ol className="tutor-list">
            {data.practiceQuestions.map((q, idx) => (
              <li key={idx}>
                <MarkdownContent text={q} />
              </li>
            ))}
          </ol>
        </section>
      )}
    </div>
  );
}
