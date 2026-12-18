const STATUS_BADGE_MAP = {
  RESERVED: { className: 'bg-primary', label: 'RESERVED' },
  PROPOSED: { className: 'bg-info text-dark', label: 'RESERVED' },
  CONFIRMED: { className: 'bg-primary', label: 'RESERVED' },
  DISPATCHED: { className: 'bg-warning text-dark', label: 'DISPATCHED' },
  DELIVERED: { className: 'bg-info text-dark', label: 'DELIVERED (UNVERIFIED)' },
  FULFILLED: { className: 'bg-success', label: 'FULFILLED' },
  CANCELLED: { className: 'bg-secondary', label: 'CANCELLED' }
};

export default function AllocationStatusBadge({ status }) {
  const config = STATUS_BADGE_MAP[status] || { className: 'bg-secondary', label: status || 'UNKNOWN' };
  return <span className={`badge ${config.className}`}>{config.label}</span>;
}
