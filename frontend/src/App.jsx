import { useState, useEffect } from 'react';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ThemeProvider } from './context/ThemeContext';
import { ConversationProvider } from './context/ConversationContext';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import ChatPage from './pages/ChatPage';

function AppRouter() {
  const { user, initializing } = useAuth();
  const [authMode, setAuthMode] = useState('login');

  useEffect(() => {
    if (user) {
      setAuthMode('login');
    }
  }, [user]);

  if (initializing) {
    return (
      <div className="screen-loader" role="status">
        <div className="thinking-dots">
          <span />
          <span />
          <span />
        </div>
        <span>Loading CodeMentor AI…</span>
      </div>
    );
  }

  if (!user) {
    return authMode === 'register' ? (
      <RegisterPage onSwitchToLogin={() => setAuthMode('login')} />
    ) : (
      <LoginPage onSwitchToRegister={() => setAuthMode('register')} />
    );
  }

  return (
    <ConversationProvider>
      <ChatPage />
    </ConversationProvider>
  );
}

export default function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <AppRouter />
      </AuthProvider>
    </ThemeProvider>
  );
}
