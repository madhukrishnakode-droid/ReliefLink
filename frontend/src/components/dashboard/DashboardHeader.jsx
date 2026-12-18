import { formatDashboardDateTime } from '../../utils/constants';

export default function DashboardHeader({
  title,
  userName,
  roleLabel,
  badgeNode = null,
  lastUpdated,
  refreshing,
  onRefresh
}) {
  return (
    <div className="card shadow-sm mb-4 border-0 bg-white">
      <div className="card-body p-3 p-md-4">
        <div className="d-flex flex-wrap justify-content-between align-items-start gap-3">
          <div>
            <p className="text-muted small mb-1">
              Welcome to ReliefLink{userName ? `, ${userName}` : ''}{' '}
              {roleLabel ? <span className="badge bg-secondary ms-1">{roleLabel}</span> : null}{' '}
              {badgeNode}
            </p>
            <h1 className="h4 mb-1">{title}</h1>
            <p className="text-muted small mb-0">
              Non-emergency humanitarian resource coordination. Direct immediate threats to life or safety to official emergency services.
            </p>
          </div>
          <div className="d-flex flex-column align-items-md-end gap-2">
            <button
              type="button"
              className="btn btn-outline-primary btn-sm"
              onClick={onRefresh}
              disabled={refreshing}
            >
              {refreshing ? 'Refreshing...' : 'Refresh Dashboard'}
            </button>
            <span className="text-muted small" data-testid="dashboard-last-updated">
              Last refreshed: {lastUpdated ? formatDashboardDateTime(lastUpdated) : 'Updating...'}
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
