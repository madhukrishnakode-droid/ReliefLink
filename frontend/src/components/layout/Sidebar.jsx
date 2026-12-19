import { Link, useLocation } from 'react-router-dom';
import { APP_NAME, ROLES, getDashboardPathForRole, getRoleLabel } from '../../utils/constants';

const ICONS = {
  overview: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <rect x="3" y="3" width="7" height="7" rx="1" />
      <rect x="14" y="3" width="7" height="7" rx="1" />
      <rect x="14" y="14" width="7" height="7" rx="1" />
      <rect x="3" y="14" width="7" height="7" rx="1" />
    </svg>
  ),
  users: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
      <circle cx="9" cy="7" r="4" />
      <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
      <path d="M16 3.13a4 4 0 0 1 0 7.75" />
    </svg>
  ),
  org: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M3 21h18" />
      <path d="M5 21V7l8-4v18" />
      <path d="M19 21V11l-6-4" />
    </svg>
  ),
  coordinators: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
    </svg>
  ),
  needs: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M9 11l3 3L22 4" />
      <path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11" />
    </svg>
  ),
  matching: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <circle cx="18" cy="5" r="3" />
      <circle cx="6" cy="12" r="3" />
      <circle cx="18" cy="19" r="3" />
      <line x1="8.59" y1="13.51" x2="15.42" y2="17.49" />
      <line x1="15.41" y1="6.51" x2="8.59" y2="10.49" />
    </svg>
  ),
  distribution: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <rect x="1" y="3" width="15" height="13" />
      <polygon points="16 8 20 8 23 11 23 16 16 16 16 8" />
      <circle cx="5.5" cy="18.5" r="2.5" />
      <circle cx="18.5" cy="18.5" r="2.5" />
    </svg>
  ),
  verification: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
      <polyline points="22 4 12 14.01 9 11.01" />
    </svg>
  ),
  offers: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z" />
    </svg>
  ),
  reports: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <line x1="18" y1="20" x2="18" y2="10" />
      <line x1="12" y1="20" x2="12" y2="4" />
      <line x1="6" y1="20" x2="6" y2="14" />
    </svg>
  ),
  audit: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
      <polyline points="14 2 14 8 20 8" />
      <line x1="16" y1="13" x2="8" y2="13" />
      <line x1="16" y1="17" x2="8" y2="17" />
    </svg>
  ),
  history: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <circle cx="12" cy="12" r="10" />
      <polyline points="12 6 12 12 16 14" />
    </svg>
  ),
  tracking: (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
      <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z" />
      <circle cx="12" cy="10" r="3" />
    </svg>
  )
};

