import { Link, useLocation } from 'react-router-dom';

function TabBar({ tabs, ariaLabel }) {
  const { pathname, search } = useLocation();
  const fullPath = `${pathname}${search}`;

  return (
    <nav className="rl-workspace-tabs" aria-label={ariaLabel}>
      {tabs.map((tab) => {
        const active = tab.isActive ? tab.isActive(pathname, search, fullPath) : pathname === tab.to;
        return (
          <Link
            key={tab.to}
            to={tab.to}
            className={`rl-workspace-tab${active ? ' active' : ''}`}
          >
            {tab.label}
          </Link>
        );
      })}
    </nav>
  );
}

export function ResourceMatchingTabs() {
  return (
    <TabBar
      ariaLabel="Resource matching workspace navigation"
      tabs={[
        {
          label: 'Find Matches',
          to: '/coordinator/matching',
          isActive: (p) => p === '/coordinator/matching' || p.startsWith('/coordinator/matching/')
        },
        {
          label: 'Available Resources',
          to: '/coordinator/offers',
          isActive: (p) => p === '/coordinator/offers' || p.startsWith('/coordinator/offers/')
        },
        {
          label: 'Allocations',
          to: '/coordinator/allocations',
          isActive: (p) => p === '/coordinator/allocations' || p.startsWith('/coordinator/allocations/')
        }
      ]}
    />
  );
}

export function DistributionTabs() {
  return (
    <TabBar
      ariaLabel="Distribution workspace navigation"
      tabs={[
        {
          label: 'Distribution Tasks',
          to: '/coordinator/dispatch',
          isActive: (p, s) =>
            (p === '/coordinator/dispatch' && !s.includes('overdue=true')) ||
            (p.startsWith('/coordinator/dispatch/') && p !== '/coordinator/dispatch/create')
        },
        {
          label: 'Volunteers',
          to: '/coordinator/volunteers',
          isActive: (p) => p.startsWith('/coordinator/volunteers')
        },
        {
          label: 'Overdue Tasks',
          to: '/coordinator/dispatch?overdue=true',
          isActive: (p, s) => p === '/coordinator/dispatch' && s.includes('overdue=true')
        },
        {
          label: 'Schedule Task',
          to: '/coordinator/dispatch/create',
          isActive: (p) => p === '/coordinator/dispatch/create'
        }
      ]}
    />
  );
}

export function ContributionTrackingTabs() {
  return (
    <TabBar
      ariaLabel="Partner contribution tracking tabs"
      tabs={[
        {
          label: 'Allocated',
          to: '/partner/allocations',
          isActive: (p, s) =>
            (p === '/partner/allocations' && !s.includes('status=DISPATCHED')) ||
            p.startsWith('/partner/allocations/')
        },
        {
          label: 'In Transit',
          to: '/partner/allocations?status=DISPATCHED',
          isActive: (p, s) => p === '/partner/allocations' && s.includes('status=DISPATCHED')
        },
        {
          label: 'Awaiting Verification',
          to: '/partner/allocations?status=DELIVERED',
          isActive: (p, s) => p === '/partner/allocations' && s.includes('status=DELIVERED')
        },
        {
          label: 'Verified Contributions',
          to: '/partner/contributions',
          isActive: (p) => p === '/partner/contributions'
        }
      ]}
    />
  );
}
