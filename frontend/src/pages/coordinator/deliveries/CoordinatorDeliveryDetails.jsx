import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  confirmDelivery,
  generateAcknowledgementCode,
  getDeliveryDetails,
  rejectDeliveryEvidence
} from '../../../api/deliveryApi';
import ConfirmModal from '../../../components/ConfirmModal';
import DispatchStatusBadge from '../../../components/DispatchStatusBadge';
import QuantityProgressBar from '../../../components/QuantityProgressBar';
import VerificationStatusBadge from '../../../components/VerificationStatusBadge';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorDeliveryDetails() {
  const { dispatchId } = useParams();
  const [details, setDetails] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  // Ephemeral plaintext code shown only from immediate generation response; cleared on leave.
  const [generatedCodeInfo, setGeneratedCodeInfo] = useState(null);
  const [modalMode, setModalMode] = useState(null); // REGENERATE_ACK | CONFIRM | REJECT
  const [reasonOrRemarks, setReasonOrRemarks] = useState('');
  const [modalError, setModalError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadDetails = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getDeliveryDetails(dispatchId);
      setDetails(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load delivery verification details.');
    } finally {
      setLoading(false);
    }
  }, [dispatchId]);

  useEffect(() => {
    loadDetails();
    return () => {
      setGeneratedCodeInfo(null);
    };
  }, [loadDetails]);

  const handleGenerateCode = async () => {
    setSubmitting(true);
    setApiError('');
    setModalError('');
    try {
      const res = await generateAcknowledgementCode(dispatchId);
      setGeneratedCodeInfo(res);
      setModalMode(null);
      setActionMessage('Single-use acknowledgement code generated. Share securely only with the recipient representative.');
      await loadDetails();
    } catch (error) {
      const msg = error?.response?.data?.message || 'Unable to generate acknowledgement code.';
      setApiError(msg);
      setModalMode(null);
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmOrReject = async () => {
    if (!reasonOrRemarks.trim()) {
      setModalError(modalMode === 'CONFIRM' ? 'Review remarks are required.' : 'Rejection reason is required.');
      return;
    }
    setSubmitting(true);
    setModalError('');
    try {
      if (modalMode === 'CONFIRM') {
        const updated = await confirmDelivery(dispatchId, reasonOrRemarks.trim());
        setDetails(updated);
        setGeneratedCodeInfo(null);
        setActionMessage('Delivery confirmed. Allocation FULFILLED and Need fulfilment updated.');
      } else {
        const updated = await rejectDeliveryEvidence(dispatchId, reasonOrRemarks.trim());
        setDetails(updated);
        setActionMessage('Evidence marked REJECTED. Dispatch remains DELIVERED awaiting corrected evidence.');
      }
      setModalMode(null);
      setReasonOrRemarks('');
    } catch (error) {
      setModalError(error?.response?.data?.message || 'Unable to complete verification decision.');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading delivery details...</span>
        </div>
      </div>
    );
  }

  if (!details) {
    return (
      <div className="card shadow-sm">
        <div className="card-body p-4">
          <div className="alert alert-danger">{apiError || 'Delivery record not found.'}</div>
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/deliveries">
            Back to Delivery Verification
          </Link>
        </div>
      </div>
    );
  }

  const canGenerateCode =
    !['CANCELLED', 'DECLINED', 'CONFIRMED'].includes(details.dispatchStatus) &&
    details.verificationStatus !== 'VERIFIED';
  const hasUnresolvedDiscrepancy = details.hasDiscrepancy && !details.discrepancyResolved;
  const canConfirm =
    details.dispatchStatus === 'DELIVERED' &&
    details.verificationStatus !== 'VERIFIED' &&
    details.verificationStatus !== 'REJECTED' &&
    details.hasEvidence &&
    !hasUnresolvedDiscrepancy;
  const canReject =
    details.dispatchStatus === 'DELIVERED' &&
    details.verificationStatus !== 'VERIFIED' &&
    details.hasEvidence;

  return (
    <div className="row justify-content-center">
      <div className="col-lg-10">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/deliveries">
            &larr; Back to Delivery Verification
          </Link>
          <div className="d-flex flex-wrap gap-2">
            {canGenerateCode && (
              <button
                type="button"
                className="btn btn-outline-primary btn-sm"
                disabled={submitting}
                onClick={() => {
                  if (details.acknowledgementGenerationCount > 0) {
                    setModalMode('REGENERATE_ACK');
                  } else {
                    handleGenerateCode();
                  }
                }}
              >
                {details.acknowledgementGenerationCount > 0
                  ? 'Regenerate Acknowledgement Code'
                  : 'Generate Acknowledgement Code'}
              </button>
            )}
            {canConfirm && (
              <button
                type="button"
                className="btn btn-success btn-sm"
                onClick={() => {
                  setReasonOrRemarks('');
                  setModalError('');
                  setModalMode('CONFIRM');
                }}
              >
                Confirm Delivery
              </button>
            )}
            {canReject && (
              <button
                type="button"
                className="btn btn-outline-danger btn-sm"
                onClick={() => {
                  setReasonOrRemarks('');
                  setModalError('');
                  setModalMode('REJECT');
                }}
              >
                Reject Evidence
              </button>
            )}
          </div>
        </div>

        {generatedCodeInfo && (
          <div className="alert alert-info border-primary" role="status">
            <div className="fw-semibold">
              Single-Use Acknowledgement Code: <span className="fs-5 ms-1">{generatedCodeInfo.acknowledgementCode}</span>
            </div>
            <div className="small mt-1">
              Expires: {formatDateTime(generatedCodeInfo.expiresAt)} &middot; Generations:{' '}
              {generatedCodeInfo.generationCount}/{generatedCodeInfo.maxGenerationsPerTask}. Communicate this code only
              to the authorized community representative, not to the volunteer before physical handover.
            </div>
          </div>
        )}

        {hasUnresolvedDiscrepancy && (
          <div className="alert alert-danger" role="alert">
            <strong>Unresolved Delivery Discrepancy ({details.discrepancyType}):</strong>{' '}
            {details.discrepancyRemarks}. Automatic or full-quantity confirmation is blocked until discrepancy resolution.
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
                  Delivery Verification — Dispatch #{details.dispatchId}
                </h1>
                <div className="text-muted small">
                  {details.resourceName} &middot; Allocation #{details.allocationId} ({details.allocationStatus})
                </div>
              </div>
              <div className="d-flex flex-wrap gap-2">
                <DispatchStatusBadge status={details.dispatchStatus} overdue={details.overdue} />
                <VerificationStatusBadge
                  status={details.verificationStatus}
                  hasDiscrepancy={details.hasDiscrepancy}
                  discrepancyResolved={details.discrepancyResolved}
                />
              </div>
            </div>

            <div className="row g-3 mb-3">
              <div className="col-md-4">
                <div className="text-muted small">Allocated / Reported Delivered</div>
                <div className="fw-semibold">
                  {details.allocatedQty} {details.unit} / {details.reportedDeliveredQty ?? '—'} {details.unit}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Volunteer &amp; Partner</div>
                <div>{details.volunteerName}</div>
                <div className="small text-muted">{details.partnerName}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Verification Method</div>
                <div>{details.verificationMethod || 'Pending'}</div>
                {details.confirmedAt && (
                  <div className="small text-muted">Confirmed: {formatDateTime(details.confirmedAt)}</div>
                )}
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Actual Pickup</div>
                <div>{formatDateTime(details.pickedUpAt)}</div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Actual Delivery</div>
                <div>
                  {formatDateTime(details.deliveredAt)}{' '}
                  {details.lateDelivery && <span className="badge bg-warning text-dark">Late</span>}
                </div>
              </div>
              <div className="col-md-4">
                <div className="text-muted small">Acknowledgement Metadata</div>
                <div className="small">
                  Issued: {formatDateTime(details.acknowledgementIssuedAt)} &middot; Attempts:{' '}
                  {details.acknowledgementAttemptCount}
                </div>
              </div>
              <div className="col-12">
                <div className="text-muted small">Submitted Delivery Evidence &amp; Remarks</div>
                <div className="border rounded p-3 bg-light small">
                  <div>
                    <strong>Delivery Remarks:</strong> {details.deliveryRemarks || '—'}
                  </div>
                  <div>
                    <strong>Evidence Remarks:</strong> {details.proofRemarks || '—'}
                  </div>
                  <div>
                    <strong>Acknowledgement Notes:</strong> {details.acknowledgementNotes || '—'}
                  </div>
                  <div>
                    <strong>Review Request Reason:</strong> {details.reviewRequestReason || '—'}
                  </div>
                  {details.proofUrl && (
                    <div>
                      <strong>Proof Reference:</strong> {details.proofUrl}
                    </div>
                  )}
                  {details.rejectionReason && (
                    <div className="text-danger mt-2">
                      <strong>Previous Rejection Reason:</strong> {details.rejectionReason}
                    </div>
                  )}
                </div>
              </div>
            </div>

            {details.needFulfilment && (
              <QuantityProgressBar
                label={`Need #${details.needId} (${details.needStatus}) Fulfilment`}
                total={details.needFulfilment.requiredQuantity}
                reserved={details.needFulfilment.activeReservedQuantity}
                delivered={details.needFulfilment.verifiedDeliveredQuantity}
                remaining={details.needFulfilment.remainingAllocatableQuantity}
                unit={details.unit}
                showFulfilmentPct
              />
            )}
          </div>
        </div>

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Verification &amp; Dispatch Audit History</h2>
            {!details.dispatchAuditHistory || details.dispatchAuditHistory.length === 0 ? (
              <p className="text-muted small mb-0">No events recorded yet.</p>
            ) : (
              <ul className="list-group list-group-flush">
                {details.dispatchAuditHistory.map((event) => (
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
          isOpen={modalMode === 'REGENERATE_ACK'}
          title="Regenerate Acknowledgement Code"
          message="Regenerating an acknowledgement code immediately invalidates any previously issued code for this dispatch task."
          confirmLabel="Confirm Regenerate"
          confirmVariant="warning"
          submitting={submitting}
          onConfirm={handleGenerateCode}
          onCancel={() => !submitting && setModalMode(null)}
        />

        <ConfirmModal
          isOpen={modalMode === 'CONFIRM' || modalMode === 'REJECT'}
          title={modalMode === 'CONFIRM' ? 'Confirm Verified Delivery' : 'Reject Delivery Evidence'}
          message={
            modalMode === 'CONFIRM'
              ? `Verify delivery of ${details.reportedDeliveredQty ?? details.allocatedQty} ${details.unit} for Dispatch #${details.dispatchId}. This transitions Dispatch to CONFIRMED, Allocation to FULFILLED, and updates Need fulfilment.`
              : `Reject submitted evidence for Dispatch #${details.dispatchId}. Dispatch remains DELIVERED and reservation remains active until corrected evidence is submitted.`
          }
          confirmLabel={modalMode === 'CONFIRM' ? 'Confirm Delivery' : 'Confirm Reject'}
          confirmVariant={modalMode === 'CONFIRM' ? 'success' : 'danger'}
          submitting={submitting}
          onConfirm={handleConfirmOrReject}
          onCancel={() => !submitting && setModalMode(null)}
        >
          {modalError && (
            <div className="alert alert-danger py-2 small" role="alert">
              {modalError}
            </div>
          )}
          <div>
            <label htmlFor="coord-review-input" className="form-label small">
              {modalMode === 'CONFIRM' ? 'Review Remarks' : 'Rejection Reason'}
            </label>
            <textarea
              id="coord-review-input"
              className="form-control"
              rows="3"
              maxLength={1000}
              value={reasonOrRemarks}
              onChange={(e) => setReasonOrRemarks(e.target.value)}
              placeholder={
                modalMode === 'CONFIRM'
                  ? 'Document how submitted delivery evidence was verified'
                  : 'Explain why submitted evidence is rejected and what correction is needed'
              }
              disabled={submitting}
            />
          </div>
        </ConfirmModal>
      </div>
    </div>
  );
}
