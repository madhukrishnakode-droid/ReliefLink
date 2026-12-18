function toNumber(value) {
  const num = Number(value ?? 0);
  return Number.isFinite(num) && num > 0 ? num : 0;
}

function deriveIndicator(total, reserved, delivered) {
  const committed = reserved + delivered;
  if (committed <= 0) return 'NOT_ALLOCATED';
  if (committed < total) return 'PARTIALLY_ALLOCATED';
  return 'FULLY_ALLOCATED';
}

export default function QuantityProgressBar({
  label = 'Quantity Allocation Breakdown',
  total = 0,
  reserved = 0,
  delivered = 0,
  remaining,
  unit = '',
  indicator,
  showFulfilmentPct = false
}) {
  const totalNum = toNumber(total);
  const reservedNum = toNumber(reserved);
  const deliveredNum = toNumber(delivered);
  const remainingNum =
    remaining !== undefined && remaining !== null
      ? toNumber(remaining)
      : Math.max(0, totalNum - reservedNum - deliveredNum);

  const deliveredPct = totalNum > 0 ? Math.min(100, (deliveredNum / totalNum) * 100) : 0;
  const reservedPct = totalNum > 0 ? Math.min(100 - deliveredPct, (reservedNum / totalNum) * 100) : 0;
  const statusLabel = indicator || deriveIndicator(totalNum, reservedNum, deliveredNum);

  return (
    <div className="border rounded p-3 bg-light">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
        <span className="small fw-semibold">
          {label}
          {showFulfilmentPct && ` — Verified Fulfilment: ${deliveredPct.toFixed(0)}%`}
        </span>
        <span className="badge bg-secondary-subtle text-dark border">{statusLabel}</span>
      </div>
      <div className="progress mb-2" style={{ height: '14px' }}>
        <div
          className="progress-bar bg-success"
          role="progressbar"
          style={{ width: `${deliveredPct}%` }}
          aria-valuenow={deliveredNum}
          aria-valuemin="0"
          aria-valuemax={totalNum}
          title={`Verified Delivered: ${deliveredNum} ${unit}`}
        />
        <div
          className="progress-bar bg-warning"
          role="progressbar"
          style={{ width: `${reservedPct}%` }}
          aria-valuenow={reservedNum}
          aria-valuemin="0"
          aria-valuemax={totalNum}
          title={`Active Reserved: ${reservedNum} ${unit}`}
        />
      </div>
      <div className="d-flex flex-wrap gap-3 small text-muted">
        <span>
          <strong className="text-dark">Total:</strong> {totalNum} {unit}
        </span>
        <span>
          <span className="badge bg-warning text-dark me-1">Reserved</span>
          {reservedNum} {unit}
        </span>
        <span>
          <span className="badge bg-success me-1">Delivered</span>
          {deliveredNum} {unit}
        </span>
        <span>
          <strong className="text-dark">Remaining:</strong> {remainingNum} {unit}
        </span>
      </div>
    </div>
  );
}
