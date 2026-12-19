import DispatchStatusBadge from '../DispatchStatusBadge';
import TrackingStatusBadge from './TrackingStatusBadge';

export function formatDistance(meters) {
  if (typeof meters !== 'number' || Number.isNaN(meters) || meters <= 0) {
    return '0 m';
  }
  if (meters < 1000) {
    return `${Math.round(meters)} m`;
  }
  return `${(meters / 1000).toFixed(2)} km`;
}

export default function TrackingSummaryCard({ details }) {
  if (!details) return null;

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-3">
        <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
          <div>
            <div className="text-muted small">Delivery Reference</div>
            <h2 className="h5 mb-0">{details.deliveryReference}</h2>
          </div>
          <div className="d-flex flex-wrap gap-2">
            <DispatchStatusBadge status={details.deliveryStatus} />
            <TrackingStatusBadge
              status={details.trackingStatus}
              freshness={details.signalFreshness}
            />
          </div>
        </div>

        <div className="row g-2 small">
          <div className="col-sm-6 col-md-4">
            <div className="text-muted">Category</div>
            <div className="fw-semibold">{details.category}</div>
          </div>
          <div className="col-sm-6 col-md-4">
            <div className="text-muted">Delivery Area</div>
            <div className="fw-semibold">{details.deliveryArea}</div>
          </div>
          <div className="col-sm-6 col-md-4">
            <div className="text-muted">Last Updated</div>
            <div className="fw-semibold">
              {details.lastUpdatedAt ? new Date(details.lastUpdatedAt).toLocaleString() : '—'}
            </div>
          </div>

          {details.authorizedForPreciseTracking && (
            <>
              <div className="col-sm-6 col-md-4">
                <div className="text-muted">Resource</div>
                <div className="fw-semibold">
                  {details.resourceName} ({details.allocatedQty} {details.unit})
                </div>
              </div>
              <div className="col-sm-6 col-md-4">
                <div className="text-muted">Pickup Area</div>
                <div className="fw-semibold">{details.pickupArea || '—'}</div>
              </div>
              <div className="col-sm-6 col-md-4">
                <div className="text-muted">Volunteer</div>
                <div className="fw-semibold">{details.volunteerName || 'Unassigned'}</div>
              </div>
              <div className="col-sm-6 col-md-4">
                <div className="text-muted">Approx. Recorded Distance</div>
                <div className="fw-semibold">{formatDistance(details.totalDistanceMeters)}</div>
              </div>
              <div className="col-sm-6 col-md-4">
                <div className="text-muted">Recorded GPS Points</div>
                <div className="fw-semibold">{details.pointCount ?? 0}</div>
              </div>
              {details.stopReason && (
                <div className="col-12">
                  <div className="text-muted">Tracking Stop Reason</div>
                  <div className="fw-semibold">{details.stopReason}</div>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
