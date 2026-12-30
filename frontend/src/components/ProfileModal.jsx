import { useEffect } from 'react';
import { X, LogOut, Mail, Calendar, MessageSquare } from 'lucide-react';

export default function ProfileModal({ open, user, conversationCount, onClose, onLogout }) {
  useEffect(() => {
    if (!open) return undefined;
    const handleKey = (e) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [open, onClose]);

  if (!open || !user) return null;

  const initials = (user.username || 'U').slice(0, 1).toUpperCase();
  const joinedLabel = user.createdAt
    ? new Date(user.createdAt).toLocaleDateString(undefined, {
        year: 'numeric',
        month: 'short',
        day: 'numeric',
      })
    : null;

  return (
    <div
      className="dialog-backdrop"
      role="dialog"
      aria-modal="true"
      aria-labelledby="profile-dialog-title"
      onClick={onClose}
    >
      <div className="dialog-card" onClick={(e) => e.stopPropagation()}>
        <div className="profile-header">
          <div className="profile-identity">
            <div className="user-avatar user-avatar--lg" aria-hidden="true">
              {initials}
            </div>
            <div>
              <h2 id="profile-dialog-title" className="dialog-title" style={{ marginBottom: 2 }}>
                {user.username}
              </h2>
              <span className="profile-role">CodeMentor AI Student</span>
            </div>
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close profile">
            <X size={18} />
          </button>
        </div>

        <div className="profile-details">
          <div className="profile-row">
            <Mail size={15} />
            <span>{user.email}</span>
          </div>
          {joinedLabel && (
            <div className="profile-row">
              <Calendar size={15} />
              <span>Joined {joinedLabel}</span>
            </div>
          )}
          <div className="profile-row">
            <MessageSquare size={15} />
            <span>{conversationCount} {conversationCount === 1 ? 'conversation' : 'conversations'} loaded</span>
          </div>
        </div>

        <div className="dialog-actions">
          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Close
          </button>
          <button type="button" className="btn btn-danger" onClick={onLogout}>
            <LogOut size={15} />
            <span>Log out</span>
          </button>
        </div>
      </div>
    </div>
  );
}
