import { useState } from 'react';
import { useAuth } from '../../hooks/useAuth';
import Sidebar from './Sidebar';
import TopHeader from './TopHeader';

export default function AuthenticatedLayout({ children }) {
  const { role, approvalStatus, assignedAreas } = useAuth();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);

  return (
    <div className="rl-shell">
      {mobileOpen && (
        <div
          className="rl-backdrop d-lg-none"
          onClick={() => setMobileOpen(false)}
          aria-hidden="true"
        />
      )}

      <Sidebar
        role={role}
        approvalStatus={approvalStatus}
        assignedAreas={assignedAreas}
        collapsed={collapsed}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
      />

      <div className="rl-main-wrapper">
        <TopHeader
          collapsed={collapsed}
          onToggleCollapse={() => setCollapsed((prev) => !prev)}
          onToggleMobile={() => setMobileOpen((prev) => !prev)}
        />
        <main className="rl-content">{children}</main>
      </div>
    </div>
  );
}
