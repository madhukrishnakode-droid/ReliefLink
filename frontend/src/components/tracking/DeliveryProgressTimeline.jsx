function formatTimestamp(value) {
  if (!value) return 'Pending';
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? String(value) : parsed.toLocaleString();
}

export default function DeliveryProgressTimeline({ details }) {
  if (!details) return null;

  const isInTransit = details.deliveryStatus === 'PICKED_UP' && !details.deliveredAt;
  const isDeliveredOrLater = Boolean(details.deliveredAt || details.confirmedAt);

  const steps = [
    {
      label: 'Assignment created',
      timestamp: details.assignedAt,
      done: Boolean(details.assignedAt)
    },
    {
      label: 'Assignment accepted',
      timestamp: details.acceptedAt,
      done: Boolean(details.acceptedAt)
    },
    {
      label: 'Tracking started',
      timestamp: details.trackingStartedAt,
      done: Boolean(details.trackingStartedAt)
    },
    {
      label: 'Resources picked up',
      timestamp: details.pickedUpAt,
      done: Boolean(details.pickedUpAt)
    },
    {
      label: 'Resources in transit',
      timestamp: isInTransit
        ? details.lastUpdatedAt || details.pickedUpAt
        : isDeliveredOrLater
          ? details.pickedUpAt
          : null,
      done: isInTransit || isDeliveredOrLater,
      current: isInTransit
    },
    {
      label: 'Physical delivery completed',
      timestamp: details.deliveredAt,
      done: Boolean(details.deliveredAt)
    },
    {
      label: 'Delivery verified',
      timestamp: details.confirmedAt,
      done: Boolean(details.confirmedAt)
    }
  ];

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-3">
        <h2 className="h6 mb-3">Delivery Progress Timeline</h2>
        <div className="d-flex flex-column gap-2">
          {steps.map((step, index) => (
            <div
              key={step.label}
              className={`d-flex justify-content-between align-items-center p-2 rounded border ${
                step.current
                  ? 'border-primary bg-primary-subtle'
                  : step.done
                    ? 'border-success-subtle bg-light'
                    : 'bg-white text-muted'
              }`}
            >
              <div className="d-flex align-items-center gap-2">
                <span
                  className={`badge rounded-pill ${
                    step.done ? 'bg-success' : 'bg-secondary'
                  }`}
                >
                  {index + 1}
                </span>
                <span className="small fw-semibold">{step.label}</span>
              </div>
              <span className="small">{formatTimestamp(step.timestamp)}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
