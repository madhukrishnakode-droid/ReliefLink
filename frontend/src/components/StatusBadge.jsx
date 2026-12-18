import React from 'react';

const STATUS_CLASS = {
  VERIFIED: 'badge-success',
  AVAILABLE: 'badge-success',
  FULFILLED: 'badge-success',
  DISTRIBUTED: 'badge-success',
  PENDING: 'badge-warning',
  OPEN: 'badge-warning',
  PLEDGED: 'badge-warning',
  PARTIALLY_ALLOCATED: 'badge-info',
  PARTIALLY_FULFILLED: 'badge-info',
  DISPATCHED: 'badge-info',
  FULLY_ALLOCATED: 'badge-neutral',
  EXPIRED: 'badge-neutral',
  CLOSED: 'badge-neutral',
  CANCELLED: 'badge-error',
  REJECTED: 'badge-error'
};

export default function StatusBadge({ status }) {
  if (!status) return null;
  const cls = STATUS_CLASS[status] || 'badge-neutral';
  return <span className={`badge ${cls}`}>{status.replace(/_/g, ' ')}</span>;
}
