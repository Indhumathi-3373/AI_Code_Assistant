import { Code2 } from 'lucide-react';
import ThemeToggle from '../components/ThemeToggle';

export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <main className="auth-page">
      <div className="auth-theme-slot">
        <ThemeToggle />
      </div>
      <section className="auth-card">
        <div className="auth-brand">
          <span className="brand-icon" aria-hidden="true">
            <Code2 size={18} />
          </span>
          <span className="brand-name">CodeMentor AI</span>
        </div>
        <h1 className="auth-title">{title}</h1>
        <p className="auth-subtitle">{subtitle}</p>
        {children}
        {footer && <div className="auth-footer">{footer}</div>}
      </section>
    </main>
  );
}
