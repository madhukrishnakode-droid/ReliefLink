import { NEED_STATUSES, URGENCY_LEVELS } from '../utils/constants';

const NEED_STATUS_CLASSES = {
  [NEED_STATUSES.PENDING]: 'bg-warning text-dark',
  [NEED_STATUSES.OPEN]: 'bg-primary text-white',
  [NEED_STATUSES.REJECTED]: 'bg-danger text-white',
  [NEED_STATUSES.PARTIALLY_FULFILLED]: 'badge-purple',
  [NEED_STATUSES.FULFILLED]: 'bg-success text-white',
  [NEED_STATUSES.EXPIRED]: 'bg-secondary text-white',
  [NEED_STATUSES.CANCELLED]: 'bg-secondary text-white'
};

const URGENCY_CLASSES = {
  LOW: 'bg-light text-dark border',
  MEDIUM: 'bg-primary text-white',
  HIGH: 'badge-orange',
  CRITICAL: 'bg-danger text-white'
};

export function NeedStatusBadge({ status }) {
  const badgeClass = NEED_STATUS_CLASSES[status] || 'bg-secondary text-white';
  return (
    <span className={`badge ${badgeClass}`} data-testid="need-status-badge">
      {status || 'UNKNOWN'}
    </span>
  );
}

export function UrgencyBadge({ urgency }) {
  const badgeClass = URGENCY_CLASSES[urgency] || URGENCY_CLASSES[URGENCY_LEVELS[0]];
  return (
    <span className={`badge ${badgeClass}`} data-testid="need-urgency-badge">
      {urgency || 'UNKNOWN'}
    </span>
  );
}
