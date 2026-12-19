const TRACKING_BADGE_MAP = {
  ACTIVE: { label: 'Live Tracking', className: 'bg-success' },
  WAITING_FOR_LOCATION: { label: 'Waiting for GPS', className: 'bg-info text-dark' },
  PAUSED: { label: 'Paused', className: 'bg-warning text-dark' },
  SIGNAL_LOST: { label: 'Signal Lost', className: 'bg-danger' },
  COMPLETED: { label: 'Tracking Completed', className: 'bg-secondary' },
  CANCELLED: { label: 'Tracking Cancelled', className: 'bg-dark' },
  NOT_STARTED: { label: 'Not Started', className: 'bg-light text-dark border' }
};

const FRESHNESS_BADGE_MAP = {
  LIVE: { label: 'LIVE', className: 'bg-success' },
  DELAYED: { label: 'DELAYED', className: 'bg-warning text-dark' },
  SIGNAL_LOST: { label: 'SIGNAL LOST', className: 'bg-danger' },
  PAUSED: { label: 'PAUSED', className: 'bg-warning text-dark' },
  WAITING_FOR_LOCATION: { label: 'AWAITING GPS', className: 'bg-info text-dark' },
  STOPPED: { label: 'STOPPED', className: 'bg-secondary' },
  NOT_STARTED: { label: 'NOT STARTED', className: 'bg-light text-dark border' }
};

export default function TrackingStatusBadge({ status, freshness, showFreshness = true }) {
  const statusMeta = TRACKING_BADGE_MAP[status] || {
    label: status || 'Unknown',
    className: 'bg-secondary'
  };
  const freshnessMeta = freshness ? FRESHNESS_BADGE_MAP[freshness] : null;

  return (
    <span className="d-inline-flex flex-wrap align-items-center gap-1">
      <span className={`badge ${statusMeta.className}`}>{statusMeta.label}</span>
      {showFreshness && freshnessMeta && freshness !== status && (
        <span className={`badge ${freshnessMeta.className}`}>{freshnessMeta.label}</span>
      )}
    </span>
  );
}
