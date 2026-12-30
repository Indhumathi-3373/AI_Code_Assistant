import { useState, useEffect } from 'react';
import Sidebar from '../components/Sidebar';
import ChatHeader from '../components/ChatHeader';

export default function AppLayout({ title, children }) {
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    if (typeof window === 'undefined') return false;
    return window.innerWidth <= 820;
  });

  useEffect(() => {
    const onResize = () => {
      if (window.innerWidth <= 820) {
        setSidebarCollapsed(true);
      }
    };
    window.addEventListener('resize', onResize);
    return () => window.removeEventListener('resize', onResize);
  }, []);

  return (
    <div className="app-shell">
      <Sidebar
        collapsed={sidebarCollapsed}
        onToggleCollapse={() => setSidebarCollapsed((c) => !c)}
        onCloseMobile={() => {
          if (window.innerWidth <= 820) setSidebarCollapsed(true);
        }}
      />
      <div className="main-pane">
        <ChatHeader
          title={title}
          sidebarCollapsed={sidebarCollapsed}
          onOpenSidebar={() => setSidebarCollapsed(false)}
        />
        {children}
      </div>
    </div>
  );
}
