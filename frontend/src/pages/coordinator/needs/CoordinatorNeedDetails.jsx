import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { cancelNeed, getNeedById, rejectNeed, verifyNeed } from '../../../api/needApi';
import ConfirmModal from '../../../components/ConfirmModal';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';
import QuantityProgressBar from '../../../components/QuantityProgressBar';
import { NEED_STATUSES } from '../../../utils/constants';

const APPROACHING_EXPIRY_HOURS = 24;

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

function isApproachingDeadline(validUntil, status) {
  if (!validUntil) {
    return false;
  }
  if (![NEED_STATUSES.PENDING, NEED_STATUSES.OPEN, NEED_STATUSES.PARTIALLY_FULFILLED].includes(status)) {
    return false;
  }
  const diffMs = new Date(validUntil).getTime() - Date.now();
  return diffMs > 0 && diffMs <= APPROACHING_EXPIRY_HOURS * 60 * 60 * 1000;
}

export default function CoordinatorNeedDetails() {
  const { id } = useParams();
  const location = useLocation();
  const [need, setNeed] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState(location.state?.message || '');

  const [verifyRemarks, setVerifyRemarks] = useState('');
  const [reasonInput, setReasonInput] = useState('');
  const [reasonError, setReasonError] = useState('');
  const [modalMode, setModalMode] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const loadNeed = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getNeedById(id);
      setNeed(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load community need details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadNeed();
  }, [loadNeed]);

  const openModal = (mode) => {
    setReasonInput('');
    setReasonError('');
    setVerifyRemarks('');
    setApiError('');
    setActionMessage('');
    setModalMode(mode);
  };

  const closeModal = () => {
    if (submitting) {
      return;
    }
    setModalMode(null);
    setReasonError('');
  };

  const handleConfirmAction = async () => {
    if (!modalMode || submitting) {
      return;
    }

    if ((modalMode === 'REJECT' || modalMode === 'CANCEL') && !reasonInput.trim()) {
      setReasonError(
        modalMode === 'REJECT' ? 'Rejection reason is required.' : 'Cancellation reason is required.'
      );
      return;
    }

    setSubmitting(true);
    setApiError('');
    setActionMessage('');

    try {
      let updated;
      if (modalMode === 'VERIFY') {
        updated = await verifyNeed(id, verifyRemarks);
        setActionMessage('Community need verified and opened for future resource matching.');
      } else if (modalMode === 'REJECT') {
        updated = await rejectNeed(id, reasonInput.trim());
        setActionMessage('Community need rejected with reason recorded.');
      } else if (modalMode === 'CANCEL') {
        updated = await cancelNeed(id, reasonInput.trim());
        setActionMessage('Community need cancelled.');
      }
      setNeed(updated);
      setModalMode(null);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to perform action on this need.');
      setModalMode(null);
      await loadNeed();
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading community need...</span>
        </div>
      </div>
    );
  }

  if (!need) {
    return (
      <div className="row justify-content-center">
        <div className="col-lg-8">
          <div className="alert alert-danger" role="alert">
            {apiError || 'Community need not found.'}
          </div>
          <Link to="/coordinator/needs" className="btn btn-secondary btn-sm">
            Back to Community Needs
          </Link>
        </div>
      </div>
    );
  }

  const status = need.status;
  const isPending = status === NEED_STATUSES.PENDING;
  const isOpen = status === NEED_STATUSES.OPEN;
  const isPartiallyFulfilled = status === NEED_STATUSES.PARTIALLY_FULFILLED;
  const canEdit = isPending || isOpen || isPartiallyFulfilled;
  const canCancel = isPending || isOpen;
  const approachingExpiry = isApproachingDeadline(need.validUntil, status);

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <Link to="/coordinator/needs" className="btn btn-outline-secondary btn-sm">
            Back to Community Needs
          </Link>
          <div className="d-flex flex-wrap gap-2">
            {canEdit && (
              <Link to={`/coordinator/needs/${need.id}/edit`} className="btn btn-outline-primary btn-sm">
                Edit Need
              </Link>
            )}
            {(need.status === NEED_STATUSES.OPEN || need.status === NEED_STATUSES.PARTIALLY_FULFILLED) &&
              Number(need.remainingQuantity ?? need.quantity) > 0 && (
                <Link to={`/coordinator/matching/${need.id}`} className="btn btn-primary btn-sm">
                  Find Matching Offers
                </Link>
              )}
            {isPending && (
              <>
                <button
                  type="button"
                  className="btn btn-success btn-sm"
                  onClick={() => openModal('VERIFY')}
                >
                  Verify Need
                </button>
                <button
                  type="button"
                  className="btn btn-danger btn-sm"
                  onClick={() => openModal('REJECT')}
                >
                  Reject Need
                </button>
              </>
            )}
            {canCancel && (
              <button
                type="button"
                className="btn btn-outline-danger btn-sm"
                onClick={() => openModal('CANCEL')}
              >
                Cancel Need
              </button>
            )}
          </div>
        </div>

        <div className="alert alert-warning small" role="note">
          <strong>Non-Emergency Coordination Notice:</strong> ReliefLink coordinates humanitarian
          supplies only. Immediate life or safety emergencies must be directed to official
          emergency services.
        </div>

        {approachingExpiry && (
          <div className="alert alert-warning" role="alert">
            <strong>Approaching Validity Deadline:</strong> This need expires on{' '}
            {formatDateTime(need.validUntil)}.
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
                <h1 className="h4 mb-1">
                  Need #{need.id}: {need.category}
                </h1>
                <div className="text-muted small">Approximate Area: {need.area}</div>
              </div>
              <div className="d-flex align-items-center gap-2">
                <UrgencyBadge urgency={need.urgency} />
                <NeedStatusBadge status={need.status} />
              </div>
            </div>

            <div className="row g-3">
              <div className="col-12">
                <QuantityProgressBar
                  label="Quantity Allocation Breakdown"
                  total={need.quantity}
                  reserved={need.allocatedQuantity ?? 0}
                  delivered={need.verifiedDeliveredQuantity ?? 0}
                  remaining={need.remainingQuantity}
                  unit={need.unit}
                  indicator={need.allocationIndicator}
                  showFulfilmentPct
                />
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Required Quantity</div>
                <div className="fw-medium">
                  {need.quantity} {need.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Allocated Quantity</div>
                <div>
                  {need.allocatedQuantity ?? 0} {need.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Remaining Quantity</div>
                <div>
                  {need.remainingQuantity ?? need.quantity} {need.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Household Size Band</div>
                <div>{need.householdSizeBand || 'NOT_SPECIFIED'}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Validity Deadline</div>
                <div>{formatDateTime(need.validUntil)}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Created By</div>
                <div>
                  {need.creatorName} ({need.creatorEmail})
                </div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Created At</div>
                <div>{formatDateTime(need.createdAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Last Updated</div>
                <div>{formatDateTime(need.updatedAt)}</div>
              </div>
              <div className="col-12">
                <div className="text-muted small">Description</div>
                <div className="border rounded p-2 bg-light">
                  {need.description || 'No additional description provided.'}
                </div>
              </div>
              {(need.verifiedAt || need.verificationRemarks) && (
                <div className="col-12">
                  <div className="text-muted small">Decision Information</div>
                  <div className="border rounded p-2 bg-light">
                    <div>
                      <strong>Decision By:</strong> {need.verifiedByName || 'Coordinator'}{' '}
                      {need.verifiedByEmail ? `(${need.verifiedByEmail})` : ''} at{' '}
                      {formatDateTime(need.verifiedAt)}
                    </div>
                    {need.verificationRemarks && (
                      <div className="mt-1">
                        <strong>Remarks / Reason:</strong> {need.verificationRemarks}
                      </div>
                    )}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Need Audit History</h2>
            {!need.auditHistory || need.auditHistory.length === 0 ? (
              <p className="text-muted small mb-0">No audit events recorded yet.</p>
            ) : (
              <ul className="list-group list-group-flush">
                {need.auditHistory.map((event) => (
                  <li key={event.id} className="list-group-item px-0">
                    <div className="d-flex justify-content-between align-items-start gap-2">
                      <div>
                        <span className="badge bg-secondary me-2">{event.action}</span>
                        <span>{event.description}</span>
                        <div className="small text-muted mt-1">
                          Actor: {event.actorName}
                          {event.actorEmail ? ` (${event.actorEmail})` : ''}
                        </div>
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
          isOpen={modalMode === 'VERIFY'}
          title="Verify Community Need"
          message={`Confirm verification for Need #${need.id} (${need.quantity} ${need.unit} ${need.category} in ${need.area})?`}
          confirmLabel="Confirm Verify"
          confirmVariant="success"
          submitting={submitting}
          onConfirm={handleConfirmAction}
          onCancel={closeModal}
        >
          <div>
            <label htmlFor="verify-need-remarks" className="form-label small">
              Verification Remarks (Optional)
            </label>
            <textarea
              id="verify-need-remarks"
              className="form-control"
              rows="2"
              maxLength={1000}
              value={verifyRemarks}
              onChange={(e) => setVerifyRemarks(e.target.value)}
              placeholder="Optional verification notes"
              disabled={submitting}
            />
          </div>
        </ConfirmModal>

        <ConfirmModal
          isOpen={modalMode === 'REJECT'}
          title="Reject Community Need"
          message={`Provide a clear rejection reason for Need #${need.id}.`}
          confirmLabel="Confirm Reject"
          confirmVariant="danger"
          submitting={submitting}
          onConfirm={handleConfirmAction}
          onCancel={closeModal}
        >
          <div>
            <label htmlFor="reject-need-reason" className="form-label small">
              Rejection Reason
            </label>
            <textarea
              id="reject-need-reason"
              className={`form-control ${reasonError ? 'is-invalid' : ''}`}
              rows="3"
              maxLength={1000}
              value={reasonInput}
              onChange={(e) => {
                setReasonInput(e.target.value);
                if (e.target.value.trim()) {
                  setReasonError('');
                }
              }}
              placeholder="Explain why this need is rejected"
              disabled={submitting}
            />
            {reasonError && <div className="invalid-feedback">{reasonError}</div>}
          </div>
        </ConfirmModal>

        <ConfirmModal
          isOpen={modalMode === 'CANCEL'}
          title="Cancel Community Need"
          message={`Cancelling Need #${need.id} prevents it from being matched with future resource offers.`}
          confirmLabel="Confirm Cancel"
          confirmVariant="danger"
          submitting={submitting}
          onConfirm={handleConfirmAction}
          onCancel={closeModal}
        >
          <div>
            <label htmlFor="cancel-need-reason" className="form-label small">
              Cancellation Reason
            </label>
            <textarea
              id="cancel-need-reason"
              className={`form-control ${reasonError ? 'is-invalid' : ''}`}
              rows="3"
              maxLength={1000}
              value={reasonInput}
              onChange={(e) => {
                setReasonInput(e.target.value);
                if (e.target.value.trim()) {
                  setReasonError('');
                }
              }}
              placeholder="Explain why this need is being cancelled"
              disabled={submitting}
            />
            {reasonError && <div className="invalid-feedback">{reasonError}</div>}
          </div>
        </ConfirmModal>
      </div>
    </div>
  );
}
