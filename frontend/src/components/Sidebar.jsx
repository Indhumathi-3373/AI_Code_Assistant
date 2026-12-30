import { useState } from 'react';
import {
  Code2,
  Plus,
  MessageSquare,
  Pencil,
  Trash2,
  Check,
  X,
  PanelLeftClose,
  LogOut,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useConversations } from '../context/ConversationContext';
import ConfirmDialog from './ConfirmDialog';
import ProfileModal from './ProfileModal';

export default function Sidebar({ collapsed, onToggleCollapse, onCloseMobile }) {
  const { user, logout } = useAuth();
  const {
    conversations,
    hasMore,
    loadingList,
    activeConversationId,
    startNewChat,
    selectConversation,
    renameConversation,
    deleteConversation,
    loadMoreConversations,
  } = useConversations();

  const [editingId, setEditingId] = useState(null);
  const [editingTitle, setEditingTitle] = useState('');
  const [renameError, setRenameError] = useState('');
  const [savingRename, setSavingRename] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState('');

  const [profileOpen, setProfileOpen] = useState(false);

  const handleNewChat = () => {
    startNewChat();
    onCloseMobile?.();
  };

  const handleSelect = (id) => {
    selectConversation(id);
    onCloseMobile?.();
  };

  const beginRename = (conv) => {
    setEditingId(conv.id);
    setEditingTitle(conv.title);
    setRenameError('');
  };

  const cancelRename = () => {
    setEditingId(null);
    setEditingTitle('');
    setRenameError('');
  };

  const submitRename = async (e) => {
    e.preventDefault();
    const trimmed = editingTitle.trim();
    if (!trimmed || !editingId || savingRename) return;
    setSavingRename(true);
    setRenameError('');
    try {
      await renameConversation(editingId, trimmed);
      cancelRename();
    } catch (err) {
      setRenameError(err.message || 'Could not rename conversation.');
    } finally {
      setSavingRename(false);
    }
  };

  const confirmDelete = async () => {
    if (!deleteTarget || deleting) return;
    setDeleting(true);
    setDeleteError('');
    try {
      await deleteConversation(deleteTarget.id);
      setDeleteTarget(null);
    } catch (err) {
      setDeleteError(err.message || 'Could not delete conversation.');
    } finally {
      setDeleting(false);
    }
  };

  const initials = (user?.username || 'U').slice(0, 1).toUpperCase();

  return (
    <>
      {!collapsed && (
        <div
          className="sidebar-backdrop"
          onClick={onCloseMobile}
          aria-hidden="true"
        />
      )}
      <aside className={`sidebar ${collapsed ? 'sidebar--collapsed' : ''}`} aria-label="Conversations sidebar">
        <div className="sidebar-top">
          <div className="sidebar-brand">
            <span className="brand-icon brand-icon--sm" aria-hidden="true">
              <Code2 size={16} />
            </span>
            <span className="brand-name">CodeMentor AI</span>
          </div>
          <button
            type="button"
            className="icon-btn"
            onClick={onToggleCollapse}
            aria-label="Collapse sidebar"
            title="Collapse sidebar"
          >
            <PanelLeftClose size={18} />
          </button>
        </div>

        <button type="button" className="new-chat-btn" onClick={handleNewChat}>
          <Plus size={16} />
          <span>New Chat</span>
        </button>

        <div className="sidebar-section-label">Recent Conversations</div>

        <div className="sidebar-list">
          {conversations.length === 0 && !loadingList && (
            <p className="sidebar-empty">No conversations yet. Start a new chat above.</p>
          )}

          {conversations.map((conv) => (
            <div
              key={conv.id}
              className={`conv-item ${activeConversationId === conv.id ? 'conv-item--active' : ''}`}
            >
              {editingId === conv.id ? (
                <div className="conv-rename-wrap">
                  <form className="conv-rename-form" onSubmit={submitRename}>
                    <input
                      className="conv-rename-input"
                      value={editingTitle}
                      onChange={(e) => setEditingTitle(e.target.value)}
                      onKeyDown={(e) => {
                        if (e.key === 'Escape') cancelRename();
                      }}
                      maxLength={160}
                      autoFocus
                      disabled={savingRename}
                      aria-label="Rename conversation"
                    />
                    <button
                      type="submit"
                      className="conv-action-btn"
                      aria-label="Save name"
                      disabled={savingRename || !editingTitle.trim()}
                    >
                      <Check size={14} />
                    </button>
                    <button
                      type="button"
                      className="conv-action-btn"
                      onClick={cancelRename}
                      aria-label="Cancel rename"
                      disabled={savingRename}
                    >
                      <X size={14} />
                    </button>
                  </form>
                  {renameError && (
                    <span className="conv-rename-error" role="alert">
                      {renameError}
                    </span>
                  )}
                </div>
              ) : (
                <>
                  <button
                    type="button"
                    className="conv-select"
                    onClick={() => handleSelect(conv.id)}
                    title={conv.title}
                  >
                    <MessageSquare size={14} style={{ flexShrink: 0 }} />
                    <span className="conv-title">{conv.title}</span>
                  </button>
                  <div className="conv-actions">
                    <button
                      type="button"
                      className="conv-action-btn"
                      onClick={() => beginRename(conv)}
                      aria-label={`Rename ${conv.title}`}
                      title="Rename"
                    >
                      <Pencil size={13} />
                    </button>
                    <button
                      type="button"
                      className="conv-action-btn conv-action-btn--danger"
                      onClick={() => {
                        setDeleteError('');
                        setDeleteTarget(conv);
                      }}
                      aria-label={`Delete ${conv.title}`}
                      title="Delete"
                    >
                      <Trash2 size={13} />
                    </button>
                  </div>
                </>
              )}
            </div>
          ))}

          {hasMore && (
            <button
              type="button"
              className="load-more-btn"
              onClick={loadMoreConversations}
              disabled={loadingList}
            >
              {loadingList ? 'Loading…' : 'Load more'}
            </button>
          )}
        </div>

        <div className="sidebar-footer">
          <button
            type="button"
            className="profile-trigger"
            onClick={() => setProfileOpen(true)}
            aria-label="Open user profile"
            title="View profile"
          >
            <div className="user-avatar" aria-hidden="true">
              {initials}
            </div>
            <div className="user-meta">
              <div className="user-name">{user?.username}</div>
              <div className="user-email">{user?.email}</div>
            </div>
          </button>
          <button
            type="button"
            className="icon-btn"
            onClick={logout}
            aria-label="Log out"
            title="Log out"
          >
            <LogOut size={17} />
          </button>
        </div>
      </aside>

      <ProfileModal
        open={profileOpen}
        user={user}
        conversationCount={conversations.length}
        onClose={() => setProfileOpen(false)}
        onLogout={() => {
          setProfileOpen(false);
          logout();
        }}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete conversation?"
        message={`"${deleteTarget?.title || ''}" and all its messages will be permanently deleted.`}
        confirmLabel="Delete"
        busy={deleting}
        error={deleteError}
        onConfirm={confirmDelete}
        onCancel={() => {
          setDeleteTarget(null);
          setDeleteError('');
        }}
      />
    </>
  );
}
