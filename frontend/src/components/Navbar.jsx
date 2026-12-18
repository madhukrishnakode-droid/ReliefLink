import React from 'react';
import { Menu } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export default function Navbar({ onToggleSidebar }) {
  const { user } = useAuth();

  return (
    <header className="topbar">
      <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
        <button
          type="button"
          className="btn btn-outline btn-sm mobile-only"
          onClick={onToggleSidebar}
          aria-label="Toggle navigation"
        >
          <Menu size={16} />
        </button>
        <span style={{ fontSize: '0.82rem', color: '#525B56', fontWeight: 500 }}>
          Non-Emergency Disaster Resource Coordination
        </span>
      </div>

      <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
        <div style={{ textAlign: 'right' }}>
          <div style={{ fontSize: '0.85rem', fontWeight: 600 }}>{user?.name || user?.email}</div>
          <div style={{ fontSize: '0.74rem', color: '#767E79' }}>{user?.email}</div>
        </div>
        <span className="badge badge-neutral">{user?.role}</span>
      </div>
    </header>
  );
}
