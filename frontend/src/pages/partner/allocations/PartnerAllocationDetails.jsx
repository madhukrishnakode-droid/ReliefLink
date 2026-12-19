import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getPartnerAllocationById } from '../../../api/allocationApi';
import AllocationStatusBadge from '../../../components/AllocationStatusBadge';
import DispatchStatusBadge from '../../../components/DispatchStatusBadge';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';
import VerificationStatusBadge from '../../../components/VerificationStatusBadge';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import QuantityProgressBar from '../../../components/QuantityProgressBar';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function PartnerAllocationDetails() {
  const { id } = useParams();
  const [allocation, setAllocation] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadAllocation = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getPartnerAllocationById(id);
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
          <Link className="btn btn-outline-secondary btn-sm" to="/partner/allocations">
            Back to My Allocations
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="row justify-content-center">
      <div className="col-lg-10">
        <div className="mb-3">
          <Link className="btn btn-outline-secondary btn-sm" to="/partner/allocations">
            &larr; Back to My Allocations
          </Link>
        </div>

        <div className="card shadow-sm mb-4">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
              <div>
                <h1 className="h4 mb-1">Allocation #{allocation.id}</h1>
                <div className="text-muted small">
                  Offer #{allocation.offerId}: {allocation.resourceName} &middot; Created{' '}
                  {formatDateTime(allocation.createdAt)}
                </div>
              </div>
              <AllocationStatusBadge status={allocation.status} />
            </div>

            <div className="row g-3 mb-3">
              <div className="col-md-4">
                <div className="text-muted small">Reserved Quantity</div>
                <div className="fw-semibold">
                  {allocation.allocatedQty} {allocation.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Coordination Scope</div>
                <div>{allocation.crossArea ? 'Cross-Area Coordination' : 'Same Approximate Area'}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Dispatch Status</div>
                <div>
                  {allocation.hasDispatchTask ? (
                    <DispatchStatusBadge status={allocation.dispatchStatus} />
                  ) : (
                    'Pending Dispatch Scheduling'
                  )}
                </div>
              </div>
            </div>

            {allocation.hasDispatchTask && (
              <div className="border rounded p-3 bg-light mb-3 small">
                <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                  <div className="fw-semibold">Handover &amp; Dispatch Schedule (Task #{allocation.dispatchTaskId})</div>
                  <div className="d-flex flex-wrap align-items-center gap-2">
                    {allocation.dispatchVerificationStatus && (
                      <VerificationStatusBadge status={allocation.dispatchVerificationStatus} />
                    )}
                    <Link
                      className="btn btn-primary btn-sm"
                      to={`/tracking/${allocation.dispatchTaskId}`}
                    >
                      Track Delivery
                    </Link>
                  </div>
                </div>
                <div className="row g-2">
                  <div className="col-md-6">
                    <strong>Planned Pickup:</strong> {formatDateTime(allocation.dispatchPlannedPickupAt)}
                  </div>
                  <div className="col-md-6">
                    <strong>Planned Delivery:</strong> {formatDateTime(allocation.dispatchPlannedDeliveryAt)}
                  </div>
                  <div className="col-md-6">
                    <strong>Actual Pickup:</strong> {formatDateTime(allocation.dispatchPickedUpAt)}
                  </div>
                  <div className="col-md-6">
                    <strong>Actual Delivery:</strong> {formatDateTime(allocation.dispatchDeliveredAt)}
                  </div>
                  {allocation.dispatchConfirmedAt && (
                    <div className="col-12 text-success">
                      <strong>Verified Contribution Confirmed At:</strong> {formatDateTime(allocation.dispatchConfirmedAt)}
                    </div>
                  )}
                  {allocation.dispatchRemarks && (
                    <div className="col-12">
                      <strong>Handover Instructions:</strong> {allocation.dispatchRemarks}
                    </div>
                  )}
                </div>
              </div>
            )}

            {allocation.cancellationReason && (
              <div className="alert alert-secondary mb-0">
                <strong>Cancellation Reason:</strong> {allocation.cancellationReason}
              </div>
            )}
          </div>
        </div>

        <div className="row g-4 mb-4">
          <div className="col-md-6">
            <div className="card shadow-sm h-100">
              <div className="card-body p-4">
                <div className="d-flex justify-content-between align-items-center mb-2">
                  <h2 className="h6 mb-0">Your Resource Offer #{allocation.offerId}</h2>
                  <OfferStatusBadge status={allocation.offerStatus} availableFrom={allocation.offerAvailableFrom} />
                </div>
                <div className="small text-muted mb-3">
                  {allocation.resourceName} &middot; Area: {allocation.offerArea}
                </div>
                {allocation.offerQuantities && (
                  <QuantityProgressBar
                    label="Offer Quantity Summary"
                    total={allocation.offerQuantities.totalQuantity}
                    reserved={allocation.offerQuantities.activeReservedQuantity}
                    delivered={allocation.offerQuantities.verifiedDeliveredQuantity}
                    remaining={allocation.offerQuantities.remainingAllocatableQuantity}
                    unit={allocation.unit}
                    indicator={allocation.offerQuantities.allocationIndicator}
                  />
                )}
                <div className="mt-3">
                  <Link className="btn btn-outline-primary btn-sm" to={`/partner/offers/${allocation.offerId}`}>
                    View Offer Details
                  </Link>
                </div>
              </div>
            </div>
          </div>

          <div className="col-md-6">
            <div className="card shadow-sm h-100">
              <div className="card-body p-4">
                <div className="d-flex justify-content-between align-items-center mb-2">
                  <h2 className="h6 mb-0">Target Community Need Summary</h2>
                  <div className="d-flex gap-1">
                    <UrgencyBadge urgency={allocation.needUrgency} />
                    <NeedStatusBadge status={allocation.needStatus} />
                  </div>
                </div>
                <div className="row g-2 small mt-2">
                  <div className="col-6">
                    <div className="text-muted">Need ID</div>
                    <div>#{allocation.needId}</div>
                  </div>
                  <div className="col-6">
                    <div className="text-muted">Category</div>
                    <div>{allocation.needCategory}</div>
                  </div>
                  <div className="col-6">
                    <div className="text-muted">Approximate Area</div>
                    <div>{allocation.needArea}</div>
                  </div>
                  <div className="col-6">
                    <div className="text-muted">Household Size Band</div>
                    <div>{allocation.needHouseholdSizeBand || 'NOT_SPECIFIED'}</div>
                  </div>
                  <div className="col-12">
                    <div className="text-muted">Validity Deadline</div>
                    <div>{formatDateTime(allocation.needValidUntil)}</div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Allocation Timeline</h2>
            {!allocation.auditHistory || allocation.auditHistory.length === 0 ? (
              <p className="text-muted small mb-0">No events recorded yet.</p>
            ) : (
              <ul className="list-group list-group-flush">
                {allocation.auditHistory.map((event) => (
                  <li key={event.id} className="list-group-item px-0">
                    <div className="d-flex justify-content-between align-items-start gap-2">
                      <div>
                        <span className="badge bg-secondary me-2">{event.action}</span>
                        <span>{event.description}</span>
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
