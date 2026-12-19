import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import {
  cancelDispatch,
  getCoordinatorDispatchById,
  reassignVolunteer,
  replanDispatch,
  rescheduleDispatch
} from '../../../api/dispatchApi';
import { getVolunteers } from '../../../api/volunteerApi';
import ConfirmModal from '../../../components/ConfirmModal';
import DispatchStatusBadge from '../../../components/DispatchStatusBadge';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

function toInputDateTime(value) {
  if (!value) {
    return '';
  }
  return String(value).slice(0, 16);
}

function normalizeDateTimeInput(value) {
  if (!value) {
    return value;
  }
  return value.length === 16 ? `${value}:00` : value;
}

export default function CoordinatorDispatchDetails() {
  const { id } = useParams();
  const location = useLocation();
  const [dispatch, setDispatch] = useState(null);
  const [volunteers, setVolunteers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState(location.state?.message || '');

  const [modalMode, setModalMode] = useState(null); // REASSIGN | RESCHEDULE | CANCEL | REPLAN
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState('');
  const [targetVolunteerId, setTargetVolunteerId] = useState('');
  const [plannedPickupAt, setPlannedPickupAt] = useState('');
  const [plannedDeliveryAt, setPlannedDeliveryAt] = useState('');
  const [remarks, setRemarks] = useState('');
  const [reason, setReason] = useState('');

  const loadDispatch = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getCoordinatorDispatchById(id);
      setDispatch(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load dispatch task details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadDispatch();
  }, [loadDispatch]);

  const openModal = async (mode) => {
    if (!dispatch) return;
    setModalMode(mode);
    setModalError('');
    setReason('');
    setTargetVolunteerId(dispatch.volunteerId ? String(dispatch.volunteerId) : '');
    setPlannedPickupAt(toInputDateTime(dispatch.plannedPickupAt));
    setPlannedDeliveryAt(toInputDateTime(dispatch.plannedDeliveryAt));
    setRemarks(dispatch.remarks || '');
    if (mode === 'REASSIGN' || mode === 'REPLAN') {
      try {
        const res = await getVolunteers({ size: 50 });
        setVolunteers(res?.content || []);
      } catch {
        setVolunteers([]);
      }
    }
  };

  const closeModal = () => {
    if (submitting) return;
    setModalMode(null);
    setModalError('');
  };

  const handleConfirm = async () => {
    if (!reason.trim()) {
      setModalError('A clear reason is required.');
      return;
    }

    if ((modalMode === 'REASSIGN' || modalMode === 'REPLAN') && !targetVolunteerId) {
      setModalError('Please select a volunteer.');
      return;
    }

    if (modalMode === 'RESCHEDULE' || modalMode === 'REPLAN') {
      if (!plannedPickupAt || !plannedDeliveryAt) {
        setModalError('Both planned pickup and delivery date/time are required.');
        return;
      }
      if (new Date(plannedDeliveryAt) < new Date(plannedPickupAt)) {
        setModalError('Planned delivery cannot be earlier than planned pickup.');
        return;
      }
    }

    setSubmitting(true);
    setModalError('');
    try {
      let updated;
      if (modalMode === 'REASSIGN') {
        updated = await reassignVolunteer(dispatch.id, {
          volunteerId: Number(targetVolunteerId),
          reason: reason.trim()
        });
        setActionMessage(`Volunteer reassigned to ${updated.volunteerName}. Acceptance reset to ASSIGNED.`);
      } else if (modalMode === 'RESCHEDULE') {
        updated = await rescheduleDispatch(dispatch.id, {
          plannedPickupAt: normalizeDateTimeInput(plannedPickupAt),
          plannedDeliveryAt: normalizeDateTimeInput(plannedDeliveryAt),
          reason: reason.trim()
        });
        setActionMessage(`Dispatch #${updated.id} schedule updated.`);
      } else if (modalMode === 'CANCEL') {
        updated = await cancelDispatch(dispatch.id, reason.trim());
        setActionMessage(
          `Dispatch #${updated.id} cancelled. Allocation #${updated.allocationId} returned to RESERVED.`
        );
      } else if (modalMode === 'REPLAN') {
        updated = await replanDispatch(dispatch.id, {
          volunteerId: Number(targetVolunteerId),
          plannedPickupAt: normalizeDateTimeInput(plannedPickupAt),
          plannedDeliveryAt: normalizeDateTimeInput(plannedDeliveryAt),
          remarks: remarks.trim() || null,
          reason: reason.trim()
        });
        setActionMessage(`Dispatch #${updated.id} replanned and assigned to ${updated.volunteerName}.`);
      }
      setDispatch(updated);
      setModalMode(null);
    } catch (error) {
      setModalError(error?.response?.data?.message || 'Unable to complete dispatch operation.');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading dispatch details...</span>
        </div>
      </div>
    );
  }

  if (!dispatch) {
    return (
      <div className="card shadow-sm">
        <div className="card-body p-4">
          <div className="alert alert-danger">{apiError || 'Dispatch task not found.'}</div>
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/dispatch">
            Back to Dispatch Management
          </Link>
        </div>
      </div>
    );
  }

  const canModifyBeforePickup = ['ASSIGNED', 'ACCEPTED', 'DECLINED'].includes(dispatch.status);
  const canReplan = dispatch.status === 'CANCELLED' && dispatch.allocationStatus === 'RESERVED';

  return (
    <div className="row justify-content-center">
      <div className="col-lg-10">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/dispatch">
            &larr; Back to Dispatch Management
          </Link>
          <div className="d-flex flex-wrap gap-2">
            <Link className="btn btn-outline-primary btn-sm" to={`/coordinator/deliveries/${dispatch.id}`}>
              Delivery &amp; Verification
            </Link>
            <Link className="btn btn-primary btn-sm" to={`/tracking/${dispatch.id}`}>
              Track Delivery
            </Link>
            {canModifyBeforePickup && (
              <>
                <button
                  type="button"
                  className="btn btn-outline-primary btn-sm"
                  onClick={() => openModal('REASSIGN')}
                >
                  Reassign Volunteer
                </button>
                <button
                  type="button"
                  className="btn btn-outline-secondary btn-sm"
                  onClick={() => openModal('RESCHEDULE')}
                >
                  Reschedule
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-sm"
                  onClick={() => openModal('CANCEL')}
                >
                  Cancel Dispatch
                </button>
              </>
            )}
            {canReplan && (
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => openModal('REPLAN')}
              >
                Replan Dispatch
              </button>
            )}
          </div>
        </div>

        {dispatch.overdue && (
          <div className="alert alert-warning" role="alert">
            <strong>Overdue Dispatch Task:</strong> Planned delivery deadline ({formatDateTime(dispatch.plannedDeliveryAt)})
            has passed. Review schedule or follow up with assigned volunteer.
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
                  Dispatch Task #{dispatch.id}: {dispatch.resourceName}
                </h1>
                <div className="text-muted small">
                  Allocation #{dispatch.allocationId} ({dispatch.allocationStatus}) &middot; {dispatch.allocatedQty}{' '}
                  {dispatch.unit}
                </div>
              </div>
              <DispatchStatusBadge status={dispatch.status} overdue={dispatch.overdue} />
            </div>

            <div className="row g-3">
              <div className="col-md-4">
                <div className="text-muted small">Assigned Volunteer</div>
                <div className="fw-medium">
                  {dispatch.volunteerName || 'Unassigned'} {dispatch.volunteerId ? `(#${dispatch.volunteerId})` : ''}
                </div>
                {dispatch.volunteerEmail && <div className="small text-muted">{dispatch.volunteerEmail}</div>}
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Planned Pickup</div>
                <div>{formatDateTime(dispatch.plannedPickupAt)}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Planned Delivery</div>
                <div>{formatDateTime(dispatch.plannedDeliveryAt)}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Pickup Area &amp; Partner</div>
                <div>
                  {dispatch.pickupArea} &middot; {dispatch.partnerName}
                </div>
                <div className="small text-muted">
                  {dispatch.partnerContactPerson} ({dispatch.partnerContactNumber})
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Delivery Area &amp; Need</div>
                <div>
                  {dispatch.deliveryArea} (Need #{dispatch.needId})
                </div>
                <div className="d-flex gap-1 mt-1">
                  <UrgencyBadge urgency={dispatch.needUrgency} />
                  <NeedStatusBadge status={dispatch.needStatus} />
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Assigned / Accepted</div>
                <div className="small">Assigned: {formatDateTime(dispatch.assignedAt)}</div>
                <div className="small">Accepted: {formatDateTime(dispatch.acceptedAt)}</div>
              </div>
              <div className="col-12">
                <div className="text-muted small">Coordinator Instructions / Remarks</div>
                <div className="border rounded p-2 bg-light">
                  {dispatch.remarks || 'No coordination instructions specified.'}
                </div>
              </div>
              {dispatch.declineReason && (
                <div className="col-12">
                  <div className="alert alert-danger mb-0">
                    <strong>Volunteer Decline Reason:</strong> {dispatch.declineReason}
                    <div className="small mt-1">Declined At: {formatDateTime(dispatch.declinedAt)}</div>
                  </div>
                </div>
              )}
              {dispatch.cancellationReason && (
                <div className="col-12">
                  <div className="alert alert-secondary mb-0">
                    <strong>Cancellation Reason:</strong> {dispatch.cancellationReason}
                    <div className="small mt-1">
                      Cancelled By: {dispatch.cancelledByName || 'Coordinator'} at{' '}
                      {formatDateTime(dispatch.cancelledAt)}
                    </div>
                  </div>
                </div>
              )}
            </div>

            <div className="mt-3 d-flex flex-wrap gap-2">
              <Link className="btn btn-outline-primary btn-sm" to={`/coordinator/allocations/${dispatch.allocationId}`}>
                View Allocation #{dispatch.allocationId}
              </Link>
              <Link className="btn btn-outline-secondary btn-sm" to={`/coordinator/needs/${dispatch.needId}`}>
                View Need #{dispatch.needId}
              </Link>
            </div>
          </div>
        </div>

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Dispatch Audit History</h2>
            {!dispatch.auditHistory || dispatch.auditHistory.length === 0 ? (
              <p className="text-muted small mb-0">No audit events recorded yet.</p>
            ) : (
              <ul className="list-group list-group-flush">
                {dispatch.auditHistory.map((event) => (
                  <li key={event.id} className="list-group-item px-0">
                    <div className="d-flex justify-content-between align-items-start gap-2">
                      <div>
                        <span className="badge bg-secondary me-2">{event.action}</span>
                        <span>{event.description}</span>
                        <div className="small text-muted mt-1">Actor: {event.actorName}</div>
                      </div>
                      <span className="small text-muted text-nowrap">{formatDateTime(event.createdAt)}</span>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>

        <ConfirmModal
          isOpen={Boolean(modalMode)}
          title={
            modalMode === 'REASSIGN'
              ? 'Reassign Volunteer'
              : modalMode === 'RESCHEDULE'
                ? 'Reschedule Dispatch Task'
                : modalMode === 'CANCEL'
                  ? 'Cancel Dispatch Task'
                  : 'Replan Cancelled Dispatch'
          }
          message={
            modalMode === 'CANCEL'
              ? `Cancelling Dispatch #${dispatch.id} (${dispatch.allocatedQty} ${dispatch.unit} ${dispatch.resourceName}) returns Allocation #${dispatch.allocationId} to RESERVED without releasing the resource reservation.`
              : modalMode === 'RESCHEDULE' && dispatch.status === 'ACCEPTED'
                ? 'Material schedule changes will reset volunteer acceptance to ASSIGNED pending reconfirmation.'
                : ''
          }
          confirmLabel={
            modalMode === 'REASSIGN'
              ? 'Confirm Reassign'
              : modalMode === 'RESCHEDULE'
                ? 'Confirm Reschedule'
                : modalMode === 'CANCEL'
                  ? 'Confirm Cancel Dispatch'
                  : 'Confirm Replan'
          }
          confirmVariant={modalMode === 'CANCEL' ? 'danger' : 'primary'}
          submitting={submitting}
          onConfirm={handleConfirm}
          onCancel={closeModal}
        >
          {modalError && (
            <div className="alert alert-danger py-2 small" role="alert">
              {modalError}
            </div>
          )}

          {(modalMode === 'REASSIGN' || modalMode === 'REPLAN') && (
            <div className="mb-3">
              <label htmlFor="modal-volunteer" className="form-label small">
                Select Volunteer
              </label>
              <select
                id="modal-volunteer"
                className="form-select"
                value={targetVolunteerId}
                onChange={(e) => setTargetVolunteerId(e.target.value)}
                disabled={submitting}
              >
                <option value="">-- Select Volunteer --</option>
                {volunteers.map((v) => (
                  <option key={v.id} value={v.id}>
                    {v.name} (Active: {v.activeTaskCount})
                  </option>
                ))}
              </select>
            </div>
          )}

          {(modalMode === 'RESCHEDULE' || modalMode === 'REPLAN') && (
            <div className="row g-2 mb-3">
              <div className="col-md-6">
                <label htmlFor="modal-pickup" className="form-label small">
                  Planned Pickup
                </label>
                <input
                  id="modal-pickup"
                  type="datetime-local"
                  className="form-control"
                  value={plannedPickupAt}
                  onChange={(e) => setPlannedPickupAt(e.target.value)}
                  disabled={submitting}
                />
              </div>
              <div className="col-md-6">
                <label htmlFor="modal-delivery" className="form-label small">
                  Planned Delivery
                </label>
                <input
                  id="modal-delivery"
                  type="datetime-local"
                  className="form-control"
                  value={plannedDeliveryAt}
                  onChange={(e) => setPlannedDeliveryAt(e.target.value)}
                  disabled={submitting}
                />
              </div>
            </div>
          )}

          {modalMode === 'REPLAN' && (
            <div className="mb-3">
              <label htmlFor="modal-remarks" className="form-label small">
                Updated Instructions (Optional)
              </label>
              <textarea
                id="modal-remarks"
                className="form-control"
                rows="2"
                value={remarks}
                onChange={(e) => setRemarks(e.target.value)}
                disabled={submitting}
              />
            </div>
          )}

          <div>
            <label htmlFor="modal-dispatch-reason" className="form-label small">
              Reason
            </label>
            <textarea
              id="modal-dispatch-reason"
              className="form-control"
              rows="2"
              maxLength={1000}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Provide a clear reason for this action"
              disabled={submitting}
            />
          </div>
        </ConfirmModal>
      </div>
    </div>
  );
}
