import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { cancelAllocation, getCoordinatorAllocationById } from '../../../api/allocationApi';
import AllocationStatusBadge from '../../../components/AllocationStatusBadge';
import ConfirmModal from '../../../components/ConfirmModal';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import QuantityProgressBar from '../../../components/QuantityProgressBar';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorAllocationDetails() {
  const { id } = useParams();
  const [allocation, setAllocation] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [cancelOpen, setCancelOpen] = useState(false);
  const [cancelReason, setCancelReason] = useState('');
  const [reasonError, setReasonError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadAllocation = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getCoordinatorAllocationById(id);
      setAllocation(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load allocation details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadAllocation();
  }, [loadAllocation]);

  const handleConfirmCancel = async () => {
    if (!cancelReason.trim()) {
      setReasonError('Cancellation reason is required.');
      return;
    }
    setSubmitting(true);
    setApiError('');
    try {
      const updated = await cancelAllocation(allocation.id, cancelReason.trim());
      setAllocation(updated);
      setCancelOpen(false);
      setCancelReason('');
      setActionMessage(`Allocation #${updated.id} cancelled and reserved quantity released.`);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to cancel allocation.');
      setCancelOpen(false);
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading allocation...</span>
        </div>
      </div>
    );
  }

  if (!allocation) {
    return (
      <div className="card shadow-sm">
        <div className="card-body p-4">
          <div className="alert alert-danger">{apiError || 'Allocation not found.'}</div>
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/allocations">
            Back to Allocations
          </Link>
        </div>
      </div>
    );
  }

  const canCancel = allocation.status === 'RESERVED' && !allocation.hasDispatchTask;

  return (
    <div className="row justify-content-center">
      <div className="col-lg-10">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/allocations">
            &larr; Back to Allocations
          </Link>
          <div className="d-flex gap-2">
            {allocation.status === 'RESERVED' && (
              <Link
                className="btn btn-primary btn-sm"
                to={`/coordinator/dispatch/create?allocationId=${allocation.id}`}
              >
                Create Dispatch
              </Link>
            )}
            {allocation.hasDispatchTask && (
              <Link
                className="btn btn-outline-primary btn-sm"
                to={`/coordinator/dispatch/${allocation.dispatchTaskId}`}
              >
                View Dispatch #{allocation.dispatchTaskId}
              </Link>
            )}
            {allocation.status === 'RESERVED' && (!allocation.hasDispatchTask || allocation.dispatchStatus === 'CANCELLED') && (
              <button
                type="button"
                className="btn btn-outline-danger btn-sm"
                onClick={() => {
                  setCancelReason('');
                  setReasonError('');
                  setCancelOpen(true);
                }}
              >
                Cancel Allocation
              </button>
            )}
          </div>
        </div>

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
                <h1 className="h4 mb-1">Allocation #{allocation.id}</h1>
                <div className="text-muted small">
                  Reserved: {allocation.allocatedQty} {allocation.unit} &middot; Created{' '}
                  {formatDateTime(allocation.createdAt)}
                </div>
              </div>
              <div className="d-flex align-items-center gap-2">
                {allocation.crossArea ? (
                  <span className="badge bg-warning text-dark">Cross-Area Match</span>
                ) : (
                  <span className="badge bg-success">Same Area Match</span>
                )}
                <AllocationStatusBadge status={allocation.status} />
              </div>
            </div>

            <div className="row g-3 mb-3">
              <div className="col-md-4">
                <div className="text-muted small">Allocated Quantity</div>
                <div className="fw-semibold">
                  {allocation.allocatedQty} {allocation.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Created By Coordinator</div>
                <div>
                  {allocation.createdByName} ({allocation.createdByEmail})
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Dispatch Status</div>
                <div>
                  {allocation.hasDispatchTask
                    ? `${allocation.dispatchStatus} (Task #${allocation.dispatchTaskId})`
                    : 'Not yet dispatched'}
                </div>
              </div>
            </div>

            {allocation.cancellationReason && (
              <div className="alert alert-secondary mb-0">
                <div>
                  <strong>Cancellation Reason:</strong> {allocation.cancellationReason}
                </div>
                <div className="small mt-1">
                  Cancelled By: {allocation.cancelledByName || 'Coordinator'} at{' '}
                  {formatDateTime(allocation.cancelledAt)}
                </div>
              </div>
            )}
          </div>
        </div>

        <div className="row g-4 mb-4">
          <div className="col-md-6">
            <div className="card shadow-sm h-100">
              <div className="card-body p-4">
                <div className="d-flex justify-content-between align-items-center mb-2">
                  <h2 className="h6 mb-0">Community Need #{allocation.needId}</h2>
                  <div className="d-flex gap-1">
                    <UrgencyBadge urgency={allocation.needUrgency} />
                    <NeedStatusBadge status={allocation.needStatus} />
                  </div>
                </div>
                <div className="small text-muted mb-3">
                  {allocation.needCategory} &middot; Area: {allocation.needArea} &middot; Valid Until:{' '}
                  {formatDateTime(allocation.needValidUntil)}
                </div>
                {allocation.needQuantities && (
                  <QuantityProgressBar
                    label="Need Quantities"
                    total={allocation.needQuantities.totalQuantity}
                    reserved={allocation.needQuantities.activeReservedQuantity}
                    delivered={allocation.needQuantities.verifiedDeliveredQuantity}
                    remaining={allocation.needQuantities.remainingAllocatableQuantity}
                    unit={allocation.unit}
                    indicator={allocation.needQuantities.allocationIndicator}
                  />
                )}
                <div className="mt-3">
                  <Link className="btn btn-outline-primary btn-sm" to={`/coordinator/needs/${allocation.needId}`}>
                    Open Need Details
                  </Link>
                </div>
              </div>
            </div>
          </div>

          <div className="col-md-6">
            <div className="card shadow-sm h-100">
              <div className="card-body p-4">
                <div className="d-flex justify-content-between align-items-center mb-2">
                  <h2 className="h6 mb-0">Offer #{allocation.offerId}: {allocation.resourceName}</h2>
                  <OfferStatusBadge status={allocation.offerStatus} availableFrom={allocation.offerAvailableFrom} />
                </div>
                <div className="small text-muted mb-3">
                  Partner: {allocation.partnerName} &middot; Area: {allocation.offerArea} &middot; Until:{' '}
                  {formatDateTime(allocation.offerAvailableUntil)}
                </div>
                {allocation.offerQuantities && (
                  <QuantityProgressBar
                    label="Offer Quantities"
                    total={allocation.offerQuantities.totalQuantity}
                    reserved={allocation.offerQuantities.activeReservedQuantity}
                    delivered={allocation.offerQuantities.verifiedDeliveredQuantity}
                    remaining={allocation.offerQuantities.remainingAllocatableQuantity}
                    unit={allocation.unit}
                    indicator={allocation.offerQuantities.allocationIndicator}
                  />
                )}
                <div className="mt-3">
                  <Link className="btn btn-outline-primary btn-sm" to={`/coordinator/offers/${allocation.offerId}`}>
                    Open Offer Details
                  </Link>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Allocation Audit History</h2>
            {!allocation.auditHistory || allocation.auditHistory.length === 0 ? (
              <p className="text-muted small mb-0">No audit events recorded yet.</p>
            ) : (
              <ul className="list-group list-group-flush">
                {allocation.auditHistory.map((event) => (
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
          isOpen={cancelOpen}
          title="Cancel Resource Allocation"
          message={`Cancelling Allocation #${allocation.id} will release ${allocation.allocatedQty} ${allocation.unit} back to Offer #${allocation.offerId}.`}
          confirmLabel="Confirm Cancel"
          confirmVariant="danger"
          submitting={submitting}
          onConfirm={handleConfirmCancel}
          onCancel={() => !submitting && setCancelOpen(false)}
        >
          <div>
            <label htmlFor="cancel-alloc-reason" className="form-label small">
              Cancellation Reason
            </label>
            <textarea
              id="cancel-alloc-reason"
              className={`form-control ${reasonError ? 'is-invalid' : ''}`}
              rows="3"
              maxLength={1000}
              value={cancelReason}
              onChange={(e) => {
                setCancelReason(e.target.value);
                if (e.target.value.trim()) {
                  setReasonError('');
                }
              }}
              placeholder="Explain why this reservation is being cancelled"
              disabled={submitting}
            />
            {reasonError && <div className="invalid-feedback">{reasonError}</div>}
          </div>
        </ConfirmModal>
      </div>
    </div>
  );
}
