import { formatDashboardDateTime } from '../../utils/constants';
import DashboardEmptyState from './DashboardEmptyState';

export default function DashboardActivityList({ title = 'Recent Operational Activity', activities = [] }) {
  return (
    <div className="card h-100 shadow-sm">
      <div className="card-body p-3 p-md-4">
        <h2 className="h6 mb-3">{title}</h2>
        {activities.length === 0 ? (
          <DashboardEmptyState message="No recent operational activity recorded yet." />
        ) : (
          <div className="list-group list-group-flush">
            {activities.map((item, idx) => (
              <div key={`${item.entityType}-${item.entityId}-${idx}`} className="list-group-item px-0 py-2">
                <div className="d-flex justify-content-between align-items-center gap-2">
                  <span className="badge bg-light text-dark border">
                    {item.entityType} #{item.entityId} &bull; {item.action}
                  </span>
                  <span className="text-muted small">{formatDashboardDateTime(item.createdAt)}</span>
                </div>
                <div className="small mt-1">{item.description}</div>
                {item.authorizedActorName ? (
                  <div className="text-muted small">By {item.authorizedActorName}</div>
                ) : null}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
