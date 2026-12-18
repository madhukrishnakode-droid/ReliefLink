import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth';
import { APP_NAME, ROLES, getRoleLabel } from '../../utils/constants';
import NotificationBell from '../notifications/NotificationBell';

export default function TopHeader({
  collapsed,
  onToggleCollapse,
  onToggleMobile
}) {
  const { user, role, assignedAreas, logout } = useAuth();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);
  const dropdownRef = useRef(null);

  useEffect(() => {
    const handleOutside = (event) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target)) {
        setMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, []);

  const handleLogout = () => {
    setMenuOpen(false);
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <header className="rl-topbar">
      <div className="d-flex align-items-center gap-2">
        <button
          type="button"
          className="btn btn-outline-secondary btn-sm d-lg-none"
          onClick={onToggleMobile}
          aria-label="Open navigation menu"
        >
          ☰
        </button>
        <button
          type="button"
          className="btn btn-outline-secondary btn-sm d-none d-lg-inline-flex"
          onClick={onToggleCollapse}
          aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          title={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
        >
          {collapsed ? '»' : '«'}
        </button>
        <span className="fw-semibold text-dark d-lg-none">{APP_NAME}</span>
        {role === ROLES.COORDINATOR && assignedAreas.length > 0 && (
          <span className="badge bg-light text-dark border d-none d-md-inline-block">
            Assigned Areas: {assignedAreas.join(', ')}
          </span>
        )}
      </div>

      <div className="d-flex align-items-center gap-3">
        <NotificationBell />

        <div className="position-relative" ref={dropdownRef}>
          <button
            type="button"
            className="btn btn-light border btn-sm d-flex align-items-center gap-2"
            onClick={() => setMenuOpen((prev) => !prev)}
            aria-expanded={menuOpen}
            aria-haspopup="menu"
          >
            <span className="fw-medium text-truncate" style={{ maxWidth: '140px' }}>
              {user?.name || 'Account'}
            </span>
            <span className="badge bg-secondary">{getRoleLabel(role)}</span>
            <span aria-hidden="true">▾</span>
          </button>

          {menuOpen && (
            <div
              className="dropdown-menu dropdown-menu-end show shadow-sm mt-1"
              style={{ right: 0, left: 'auto', minWidth: '210px' }}
              role="menu"
            >
              <div className="px-3 py-2 border-bottom small">
                <div className="fw-semibold text-dark">{user?.name}</div>
                <div className="text-muted text-truncate">{user?.email}</div>
              </div>
              <Link
                className="dropdown-item"
                to="/profile"
                onClick={() => setMenuOpen(false)}
                role="menuitem"
              >
                My Profile
              </Link>
              <Link
                className="dropdown-item"
                to="/notifications"
                onClick={() => setMenuOpen(false)}
                role="menuitem"
              >
                Notifications
              </Link>
              <div className="dropdown-divider" />
              <button
                type="button"
                className="dropdown-item text-danger"
                onClick={handleLogout}
                role="menuitem"
              >
                Logout
              </button>
            </div>
          )}
        </div>

        <button
          type="button"
          className="btn btn-outline-danger btn-sm d-none d-sm-inline-flex"
          onClick={handleLogout}
        >
          Logout
        </button>
      </div>
    </header>
  );
}
