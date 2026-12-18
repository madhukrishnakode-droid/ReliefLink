import { Link } from 'react-router-dom';
import DashboardEmptyState from './DashboardEmptyState';

const SEVERITY_BADGES = {
  CRITICAL: 'bg-danger',
  HIGH: 'bg-warning text-dark',
  MEDIUM: 'bg-info text-dark',
  LOW: 'bg-secondary',
  INFO: 'bg-primary'
};

export default function DashboardAttentionPanel({ title = 'Operational Attention', items = [] }) {
  return (
    <div className="card h-100 shadow-sm">
      <div className="card-body p-3 p-md-4">
        <h2 className="h6 mb-3">{title}</h2>
        {items.length === 0 ? (
          <DashboardEmptyState message="No operational items require immediate attention." />
        ) : (
          <div className="list-group list-group-flush">
            {items.map((item) => (
              <div
                key={`${item.type}-${item.title}`}
                className="list-group-item px-0 d-flex flex-wrap justify-content-between align-items-center gap-2"
              >
                <div className="me-2">
                  <div className="d-flex align-items-center gap-2 mb-1">
                    <span className={`badge ${SEVERITY_BADGES[item.severity] || 'bg-secondary'}`}>
                      {item.severity}
                    </span>
                    <span className="fw-semibold small">{item.title}</span>
                    {item.count > 0 ? (
                      <span className="badge rounded-pill bg-light text-dark border">
                        {item.count}
                      </span>
                    ) : null}
                  </div>
                  <div className="text-muted small">{item.description}</div>
                </div>
                {item.targetRoute ? (
                  <Link to={item.targetRoute} className="btn btn-outline-primary btn-sm">
                    Open
                  </Link>
                ) : null}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
