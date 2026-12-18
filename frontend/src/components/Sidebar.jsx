import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function Sidebar({ open, onClose }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const partnerLinks = [
    { to: '/partner/dashboard', label: 'Overview', exact: true },
    { to: '/partner/requests', label: 'Disaster Requests & Donate' },
    { to: '/partner/donations', label: 'My Donations & Proofs' },
    { to: '/partner/resources', label: 'My Resource Offers', exact: true },
    { to: '/partner/resources/new', label: 'Publish Resource Offer' },
    { to: '/partner/profile', label: 'Organization Profile' },
    { to: '/partner/verification', label: 'Verification & Certificate' }
  ];

  const reviewerLinks = [
    { to: '/reviewer/dashboard', label: 'Partner Verification Queue' }
  ];

  const coordinatorLinks = [
    { to: '/coordinator/dashboard', label: 'Disaster Requests & Proofs' }
  ];

  let links = partnerLinks;
  let portalName = 'Partner Portal';
  if (user?.role === 'REVIEWER') {
    links = reviewerLinks;
    portalName = 'Verification Desk';
  } else if (user?.role === 'COORDINATOR') {
    links = coordinatorLinks;
    portalName = 'Field Coordinator';
  }

  return (
    <aside className={`sidebar ${open ? 'open' : ''}`}>
      <div className="sidebar-brand">
        <span className="brand-mark">RL</span>
        <div>
          <div style={{ fontWeight: 700, fontSize: '0.98rem', lineHeight: 1.2 }}>ReliefLink</div>
          <div style={{ fontSize: '0.73rem', color: '#767E79' }}>{portalName}</div>
        </div>
      </div>

      <nav className="sidebar-nav">
        <div className="sidebar-section-label">Workspace</div>
        {links.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={Boolean(item.exact)}
            className={({ isActive }) => `sidebar-link ${isActive ? 'active' : ''}`}
            onClick={onClose}
          >
            <span>{item.label}</span>
          </NavLink>
        ))}
      </nav>

      <div className="sidebar-footer">
        <button type="button" className="sidebar-link" onClick={handleLogout}>
          <span>Sign Out</span>
        </button>
      </div>
    </aside>
  );
}
