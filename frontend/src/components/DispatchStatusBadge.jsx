const STATUS_STYLE_MAP = {
  PENDING: { className: 'bg-secondary', style: undefined, label: 'PENDING' },
  ASSIGNED: { className: 'bg-primary', style: undefined, label: 'ASSIGNED' },
  ACCEPTED: { className: 'bg-success', style: undefined, label: 'ACCEPTED' },
  DECLINED: { className: 'bg-danger', style: undefined, label: 'DECLINED' },
  PICKED_UP: { className: 'text-white', style: { backgroundColor: '#6f42c1' }, label: 'PICKED_UP' },
  DELIVERED: { className: 'text-white', style: { backgroundColor: '#0d9488' }, label: 'DELIVERED' },
  CONFIRMED: { className: 'bg-success', style: undefined, label: 'CONFIRMED' },
  CANCELLED: { className: 'bg-secondary', style: undefined, label: 'CANCELLED' }
};

export function OverdueBadge({ overdue }) {
  if (!overdue) {
    return null;
  }
  return (
    <span className="badge bg-warning text-dark border border-danger ms-1" data-testid="dispatch-overdue-badge">
      OVERDUE
    </span>
  );
}

export default function DispatchStatusBadge({ status, overdue = false }) {
  const config = STATUS_STYLE_MAP[status] || {
    className: 'bg-secondary',
    style: undefined,
    label: status || 'UNKNOWN'
  };
  return (
    <span className="d-inline-flex align-items-center flex-wrap gap-1">
      <span
        className={`badge ${config.className}`}
        style={config.style}
        data-testid="dispatch-status-badge"
      >
        {config.label}
      </span>
      <OverdueBadge overdue={overdue} />
    </span>
  );
}