export function getNavItemsForRole(role, approvalStatus = null) {
  switch (role) {
    case ROLES.ADMIN:
      return [
        { label: 'Overview', to: '/admin/dashboard', icon: 'overview', matchPrefixes: ['/admin/dashboard'] },
        { label: 'Users', to: '/admin/users', icon: 'users', matchPrefixes: ['/admin/users'] },
        { label: 'Organizations', to: '/admin/organizations', icon: 'org', matchPrefixes: ['/admin/organizations'] },
        { label: 'Field Coordinators', to: '/admin/coordinators', icon: 'coordinators', matchPrefixes: ['/admin/coordinators'] },
        { label: 'Delivery Tracking', to: '/tracking', icon: 'tracking', matchPrefixes: ['/tracking'] },
        { label: 'Reports', to: '/admin/reports', icon: 'reports', matchPrefixes: ['/admin/reports'] },
        { label: 'Audit History', to: '/admin/audit', icon: 'audit', matchPrefixes: ['/admin/audit'] }
      ];
    case ROLES.COORDINATOR:
      if (approvalStatus === 'PENDING' || approvalStatus === 'REJECTED') {
        return [
          { label: 'Account Status', to: '/coordinator/status', icon: 'verification', matchPrefixes: ['/coordinator/status'] }
        ];
      }
      return [
        { label: 'Overview', to: '/coordinator/dashboard', icon: 'overview', matchPrefixes: ['/coordinator/dashboard'] },
        { label: 'Community Needs', to: '/coordinator/needs', icon: 'needs', matchPrefixes: ['/coordinator/needs'] },
        {
          label: 'Resource Matching',
          to: '/coordinator/matching',
          icon: 'matching',
          matchPrefixes: ['/coordinator/matching', '/coordinator/offers', '/coordinator/allocations']
        },
        {
          label: 'Distribution',
          to: '/coordinator/dispatch',
          icon: 'distribution',
          matchPrefixes: ['/coordinator/dispatch', '/coordinator/volunteers']
        },
        {
          label: 'Delivery Verification',
          to: '/coordinator/deliveries',
          icon: 'verification',
          matchPrefixes: ['/coordinator/deliveries']
        },
        { label: 'Delivery Tracking', to: '/tracking', icon: 'tracking', matchPrefixes: ['/tracking'] },
        { label: 'Reports', to: '/coordinator/reports', icon: 'reports', matchPrefixes: ['/coordinator/reports'] }
      ];
    case ROLES.PARTNER:
      return [
        { label: 'Overview', to: '/partner/dashboard', icon: 'overview', matchPrefixes: ['/partner/dashboard'] },
        { label: 'My Organization', to: '/partner/organization', icon: 'org', matchPrefixes: ['/partner/organization'] },
        { label: 'Resource Offers', to: '/partner/offers', icon: 'offers', matchPrefixes: ['/partner/offers'] },
        {
          label: 'Contribution Tracking',
          to: '/partner/contributions',
          icon: 'verification',
          matchPrefixes: ['/partner/contributions', '/partner/allocations']
        },
        { label: 'Delivery Tracking', to: '/tracking', icon: 'tracking', matchPrefixes: ['/tracking'] },
        { label: 'My Reports', to: '/partner/reports', icon: 'reports', matchPrefixes: ['/partner/reports'] }
      ];
    case ROLES.VOLUNTEER:
      return [
        { label: 'Overview', to: '/volunteer/dashboard', icon: 'overview', matchPrefixes: ['/volunteer/dashboard'] },
        { label: 'My Tasks', to: '/volunteer/tasks', icon: 'distribution', matchPrefixes: ['/volunteer/tasks'] },
        { label: 'Delivery Tracking', to: '/tracking', icon: 'tracking', matchPrefixes: ['/tracking'] },
        { label: 'Delivery History', to: '/volunteer/history', icon: 'history', matchPrefixes: ['/volunteer/history'] }
      ];
    default:
      return [];
  }
}

export default function Sidebar({
  role,
  approvalStatus = null,
  assignedAreas = [],
  collapsed,
  mobileOpen,
  onCloseMobile
}) {
  const { pathname } = useLocation();
  const items = getNavItemsForRole(role, approvalStatus);

  return (
    <aside
      className={`rl-sidebar${collapsed ? ' collapsed' : ''}${mobileOpen ? ' mobile-open' : ''}`}
      aria-label="Primary sidebar navigation"
    >
      <Link className="rl-sidebar-brand" to={getDashboardPathForRole(role, approvalStatus)} onClick={onCloseMobile}>
        <span className="badge bg-info text-dark me-2">RL</span>
        <span className="rl-brand-text">{APP_NAME}</span>
      </Link>

      <div className="px-3 pt-3 pb-2 rl-sidebar-role-box">
        <div className="small text-uppercase opacity-75" style={{ fontSize: '0.7rem', letterSpacing: '0.06em' }}>
          Signed in as
        </div>
        <div className="fw-semibold small text-white">{getRoleLabel(role)}</div>
        {role === ROLES.COORDINATOR && (
          <div className="mt-1">
            {approvalStatus === 'PENDING' ? (
              <span className="badge bg-warning text-dark">Pending Approval</span>
            ) : approvalStatus === 'REJECTED' ? (
              <span className="badge bg-danger">Registration Rejected</span>
            ) : assignedAreas.length > 0 ? (
              <span className="badge bg-light text-dark text-wrap text-start fw-normal">
                Areas: {assignedAreas.join(', ')}
              </span>
            ) : (
              <span className="badge bg-warning text-dark">No areas assigned</span>
            )}
          </div>
        )}
      </div>

      <nav className="rl-sidebar-nav">
        {items.map((item) => {
          const isActive = item.matchPrefixes.some(
            (prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`)
          );
          return (
            <Link
              key={item.to}
              to={item.to}
              onClick={onCloseMobile}
              className={`rl-nav-link${isActive ? ' active' : ''}`}
              title={collapsed ? item.label : undefined}
            >
              <span className="flex-shrink-0">{ICONS[item.icon] || ICONS.overview}</span>
              <span className="rl-nav-label">{item.label}</span>
            </Link>
          );
        })}
      </nav>
    </aside>
  );
}
