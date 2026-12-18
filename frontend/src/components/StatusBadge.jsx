import { VERIFICATION_STATUSES } from '../utils/constants';

const STATUS_BADGE_MAP = {
  [VERIFICATION_STATUSES.PENDING]: 'bg-warning text-dark',
  [VERIFICATION_STATUSES.VERIFIED]: 'bg-success text-white',
  [VERIFICATION_STATUSES.REJECTED]: 'bg-danger text-white'
};

export default function StatusBadge({ status }) {
  const badgeClass = STATUS_BADGE_MAP[status] || 'bg-secondary text-white';
  return (
    <span className={`badge ${badgeClass}`} data-testid="verification-status-badge">
      {status || 'UNKNOWN'}
    </span>
  );
}
