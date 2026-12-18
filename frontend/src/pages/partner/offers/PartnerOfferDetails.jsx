import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { getMyOfferById, withdrawOffer } from '../../../api/offerApi';
import ConfirmModal from '../../../components/ConfirmModal';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import QuantityProgressBar from '../../../components/QuantityProgressBar';
import { OFFER_STATUSES } from '../../../utils/constants';

const APPROACHING_EXPIRY_HOURS = 24;

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

function isApproachingDeadline(availableUntil, status) {
  if (!availableUntil || status !== OFFER_STATUSES.AVAILABLE) {
    return false;
  }
  const diffMs = new Date(availableUntil).getTime() - Date.now();
  return diffMs > 0 && diffMs <= APPROACHING_EXPIRY_HOURS * 60 * 60 * 1000;
}

export default function PartnerOfferDetails() {
  const { id } = useParams();
  const location = useLocation();
  const [offer, setOffer] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState(location.state?.message || '');

  const [withdrawOpen, setWithdrawOpen] = useState(false);
  const [withdrawReason, setWithdrawReason] = useState('');
  const [withdrawError, setWithdrawError] = useState('');
  const [withdrawing, setWithdrawing] = useState(false);

  const loadOffer = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getMyOfferById(id);
      setOffer(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load resource offer.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadOffer();
  }, [loadOffer]);

  const handleConfirmWithdraw = async () => {
    if (withdrawing) {
      return;
    }
    if (!withdrawReason.trim()) {
      setWithdrawError('Withdrawal reason is required.');
      return;
    }

    setWithdrawing(true);
    setApiError('');
    setActionMessage('');
    try {
      const updated = await withdrawOffer(id, withdrawReason.trim());
      setOffer(updated);
      setWithdrawOpen(false);
      setWithdrawReason('');
      setActionMessage('Resource offer withdrawn successfully.');
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to withdraw resource offer.');
      setWithdrawOpen(false);
      await loadOffer();
    } finally {
      setWithdrawing(false);
    }
  };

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
          <Link to="/partner/offers" className="btn btn-secondary btn-sm">
            Back to My Offers
          </Link>
        </div>
      </div>
    );
  }

  const isActive = offer.status === OFFER_STATUSES.AVAILABLE;
  const approachingExpiry = isApproachingDeadline(offer.availableUntil, offer.status);

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <Link to="/partner/offers" className="btn btn-outline-secondary btn-sm">
            Back to My Offers
          </Link>
          {isActive && (
            <div className="d-flex gap-2">
              <Link to={`/partner/offers/${offer.id}/edit`} className="btn btn-outline-primary btn-sm">
                Edit Resource Offer
              </Link>
              <button
                type="button"
                className="btn btn-outline-danger btn-sm"
                onClick={() => {
                  setWithdrawReason('');
                  setWithdrawError('');
                  setWithdrawOpen(true);
                }}
              >
                Withdraw Resource Offer
              </button>
            </div>
          )}
        </div>

        {approachingExpiry && (
          <div className="alert alert-warning" role="alert">
            <strong>Approaching Availability Deadline:</strong> This offer expires on{' '}
            {formatDateTime(offer.availableUntil)}.
          </div>
        )}

        {actionMessage && (
          <div className="alert alert-success" role="status">
            {actionMessage}
          </div>
        )}

        {apiError && (
          <div className="alert alert-danger" role="alert">
            {apiError}
          </div>
        )}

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
                    <div>
                      <strong>Withdrawal Reason:</strong> {offer.withdrawalReason}
                    </div>
                    <div className="small mt-1">
                      Withdrawn At: {formatDateTime(offer.withdrawnAt)}
                    </div>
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

        <ConfirmModal
          isOpen={withdrawOpen}
          title="Withdraw Resource Offer"
          message={`Withdraw Offer #${offer.id} ("${offer.resourceName}", status: ${offer.status})? This prevents future allocations from using this offer.`}
          confirmLabel="Confirm Withdraw"
          confirmVariant="danger"
          submitting={withdrawing}
          onConfirm={handleConfirmWithdraw}
          onCancel={() => !withdrawing && setWithdrawOpen(false)}
        >
          <div>
            <label htmlFor="details-withdraw-reason" className="form-label small">
              Withdrawal Reason
            </label>
            <textarea
              id="details-withdraw-reason"
              className={`form-control ${withdrawError ? 'is-invalid' : ''}`}
              rows="3"
              maxLength={1000}
              value={withdrawReason}
              onChange={(e) => {
                setWithdrawReason(e.target.value);
                if (e.target.value.trim()) {
                  setWithdrawError('');
                }
              }}
              placeholder="Explain why this offer is being withdrawn"
              disabled={withdrawing}
            />
            {withdrawError && <div className="invalid-feedback">{withdrawError}</div>}
          </div>
        </ConfirmModal>
      </div>
    </div>
  );
}
