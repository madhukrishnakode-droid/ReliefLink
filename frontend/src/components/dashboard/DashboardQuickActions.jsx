import { Link } from 'react-router-dom';

export default function DashboardQuickActions({ title = 'Quick Actions', actions = [] }) {
  return (
    <div className="card shadow-sm">
      <div className="card-body p-3 p-md-4">
        <h2 className="h6 mb-3">{title}</h2>
        <div className="d-flex flex-wrap gap-2">
          {actions.map((action) =>
            action.disabled ? (
              <button
                key={action.label}
                type="button"
                className="btn btn-outline-secondary btn-sm"
                disabled
                title={action.disabledReason || 'Action currently unavailable'}
              >
                {action.label}
              </button>
            ) : (
              <Link
                key={action.label}
                to={action.to}
                className={`btn btn-${action.variant || 'outline-primary'} btn-sm`}
              >
                {action.label}
              </Link>
            )
          )}
        </div>
      </div>
    </div>
  );
}
