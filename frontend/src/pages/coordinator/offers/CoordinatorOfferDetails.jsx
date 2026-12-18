import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getCoordinatorOfferById } from '../../../api/offerApi';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import QuantityProgressBar from '../../../components/QuantityProgressBar';
import StatusBadge from '../../../components/StatusBadge';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorOfferDetails() {
  const { id } = useParams();
  const [offer, setOffer] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadOffer = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getCoordinatorOfferById(id);
      setOffer(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load resource offer details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadOffer();
  }, [loadOffer]);

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading offer details...</span>
        </div>
      </div>
    );
  }

  if (!offer) {
    return (
      <div className="row justify-content-center">
        <div className="col-lg-8">
          <div className="alert alert-danger" role="alert">
            {apiError || 'Resource offer not found.'}
          </div>
          <Link to="/coordinator/offers" className="btn btn-secondary btn-sm">
            Back to Resource Offers
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="d-flex justify-content-between align-items-center mb-3">
          <Link to="/coordinator/offers" className="btn btn-outline-secondary btn-sm">
            Back to Resource Offers
          </Link>
          <span className="text-muted small">Read-only coordination view</span>
        </div>

        <div className="card shadow-sm mb-4">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
              <div>
                <h1 className="h4 mb-1">{offer.resourceName}</h1>
                <div className="text-muted small">
                  Offer #{offer.id} &middot; {offer.category}
                </div>
              </div>
              <OfferStatusBadge status={offer.status} availableFrom={offer.availableFrom} />
            </div>

            <div className="row g-3">
              <div className="col-md-6">
                <div className="text-muted small">Partner Organization</div>
                <div className="fw-medium d-flex align-items-center gap-2">
                  <span>{offer.partnerName}</span>
                  <StatusBadge status={offer.partnerVerificationStatus} />
                </div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Partner Coordination Contact</div>
                <div>
                  {offer.partnerContactPerson} ({offer.partnerContactNumber})
                </div>
              </div>
              <div className="col-12">
                <QuantityProgressBar
                  label="Offer Quantity Breakdown"
                  total={offer.quantity}
                  reserved={offer.reservedQuantity ?? 0}
                  delivered={offer.deliveredQuantity ?? 0}
                  remaining={offer.remainingQuantity}
                  unit={offer.unit}
                />
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Offered Quantity</div>
                <div className="fw-medium">
                  {offer.quantity} {offer.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Reserved / Delivered</div>
                <div>
                  {offer.reservedQuantity ?? 0} / {offer.deliveredQuantity ?? 0} {offer.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Remaining Quantity</div>
                <div className="fw-medium">
                  {offer.remainingQuantity ?? offer.quantity} {offer.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Approximate Area</div>
                <div>{offer.area}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Available From</div>
                <div>{formatDateTime(offer.availableFrom)}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Available Until</div>
                <div>{formatDateTime(offer.availableUntil)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Created At</div>
                <div>{formatDateTime(offer.createdAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Last Updated</div>
                <div>{formatDateTime(offer.updatedAt)}</div>
              </div>
              <div className="col-12">
                <div className="text-muted small">Description</div>
                <div className="border rounded p-2 bg-light">
                  {offer.description || 'No additional description provided.'}
                </div>
              </div>
              {offer.withdrawalReason && (
                <div className="col-12">
                  <div className="alert alert-danger mb-0">
                    <strong>Withdrawal Reason:</strong> {offer.withdrawalReason}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Offer Audit History</h2>
            {!offer.auditHistory || offer.auditHistory.length === 0 ? (
              <p className="text-muted small mb-0">No audit events recorded yet.</p>
            ) : (
              <ul className="list-group list-group-flush">
                {offer.auditHistory.map((event) => (
                  <li key={event.id} className="list-group-item px-0">
                    <div className="d-flex justify-content-between align-items-start gap-2">
                      <div>
                        <span className="badge bg-secondary me-2">{event.action}</span>
                        <span>{event.description}</span>
                        <div className="small text-muted mt-1">Actor: {event.actorName}</div>
                      </div>
                      <span className="small text-muted text-nowrap">
                        {formatDateTime(event.createdAt)}
                      </span>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
