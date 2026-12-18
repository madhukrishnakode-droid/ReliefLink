import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { acceptTask, declineTask, getMyTaskById } from '../../api/volunteerApi';
import ConfirmModal from '../../components/ConfirmModal';
import DispatchStatusBadge from '../../components/DispatchStatusBadge';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function VolunteerTaskDetails() {
  const { id } = useParams();
  const [task, setTask] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [modalMode, setModalMode] = useState(null); // ACCEPT | DECLINE
  const [declineReason, setDeclineReason] = useState('');
  const [modalError, setModalError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadTask = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getMyTaskById(id);
      setTask(data);
    } catch (error) {
      setTask(null);
      setApiError(error?.response?.data?.message || 'Unable to load dispatch task details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadTask();
  }, [loadTask]);

  const handleConfirm = async () => {
    if (!task) return;
    if (modalMode === 'DECLINE' && !declineReason.trim()) {
      setModalError('Decline reason is required.');
      return;
    }
    setSubmitting(true);
    setModalError('');
    try {
      let updated;
      if (modalMode === 'ACCEPT') {
        updated = await acceptTask(task.id);
        setActionMessage(`Task #${updated.id} accepted successfully. Ready for pickup workflow in Module 8.`);
      } else {
        updated = await declineTask(task.id, declineReason.trim());
        setActionMessage(`Task #${updated.id} declined. Coordinator has been recorded as pending reassignment.`);
      }
      setTask(updated);
      setModalMode(null);
      setDeclineReason('');
    } catch (error) {
      const msg = error?.response?.data?.message || 'Unable to update task status.';
      setModalError(msg);
      await loadTask();
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading task details...</span>
        </div>
      </div>
    );
  }

  if (!task) {
    return (
      <div className="card shadow-sm">
        <div className="card-body p-4">
          <div className="alert alert-danger">{apiError || 'Dispatch task not found.'}</div>
          <Link className="btn btn-outline-secondary btn-sm" to="/volunteer/tasks">
            Back to My Tasks
          </Link>
        </div>
      </div>
    );
  }

  const canRespond = task.status === 'ASSIGNED';

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <Link className="btn btn-outline-secondary btn-sm" to="/volunteer/tasks">
            &larr; Back to My Tasks
          </Link>
          {canRespond && (
            <div className="d-flex gap-2">
              <button
                type="button"
                className="btn btn-success btn-sm"
                onClick={() => {
                  setModalError('');
                  setModalMode('ACCEPT');
                }}
              >
                Accept Task
              </button>
              <button
                type="button"
                className="btn btn-outline-danger btn-sm"
                onClick={() => {
                  setDeclineReason('');
                  setModalError('');
                  setModalMode('DECLINE');
                }}
              >
                Decline Task
              </button>
            </div>
          )}
        </div>

        <div className="alert alert-warning small" role="note">
          <strong>Non-Emergency Coordination Notice:</strong> ReliefLink coordinates humanitarian supply transfers
          only. Direct immediate emergencies to official emergency services.
        </div>

        {task.overdue && (
          <div className="alert alert-warning" role="alert">
            <strong>Overdue Task:</strong> Planned delivery time ({formatDateTime(task.plannedDeliveryAt)}) has passed.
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

        {task.status === 'ACCEPTED' && !actionMessage && (
          <div className="alert alert-success">
            <strong>Accepted:</strong> You accepted this assignment on {formatDateTime(task.acceptedAt)}. This task is
            ready for the pickup workflow (Module 8).
          </div>
        )}

        <div className="card shadow-sm mb-4">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
              <div>
                <h1 className="h4 mb-1">
                  Task #{task.id}: {task.resourceName}
                </h1>
                <div className="text-muted small">
                  {task.allocatedQty} {task.unit} &middot; {task.offerCategory}
                </div>
              </div>
              <DispatchStatusBadge status={task.status} overdue={task.overdue} />
            </div>

            <div className="row g-3">
              <div className="col-md-6">
                <div className="text-muted small">Partner Organization &amp; Pickup Area</div>
                <div className="fw-medium">{task.partnerName}</div>
                <div className="small">Area: {task.pickupArea}</div>
                <div className="small text-muted">
                  Pickup Contact: {task.partnerContactPerson} ({task.partnerContactNumber})
                </div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Delivery Area</div>
                <div className="fw-medium">{task.deliveryArea}</div>
                <div className="small text-muted">
                  Household Band: {task.needHouseholdSizeBand || 'NOT_SPECIFIED'}
                </div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Planned Pickup Time</div>
                <div>{formatDateTime(task.plannedPickupAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Planned Delivery Time</div>
                <div>{formatDateTime(task.plannedDeliveryAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Assigned At</div>
                <div>{formatDateTime(task.assignedAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Accepted At</div>
                <div>{formatDateTime(task.acceptedAt)}</div>
              </div>
              <div className="col-12">
                <div className="text-muted small">Coordinator Instructions</div>
                <div className="border rounded p-2 bg-light">
                  {task.remarks || 'No additional instructions provided.'}
                </div>
              </div>
              {task.declineReason && (
                <div className="col-12">
                  <div className="alert alert-danger mb-0">
                    <strong>Decline Reason:</strong> {task.declineReason}
                  </div>
                </div>
              )}
              {task.cancellationReason && (
                <div className="col-12">
                  <div className="alert alert-secondary mb-0">
                    <strong>Cancellation Reason:</strong> {task.cancellationReason}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        <ConfirmModal
          isOpen={Boolean(modalMode)}
          title={modalMode === 'ACCEPT' ? 'Accept Dispatch Task' : 'Decline Dispatch Task'}
          message={
            modalMode === 'ACCEPT'
              ? `Confirm acceptance of Task #${task.id}: ${task.allocatedQty} ${task.unit} of "${task.resourceName}" from ${task.pickupArea} to ${task.deliveryArea} (Pickup ${formatDateTime(task.plannedPickupAt)}, Delivery ${formatDateTime(task.plannedDeliveryAt)}).`
              : `Provide a reason for declining Task #${task.id} so a coordinator can reassign it.`
          }
          confirmLabel={modalMode === 'ACCEPT' ? 'Confirm Accept' : 'Confirm Decline'}
          confirmVariant={modalMode === 'ACCEPT' ? 'success' : 'danger'}
          submitting={submitting}
          onConfirm={handleConfirm}
          onCancel={() => !submitting && setModalMode(null)}
        >
          {modalError && (
            <div className="alert alert-danger py-2 small" role="alert">
              {modalError}
            </div>
          )}
          {modalMode === 'DECLINE' && (
            <div>
              <label htmlFor="volunteer-decline-reason" className="form-label small">
                Decline Reason
              </label>
              <textarea
                id="volunteer-decline-reason"
                className="form-control"
                rows="3"
                maxLength={1000}
                value={declineReason}
                onChange={(e) => setDeclineReason(e.target.value)}
                placeholder="Explain why you cannot take this task"
                disabled={submitting}
              />
            </div>
          )}
        </ConfirmModal>
      </div>
    </div>
  );
}
