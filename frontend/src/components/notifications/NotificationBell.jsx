import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useNotifications } from '../../context/NotificationContext';
import { useAuth } from '../../hooks/useAuth';
import {
  formatNotificationTypeLabel,
  getSeverityBadgeClass,
  resolveNotificationEntityPath
} from '../../utils/notificationLinks';

function formatTimestamp(ts) {
  if (!ts) return '';
  const date = new Date(ts);
  if (Number.isNaN(date.getTime())) return String(ts);
  return date.toLocaleString();
}

export default function NotificationBell() {
  const { isAuthenticated, role } = useAuth();
  const { unreadCount, latestNotifications, markAsRead, markAllAsRead, refreshSummary } =
    useNotifications();
  const [open, setOpen] = useState(false);
  const [actionBusy, setActionBusy] = useState(false);
  const containerRef = useRef(null);
  const navigate = useNavigate();

  useEffect(() => {
    if (!open) return undefined;

    const handleClickOutside = (event) => {
      if (containerRef.current && !containerRef.current.contains(event.target)) {
        setOpen(false);
      }
    };
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        setOpen(false);
      }
    };

    document.addEventListener('mousedown', handleClickOutside);
    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [open]);

  if (!isAuthenticated) {
    return null;
  }

  const badgeText = unreadCount > 99 ? '99+' : String(unreadCount);

  const handleToggle = () => {
    const nextOpen = !open;
    setOpen(nextOpen);
    if (nextOpen) {
      refreshSummary();
    }
  };

  const handleNotificationClick = async (item) => {
    if (!item) return;
    if (!item.read) {
      try {
        await markAsRead(item.id);
      } catch {
        // Navigation still proceeds
      }
    }
    setOpen(false);
    const targetPath = resolveNotificationEntityPath(
      item.entityType,
      item.entityId,
      role,
      item.type
    );
    if (targetPath) {
      navigate(targetPath);
    }
  };

  const handleMarkAll = async () => {
    setActionBusy(true);
    try {
      await markAllAsRead();
    } finally {
      setActionBusy(false);
    }
  };

  return (
    <div className="position-relative" ref={containerRef}>
      <button
        type="button"
        className="btn btn-outline-light btn-sm position-relative"
        onClick={handleToggle}
        aria-label={`Notifications (${unreadCount} unread)`}
        aria-expanded={open}
        data-testid="notification-bell-btn"
      >
        <span aria-hidden="true">&#128276;</span> Notifications
        {unreadCount > 0 && (
          <span
            className="badge rounded-pill bg-danger ms-1"
            data-testid="notification-unread-badge"
          >
            {badgeText}
          </span>
        )}
      </button>

      {open && (
        <div
          className="card shadow position-absolute end-0 mt-2 text-dark"
          style={{ width: '24rem', maxWidth: '92vw', zIndex: 1050 }}
          role="dialog"
          aria-label="Recent notifications"
          data-testid="notification-dropdown"
        >
          <div className="card-header d-flex justify-content-between align-items-center bg-light">
            <span className="fw-semibold">
              Notifications{' '}
              {unreadCount > 0 && <span className="badge bg-primary ms-1">{unreadCount} unread</span>}
            </span>
            <button
              type="button"
              className="btn btn-link btn-sm p-0 text-decoration-none"
              disabled={unreadCount === 0 || actionBusy}
              onClick={handleMarkAll}
            >
              Mark All as Read
            </button>
          </div>

          <div className="list-group list-group-flush" style={{ maxHeight: '22rem', overflowY: 'auto' }}>
            {latestNotifications.length === 0 ? (
              <div className="p-3 text-center text-muted small">No notifications yet.</div>
            ) : (
              latestNotifications.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => handleNotificationClick(item)}
                  className={`list-group-item list-group-item-action text-start ${
                    item.read ? '' : 'bg-light fw-semibold'
                  }`}
                >
                  <div className="d-flex justify-content-between align-items-start gap-2 mb-1">
                    <span className={`badge ${getSeverityBadgeClass(item.severity)}`}>
                      {item.severity}
                    </span>
                    <small className="text-muted">{formatTimestamp(item.createdAt)}</small>
                  </div>
                  <div className="small text-dark">
                    {!item.read && (
                      <span className="text-primary me-1" aria-label="Unread indicator">
                        &#9679;
                      </span>
                    )}
                    {item.title}
                  </div>
                  <div className="small text-muted text-truncate">{item.message}</div>
                  <div className="text-muted" style={{ fontSize: '0.72rem' }}>
                    {formatNotificationTypeLabel(item.type)}
                  </div>
                </button>
              ))
            )}
          </div>

          <div className="card-footer bg-white text-center">
            <Link
              to="/notifications"
              className="btn btn-outline-primary btn-sm w-100"
              onClick={() => setOpen(false)}
            >
              View All Notifications
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}
