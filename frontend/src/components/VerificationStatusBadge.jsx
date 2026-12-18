const VERIFICATION_STYLE_MAP = {
  PENDING: { className: 'bg-warning text-dark', label: 'PENDING VERIFICATION' },
  UNDER_REVIEW: { className: 'bg-primary', label: 'UNDER REVIEW' },
  VERIFIED: { className: 'bg-success', label: 'VERIFIED' },
  REJECTED: { className: 'bg-danger', label: 'REJECTED EVIDENCE' }
};

export function DiscrepancyBadge({ hasDiscrepancy, resolved = false }) {
  if (!hasDiscrepancy || resolved) {
    return null;
  }
  return (
    <span className="badge bg-danger-subtle text-danger border border-danger ms-1" data-testid="discrepancy-badge">
      DISCREPANCY
    </span>
  );
}

export default function VerificationStatusBadge({ status, hasDiscrepancy = false, discrepancyResolved = false }) {
  const config = VERIFICATION_STYLE_MAP[status] || {
    className: 'bg-warning text-dark',
    label: status || 'PENDING'
  };
  return (
    <span className="d-inline-flex align-items-center flex-wrap gap-1">
      <span className={`badge ${config.className}`} data-testid="verification-status-badge">
        {config.label}
      </span>
      <DiscrepancyBadge hasDiscrepancy={hasDiscrepancy} resolved={discrepancyResolved} />
    </span>
  );
}
