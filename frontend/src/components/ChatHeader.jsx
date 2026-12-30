import { PanelLeftOpen } from 'lucide-react';
import ThemeToggle from './ThemeToggle';

export default function ChatHeader({ title, sidebarCollapsed, onOpenSidebar }) {
  return (
    <header className="chat-header">
      <div className="chat-header-left">
        {sidebarCollapsed && (
          <button
            type="button"
            className="icon-btn"
            onClick={onOpenSidebar}
            aria-label="Open sidebar"
            title="Open sidebar"
          >
            <PanelLeftOpen size={18} />
          </button>
        )}
        <h2 className="chat-header-title">{title || 'CodeMentor AI'}</h2>
      </div>
      <ThemeToggle />
    </header>
  );
}
