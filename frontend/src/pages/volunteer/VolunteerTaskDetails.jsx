import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  confirmPickup,
  recordDelivery,
  reportDeliveryDiscrepancy,
  requestCoordinatorReview,
  submitAcknowledgement,
  submitDeliveryProof
} from '../../api/deliveryApi';
import { acceptTask, declineTask, getMyTaskById } from '../../api/volunteerApi';
import { getTrackingRouteHistory } from '../../api/trackingApi';
import ConfirmModal from '../../components/ConfirmModal';
import DispatchStatusBadge from '../../components/DispatchStatusBadge';
import VerificationStatusBadge from '../../components/VerificationStatusBadge';
import DeliveryTrackingMap from '../../components/tracking/DeliveryTrackingMap';
import LocationPermissionNotice, {
  VOLUNTEER_CONSENT_TEXT
} from '../../components/tracking/LocationPermissionNotice';
import TrackingStatusBadge from '../../components/tracking/TrackingStatusBadge';
import { useGeolocationTracking } from '../../hooks/useGeolocationTracking';
import { DISCREPANCY_TYPES, FRACTIONAL_UNITS } from '../../utils/constants';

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

  // Modal modes: ACCEPT | DECLINE | PICKUP | DELIVER | DISCREPANCY | PROOF | REVIEW
  const [modalMode, setModalMode] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState('');

  const [declineReason, setDeclineReason] = useState('');
  const [pickupRemarks, setPickupRemarks] = useState('');
  const [deliveredQty, setDeliveredQty] = useState('');
  const [deliveryRemarks, setDeliveryRemarks] = useState('');

  const [issueType, setIssueType] = useState(DISCREPANCY_TYPES[0]);
  const [actualDeliveredQty, setActualDeliveredQty] = useState('');
  const [discrepancyRemarks, setDiscrepancyRemarks] = useState('');

  const [ackCode, setAckCode] = useState('');
  const [ackError, setAckError] = useState('');

  const [proofRemarks, setProofRemarks] = useState('');
  const [acknowledgementNotes, setAcknowledgementNotes] = useState('');
  const [proofUrl, setProofUrl] = useState('');
  const [proofFile, setProofFile] = useState(null);
  const [reviewReason, setReviewReason] = useState('');
  const [routePoints, setRoutePoints] = useState([]);

  const {
    activeSession: liveTrackingSession,
    permissionState,
    geolocationError,
    poorAccuracyWarning,
    online,
    pendingQueueCount,
    activateTrackingForTask,
    stopTrackingForTask,
    pauseTaskTracking,
    resumeTaskTracking,
    retryLocationPermission
  } = useGeolocationTracking(id);

  const loadTask = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getMyTaskById(id);
      setTask(data);
      if (data?.status && data.status !== 'ASSIGNED' && data.status !== 'DECLINED') {
        getTrackingRouteHistory(id)
          .then((pts) => setRoutePoints(Array.isArray(pts) ? pts : []))
          .catch(() => {});
      }
    } catch (error) {
      setTask(null);
      setApiError(error?.response?.data?.message || 'Unable to load dispatch task details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadTask();
    return () => {
      setAckCode('');
    };
  }, [loadTask]);

  const openModal = (mode) => {
    setModalMode(mode);
    setModalError('');
    if (mode === 'PICKUP') {
      setPickupRemarks('');
    } else if (mode === 'DELIVER') {
      setDeliveredQty(String(task?.allocatedQty ?? ''));
      setDeliveryRemarks('');
    } else if (mode === 'DISCREPANCY') {
      setIssueType(DISCREPANCY_TYPES[0]);
      setActualDeliveredQty('');
      setDiscrepancyRemarks('');
    } else if (mode === 'PROOF') {
      setProofRemarks('');
      setAcknowledgementNotes('');
      setProofUrl('');
      setProofFile(null);
    } else if (mode === 'REVIEW') {
      setReviewReason('');
    } else if (mode === 'DECLINE') {
      setDeclineReason('');
    }
  };

  const handleAcknowledgeSubmit = async (event) => {
    event.preventDefault();
    const cleaned = ackCode.trim();
    if (!/^\d{6}$/.test(cleaned)) {
      setAckError('Enter the 6-digit numeric acknowledgement code from the recipient.');
      return;
    }
    setSubmitting(true);
    setAckError('');
    setApiError('');
    try {
      await submitAcknowledgement(task.id, cleaned);
      setAckCode('');
      setActionMessage(`Delivery for Task #${task.id} verified via recipient acknowledgement code.`);
      await loadTask();
    } catch (error) {
      setAckCode('');
      setAckError(error?.response?.data?.message || 'Acknowledgement verification failed.');
      await loadTask();
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmModal = async () => {
    if (!task) return;
    setModalError('');

    if (modalMode === 'DECLINE' && !declineReason.trim()) {
      setModalError('Decline reason is required.');
      return;
    }

    if (modalMode === 'DELIVER') {
      const num = Number(deliveredQty);
      const allocated = Number(task.allocatedQty);
      if (!deliveredQty || !Number.isFinite(num) || num <= 0) {
        setModalError('Delivered quantity must be greater than zero.');
        return;
      }
      if (!FRACTIONAL_UNITS.includes(task.unit) && !Number.isInteger(num)) {
        setModalError(`Unit ${task.unit} requires a whole-number quantity.`);
        return;
      }
      if (num > allocated) {
        setModalError(`Delivered quantity cannot exceed allocated quantity (${allocated} ${task.unit}).`);
        return;
      }
      if (num < allocated) {
        setModalError(
          `Partial quantity (${num} < ${allocated} ${task.unit}) must be submitted via "Report Delivery Issue".`
        );
        return;
      }
    }

    if (modalMode === 'DISCREPANCY' && !discrepancyRemarks.trim()) {
      setModalError('Discrepancy remarks are required.');
      return;
    }

    if (modalMode === 'PROOF') {
      if (!proofRemarks.trim() && !acknowledgementNotes.trim() && !proofUrl.trim() && !proofFile) {
        setModalError('Provide delivery remarks, acknowledgement notes, a proof reference, or an allowed file.');
        return;
      }
      if (proofFile && proofFile.size > 5 * 1024 * 1024) {
        setModalError('Uploaded evidence file must not exceed 5 MB.');
        return;
      }
    }

    if (modalMode === 'REVIEW' && !reviewReason.trim()) {
      setModalError('Please explain why coordinator manual review is requested.');
      return;
    }

    setSubmitting(true);
    try {
      if (modalMode === 'ACCEPT') {
        const updated = await acceptTask(task.id);
        setTask(updated);
        await activateTrackingForTask(updated.id);
        setActionMessage(
          `Task #${updated.id} accepted successfully. Ready for pickup workflow in Module 8 (live GPS tracking initialized).`
        );
      } else if (modalMode === 'DECLINE') {
        const updated = await declineTask(task.id, declineReason.trim());
        stopTrackingForTask(updated.id);
        setTask(updated);
        setActionMessage(`Task #${updated.id} declined. Coordinator notified for reassignment.`);
      } else if (modalMode === 'PICKUP') {
        const updated = await confirmPickup(task.id, pickupRemarks.trim());
        setTask(updated);
        setActionMessage(`Resource pickup confirmed at ${formatDateTime(updated.pickedUpAt)}.`);
      } else if (modalMode === 'DELIVER') {
        const updated = await recordDelivery(task.id, {
          deliveredQty: Number(deliveredQty),
          remarks: deliveryRemarks.trim() || null
        });
        stopTrackingForTask(updated.id);
        setTask(updated);
        setActionMessage(`Delivery of ${updated.reportedDeliveredQty} ${updated.unit} recorded. Tracking stopped automatically; verification is required before fulfilment.`);
      } else if (modalMode === 'DISCREPANCY') {
        await reportDeliveryDiscrepancy(task.id, {
          issueType,
          actualDeliveredQty: actualDeliveredQty !== '' ? Number(actualDeliveredQty) : null,
          remarks: discrepancyRemarks.trim()
        });
        setActionMessage('Delivery discrepancy reported for coordinator review.');
        await loadTask();
      } else if (modalMode === 'PROOF') {
        await submitDeliveryProof(
          task.id,
          {
            remarks: proofRemarks.trim() || null,
            acknowledgementNotes: acknowledgementNotes.trim() || null,
            proofUrl: proofUrl.trim() || null
          },
          proofFile
        );
        setActionMessage('Delivery evidence submitted for coordinator review (UNDER_REVIEW).');
        await loadTask();
      } else if (modalMode === 'REVIEW') {
        await requestCoordinatorReview(task.id, reviewReason.trim());
        setActionMessage('Manual coordinator verification requested (UNDER_REVIEW).');
        await loadTask();
      }
      setModalMode(null);
    } catch (error) {
      setModalError(error?.response?.data?.message || 'Unable to complete task operation.');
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
  const canPickup = task.status === 'ACCEPTED';
  const canDeliver = task.status === 'PICKED_UP';
  const isDelivered = task.status === 'DELIVERED';
  const isConfirmed = task.status === 'CONFIRMED';
  const canReportDiscrepancy =
    (task.status === 'PICKED_UP' || task.status === 'DELIVERED') && task.verificationStatus !== 'VERIFIED';
  const canVerifyOrSubmitProof = isDelivered && task.verificationStatus !== 'VERIFIED';
  const hasUnresolvedDiscrepancy = task.hasDiscrepancy && !task.discrepancyResolved;

  const currentStep = (() => {
    if (isConfirmed || task.verificationStatus === 'VERIFIED') return 6;
    if (isDelivered && task.verificationStatus === 'UNDER_REVIEW') return 5;
    if (isDelivered) return 4;
    if (canDeliver) return 3;
    if (canPickup) return 2;
    return 1;
  })();

  const steps = [
    { num: 1, label: 'Assigned' },
    { num: 2, label: 'Accepted' },
    { num: 3, label: 'Picked Up' },
    { num: 4, label: 'Delivered' },
    { num: 5, label: 'Verification' },
    { num: 6, label: 'Confirmed' }
  ];

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="card shadow-sm border-0 mb-3">
          <div className="card-body py-2 px-3">
            <div className="rl-stepper" aria-label="Task delivery lifecycle progress">
              {steps.map((s) => (
                <span
                  key={s.num}
                  className={`rl-step-pill ${
                    currentStep > s.num ? 'done' : currentStep === s.num ? 'current' : ''
                  }`}
                >
                  {s.num}. {s.label}
                </span>
              ))}
            </div>
          </div>
        </div>

        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <Link className="btn btn-outline-secondary btn-sm" to="/volunteer/tasks">
            &larr; Back to My Tasks
          </Link>
          <div className="d-flex flex-wrap gap-2">
            {canRespond && (
              <>
                <button type="button" className="btn btn-success btn-sm" onClick={() => openModal('ACCEPT')}>
                  Accept Task
                </button>
                <button type="button" className="btn btn-outline-danger btn-sm" onClick={() => openModal('DECLINE')}>
                  Decline Task
                </button>
              </>
            )}
            {canPickup && (
              <button type="button" className="btn btn-primary btn-sm" onClick={() => openModal('PICKUP')}>
                Confirm Pickup
              </button>
            )}
            {canDeliver && (
              <button type="button" className="btn btn-primary btn-sm" onClick={() => openModal('DELIVER')}>
                Record Delivery
              </button>
            )}
            <Link className="btn btn-outline-primary btn-sm" to={`/tracking/${task.id}`}>
              Track Delivery
            </Link>
            {canReportDiscrepancy && (
              <button type="button" className="btn btn-outline-warning btn-sm" onClick={() => openModal('DISCREPANCY')}>
                Report Delivery Issue
              </button>
            )}
          </div>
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

        {hasUnresolvedDiscrepancy && (
          <div className="alert alert-danger" role="alert">
            <strong>Unresolved Discrepancy ({task.discrepancyType}):</strong> {task.discrepancyRemarks}. Verification
            is blocked until coordinator review.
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

        {isConfirmed && (
          <div className="alert alert-success" role="status">
            <strong>Delivery Verified &amp; Confirmed:</strong> Method {task.verificationMethod} at{' '}
            {formatDateTime(task.confirmedAt)}. Fulfilment updated.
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
              <div className="d-flex flex-wrap gap-2">
                <DispatchStatusBadge status={task.status} overdue={task.overdue} />
                {(isDelivered || isConfirmed) && (
                  <VerificationStatusBadge
                    status={task.verificationStatus || 'PENDING'}
                    hasDiscrepancy={task.hasDiscrepancy}
                    discrepancyResolved={task.discrepancyResolved}
                  />
                )}
              </div>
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
                <div className="text-muted small">Planned Pickup / Delivery</div>
                <div className="small">Pickup: {formatDateTime(task.plannedPickupAt)}</div>
                <div className="small">Delivery: {formatDateTime(task.plannedDeliveryAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Actual Pickup / Delivery</div>
                <div className="small">Picked Up: {formatDateTime(task.pickedUpAt)}</div>
                <div className="small">Delivered: {formatDateTime(task.deliveredAt)}</div>
              </div>
              <div className="col-12">
                <div className="text-muted small">Coordinator Instructions</div>
                <div className="border rounded p-2 bg-light">
                  {task.remarks || 'No additional instructions provided.'}
                </div>
              </div>
              {task.rejectionReason && (
                <div className="col-12">
                  <div className="alert alert-danger mb-0">
                    <strong>Evidence Rejected:</strong> {task.rejectionReason}. Submit corrected evidence below.
                  </div>
                </div>
              )}
              {task.declineReason && (
                <div className="col-12">
                  <div className="alert alert-danger mb-0">
                    <strong>Decline Reason:</strong> {task.declineReason}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        {(canPickup || canDeliver) && (
          <div className="card shadow-sm mb-4" data-testid="volunteer-live-tracking-panel">
            <div className="card-body p-4">
              <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                  <h2 className="h6 mb-1">Live Delivery GPS Tracking</h2>
                  <div className="small text-muted">
                    {liveTrackingSession?.lastUpdatedAt
                      ? `Last update: ${formatDateTime(liveTrackingSession.lastUpdatedAt)}`
                      : 'Awaiting first valid GPS fix'}
                  </div>
                </div>
                <TrackingStatusBadge
                  status={liveTrackingSession?.trackingStatus || 'WAITING_FOR_LOCATION'}
                  freshness={liveTrackingSession?.signalFreshness}
                />
              </div>

              <LocationPermissionNotice
                permissionState={permissionState}
                geolocationError={geolocationError}
                poorAccuracyWarning={poorAccuracyWarning}
                online={online}
                pendingQueueCount={pendingQueueCount}
                isActive
                isPaused={liveTrackingSession?.trackingStatus === 'PAUSED'}
                onRetry={retryLocationPermission}
                onPause={() => pauseTaskTracking(task.id, 'Volunteer paused sharing from task view')}
                onResume={() => resumeTaskTracking(task.id)}
              />

              <div className="mt-3">
                <DeliveryTrackingMap
                  trackingDetails={{
                    ...(liveTrackingSession || {}),
                    pickupArea: task.pickupArea,
                    pickupLatitude: task.pickupLatitude,
                    pickupLongitude: task.pickupLongitude,
                    deliveryArea: task.deliveryArea,
                    deliveryLatitude: task.deliveryLatitude,
                    deliveryLongitude: task.deliveryLongitude,
                    volunteerName: task.volunteerName
                  }}
                  routePoints={routePoints}
                  height={280}
                />
              </div>
            </div>
          </div>
        )}

        {canVerifyOrSubmitProof && (
          <div className="row g-4 mb-4">
            <div className="col-md-6">
              <div className="card shadow-sm h-100">
                <div className="card-body p-4">
                  <h2 className="h6 mb-2">Verify with Recipient Acknowledgement Code</h2>
                  <p className="text-muted small">
                    Obtain the 6-digit single-use acknowledgement code directly from the recipient after delivery.
                  </p>
                  {hasUnresolvedDiscrepancy ? (
                    <div className="alert alert-warning small mb-0">
                      Acknowledgement verification is disabled while a delivery discrepancy is unresolved.
                    </div>
                  ) : (
                    <form onSubmit={handleAcknowledgeSubmit}>
                      <div className="mb-2">
                        <label htmlFor="ack-code-input" className="form-label small">
                          6-Digit Acknowledgement Code
                        </label>
                        <input
                          id="ack-code-input"
                          type="password"
                          inputMode="numeric"
                          maxLength={6}
                          autoComplete="off"
                          className={`form-control ${ackError ? 'is-invalid' : ''}`}
                          value={ackCode}
                          onChange={(e) => {
                            setAckCode(e.target.value);
                            setAckError('');
                          }}
                          placeholder="••••••"
                          disabled={submitting}
                        />
                        {ackError && <div className="invalid-feedback">{ackError}</div>}
                      </div>
                      <button type="submit" className="btn btn-success btn-sm" disabled={submitting}>
                        {submitting ? 'Verifying...' : 'Verify Delivery'}
                      </button>
                    </form>
                  )}
                </div>
              </div>
            </div>

            <div className="col-md-6">
              <div className="card shadow-sm h-100">
                <div className="card-body p-4">
                  <h2 className="h6 mb-2">Evidence &amp; Manual Coordinator Review</h2>
                  <p className="text-muted small">
                    If the recipient code is unavailable or evidence was rejected, submit delivery proof or request coordinator verification.
                  </p>
                  <div className="d-flex flex-wrap gap-2">
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => openModal('PROOF')}
                    >
                      {task.verificationStatus === 'REJECTED' ? 'Resubmit Delivery Evidence' : 'Submit Delivery Evidence'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-outline-secondary btn-sm"
                      onClick={() => openModal('REVIEW')}
                    >
                      Request Coordinator Review
                    </button>
                  </div>
                </div>
              </div>
            </div>
          </div>
        )}

        <ConfirmModal
          isOpen={Boolean(modalMode)}
          title={
            modalMode === 'ACCEPT'
              ? 'Accept Dispatch Task'
              : modalMode === 'DECLINE'
                ? 'Decline Dispatch Task'
                : modalMode === 'PICKUP'
                  ? 'Confirm Resource Pickup'
                  : modalMode === 'DELIVER'
                    ? 'Record Resource Delivery'
                    : modalMode === 'DISCREPANCY'
                      ? 'Report Delivery Issue'
                      : modalMode === 'PROOF'
                        ? 'Submit Delivery Evidence'
                        : 'Request Coordinator Review'
          }
          message={
            modalMode === 'ACCEPT'
              ? `Confirm acceptance of Task #${task.id}: ${task.allocatedQty} ${task.unit} of "${task.resourceName}".`
              : modalMode === 'PICKUP'
                ? `Confirm physical collection of ${task.allocatedQty} ${task.unit} of "${task.resourceName}" from ${task.partnerName} (${task.pickupArea}).`
                : modalMode === 'DELIVER'
                  ? `Record physical delivery of Task #${task.id} (${task.allocatedQty} ${task.unit}) at ${task.deliveryArea}. Verification is still required before fulfilment.`
                  : ''
          }
          confirmLabel={
            modalMode === 'ACCEPT'
              ? 'Confirm Accept'
              : modalMode === 'DECLINE'
                ? 'Confirm Decline'
                : modalMode === 'PICKUP'
                  ? 'Confirm Pickup'
                  : modalMode === 'DELIVER'
                    ? 'Confirm Delivery'
                    : modalMode === 'DISCREPANCY'
                      ? 'Submit Discrepancy'
                      : modalMode === 'PROOF'
                        ? 'Submit for Review'
                        : 'Submit Request'
          }
          confirmVariant={modalMode === 'DECLINE' ? 'danger' : modalMode === 'DISCREPANCY' ? 'warning' : 'primary'}
          submitting={submitting}
          onConfirm={handleConfirmModal}
          onCancel={() => !submitting && setModalMode(null)}
        >
          {modalError && (
            <div className="alert alert-danger py-2 small" role="alert">
              {modalError}
            </div>
          )}

          {modalMode === 'ACCEPT' && (
            <div className="alert alert-info py-2 small mb-0" role="note">
              {VOLUNTEER_CONSENT_TEXT}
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
                value={declineReason}
                onChange={(e) => setDeclineReason(e.target.value)}
                disabled={submitting}
              />
            </div>
          )}

          {modalMode === 'PICKUP' && (
            <div>
              <label htmlFor="pickup-remarks" className="form-label small">
                Pickup Remarks (Optional)
              </label>
              <textarea
                id="pickup-remarks"
                className="form-control"
                rows="2"
                value={pickupRemarks}
                onChange={(e) => setPickupRemarks(e.target.value)}
                placeholder="Handover notes at partner warehouse"
                disabled={submitting}
              />
            </div>
          )}

          {modalMode === 'DELIVER' && (
            <div>
              <div className="mb-3">
                <label htmlFor="deliver-qty" className="form-label small">
                  Delivered Quantity ({task.unit})
                </label>
                <input
                  id="deliver-qty"
                  type="number"
                  step={FRACTIONAL_UNITS.includes(task.unit) ? '0.01' : '1'}
                  className="form-control"
                  value={deliveredQty}
                  onChange={(e) => setDeliveredQty(e.target.value)}
                  disabled={submitting}
                />
              </div>
              <div>
                <label htmlFor="deliver-remarks" className="form-label small">
                  Delivery Remarks (Optional)
                </label>
                <textarea
                  id="deliver-remarks"
                  className="form-control"
                  rows="2"
                  value={deliveryRemarks}
                  onChange={(e) => setDeliveryRemarks(e.target.value)}
                  disabled={submitting}
                />
              </div>
            </div>
          )}

          {modalMode === 'DISCREPANCY' && (
            <div>
              <div className="mb-2">
                <label htmlFor="disc-type" className="form-label small">
                  Issue Type
                </label>
                <select
                  id="disc-type"
                  className="form-select"
                  value={issueType}
                  onChange={(e) => setIssueType(e.target.value)}
                  disabled={submitting}
                >
                  {DISCREPANCY_TYPES.map((type) => (
                    <option key={type} value={type}>
                      {type}
                    </option>
                  ))}
                </select>
              </div>
              <div className="mb-2">
                <label htmlFor="disc-qty" className="form-label small">
                  Actual Delivered Quantity ({task.unit}, Optional)
                </label>
                <input
                  id="disc-qty"
                  type="number"
                  step={FRACTIONAL_UNITS.includes(task.unit) ? '0.01' : '1'}
                  className="form-control"
                  value={actualDeliveredQty}
                  onChange={(e) => setActualDeliveredQty(e.target.value)}
                  disabled={submitting}
                />
              </div>
              <div>
                <label htmlFor="disc-remarks" className="form-label small">
                  Discrepancy Remarks
                </label>
                <textarea
                  id="disc-remarks"
                  className="form-control"
                  rows="2"
                  value={discrepancyRemarks}
                  onChange={(e) => setDiscrepancyRemarks(e.target.value)}
                  disabled={submitting}
                />
              </div>
            </div>
          )}

          {modalMode === 'PROOF' && (
            <div>
              <div className="mb-2">
                <label htmlFor="proof-remarks" className="form-label small">
                  Delivery Evidence Remarks
                </label>
                <textarea
                  id="proof-remarks"
                  className="form-control"
                  rows="2"
                  value={proofRemarks}
                  onChange={(e) => setProofRemarks(e.target.value)}
                  disabled={submitting}
                />
              </div>
              <div className="mb-2">
                <label htmlFor="proof-notes" className="form-label small">
                  Recipient Acknowledgement Notes
                </label>
                <input
                  id="proof-notes"
                  type="text"
                  className="form-control"
                  value={acknowledgementNotes}
                  onChange={(e) => setAcknowledgementNotes(e.target.value)}
                  placeholder="Community center signed logbook ref"
                  disabled={submitting}
                />
              </div>
              <div className="mb-2">
                <label htmlFor="proof-url" className="form-label small">
                  Document Reference (Optional)
                </label>
                <input
                  id="proof-url"
                  type="text"
                  className="form-control"
                  value={proofUrl}
                  onChange={(e) => setProofUrl(e.target.value)}
                  disabled={submitting}
                />
              </div>
              <div>
                <label htmlFor="proof-file" className="form-label small">
                  Upload Receipt / Proof (JPEG, PNG, PDF up to 5 MB)
                </label>
                <input
                  id="proof-file"
                  type="file"
                  accept=".jpg,.jpeg,.png,.pdf,image/jpeg,image/png,application/pdf"
                  className="form-control"
                  onChange={(e) => setProofFile(e.target.files?.[0] || null)}
                  disabled={submitting}
                />
              </div>
            </div>
          )}

          {modalMode === 'REVIEW' && (
            <div>
              <label htmlFor="review-reason" className="form-label small">
                Reason for Coordinator Review
              </label>
              <textarea
                id="review-reason"
                className="form-control"
                rows="3"
                value={reviewReason}
                onChange={(e) => setReviewReason(e.target.value)}
                placeholder="e.g., Recipient acknowledgement code unavailable or expired"
                disabled={submitting}
              />
            </div>
          )}
        </ConfirmModal>
      </div>
    </div>
  );
}
