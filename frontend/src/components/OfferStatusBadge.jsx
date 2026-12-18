import { OFFER_STATUSES } from '../utils/constants';

export function getDisplayOfferStatus(status, availableFrom) {
  if (status === OFFER_STATUSES.AVAILABLE && availableFrom) {
    const startMs = new Date(availableFrom).getTime();
    if (!Number.isNaN(startMs) && startMs > Date.now()) {
      return 'UPCOMING';
    }
  }
  return status || 'UNKNOWN';
}

const OFFER_STATUS_CLASSES = {
  AVAILABLE: 'bg-success text-white',
  UPCOMING: 'bg-primary text-white',
  EXHAUSTED: 'bg-secondary text-white',
  EXPIRED: 'bg-secondary text-white',
  WITHDRAWN: 'bg-danger text-white'
};

export default function OfferStatusBadge({ status, availableFrom }) {
  const label = getDisplayOfferStatus(status, availableFrom);
  const badgeClass = OFFER_STATUS_CLASSES[label] || 'bg-secondary text-white';
  return (
    <span className={`badge ${badgeClass}`} data-testid="offer-status-badge">
      {label}
    </span>
  );
}
