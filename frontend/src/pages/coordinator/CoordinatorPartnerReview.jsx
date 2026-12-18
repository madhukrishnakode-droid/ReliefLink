import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  approveOrganization,
  getOrganizationById,
  rejectOrganization
} from '../../api/partnerApi';
import ConfirmModal from '../../components/ConfirmModal';
import StatusBadge from '../../components/StatusBadge';
import { VERIFICATION_STATUSES } from '../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorPartnerReview() {
  const { id } = useParams();
  const [organization, setOrganization] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [approveRemarks, setApproveRemarks] = useState('');
  const [rejectReason, setRejectReason] = useState('');
  const [rejectError, setRejectError] = useState('');

  const [modalMode, setModalMode] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const loadOrganization = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getOrganizationById(id);
      setOrganization(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load organization details.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadOrganization();
  }, [loadOrganization]);

  const handleOpenReject = () => {
    if (!rejectReason.trim()) {
      setRejectError('Rejection reason is required.');
      return;
    }
    setRejectError('');
    setModalMode('REJECT');
  };

  const handleConfirmDecision = async () => {
    if (!modalMode || submitting) {
      return;
    }

    setSubmitting(true);
    setApiError('');
    setActionMessage('');

    try {
      let updated;
      if (modalMode === 'APPROVE') {
        updated = await approveOrganization(id, approveRemarks);
        setActionMessage('Organization approved and verified successfully.');
      } else {
        updated = await rejectOrganization(id, rejectReason.trim());
        setActionMessage('Organization rejected with reason recorded.');
      }
      setOrganization(updated);
      setModalMode(null);
      setApproveRemarks('');
      setRejectReason('');
    } catch (error) {
      setApiError(
        error?.response?.data?.message ||
          'Unable to apply decision. The organization may have been reviewed by another coordinator.'
      );
      setModalMode(null);
      await loadOrganization();
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading organization details...</span>
        </div>
      </div>
    );
  }

  if (!organization) {
    return (
      <div className="row justify-content-center">
        <div className="col-lg-8">
          <div className="alert alert-danger" role="alert">
            {apiError || 'Partner organization not found.'}
          </div>
          <Link to="/coordinator/partners" className="btn btn-secondary btn-sm">
            Back to Partner Organizations
          </Link>
        </div>
      </div>
    );
  }

  const isPending = organization.verificationStatus === VERIFICATION_STATUSES.PENDING;

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="d-flex justify-content-between align-items-center mb-3">
          <Link to="/coordinator/partners" className="btn btn-outline-secondary btn-sm">
            Back to Partner Organizations
          </Link>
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
                <h1 className="h4 mb-1">{organization.name}</h1>
                <span className="text-muted small">Organization ID: #{organization.id}</span>
              </div>
              <StatusBadge status={organization.verificationStatus} />
            </div>

            <div className="row g-3">
              <div className="col-md-6">
                <div className="text-muted small">Organization Type</div>
                <div className="fw-medium">{organization.type}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Service Area</div>
                <div className="fw-medium">{organization.serviceArea}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Contact Person</div>
                <div className="fw-medium">{organization.contactPerson}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Contact Number</div>
                <div className="fw-medium">{organization.contactNumber}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Account Representative</div>
                <div>
                  {organization.ownerName} ({organization.ownerEmail})
                </div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Registered At</div>
                <div>{formatDateTime(organization.createdAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Last Updated</div>
                <div>{formatDateTime(organization.updatedAt)}</div>
              </div>
              <div className="col-md-6">
                <div className="text-muted small">Latest Verification Decision</div>
                <div>
                  {organization.verifiedAt
                    ? `${formatDateTime(organization.verifiedAt)} by ${organization.verifiedByName || 'Coordinator'}`
                    : 'Not yet reviewed'}
                </div>
              </div>
              {organization.verificationRemarks && (
                <div className="col-12">
                  <div className="text-muted small">Verification Remarks / Reason</div>
                  <div className="border rounded p-2 bg-light">
                    {organization.verificationRemarks}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        {isPending && (
          <div className="row g-3 mb-4">
            <div className="col-md-6">
              <div className="card shadow-sm h-100 border-success">
                <div className="card-body p-3">
                  <h2 className="h6 text-success mb-2">Approve Organization</h2>
                  <div className="mb-3">
                    <label htmlFor="review-approve-remarks" className="form-label small">
                      Approval Remarks (Optional)
                    </label>
                    <textarea
                      id="review-approve-remarks"
                      className="form-control"
                      rows="3"
                      maxLength={1000}
                      value={approveRemarks}
                      onChange={(e) => setApproveRemarks(e.target.value)}
                      placeholder="Optional verification notes"
                    />
                  </div>
                  <button
                    type="button"
                    className="btn btn-success w-100"
                    onClick={() => setModalMode('APPROVE')}
                  >
                    Approve Organization
                  </button>
                </div>
              </div>
            </div>

            <div className="col-md-6">
              <div className="card shadow-sm h-100 border-danger">
                <div className="card-body p-3">
                  <h2 className="h6 text-danger mb-2">Reject Organization</h2>
                  <div className="mb-3">
                    <label htmlFor="review-reject-reason" className="form-label small">
                      Rejection Reason (Required)
                    </label>
                    <textarea
                      id="review-reject-reason"
                      className={`form-control ${rejectError ? 'is-invalid' : ''}`}
                      rows="3"
                      maxLength={1000}
                      value={rejectReason}
                      onChange={(e) => {
                        setRejectReason(e.target.value);
                        if (e.target.value.trim()) {
                          setRejectError('');
                        }
                      }}
                      placeholder="Explain why the application is rejected"
                    />
                    {rejectError && <div className="invalid-feedback">{rejectError}</div>}
                  </div>
                  <button
                    type="button"
                    className="btn btn-danger w-100"
                    onClick={handleOpenReject}
                  >
                    Reject Organization
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Verification & Profile Audit History</h2>
            {!organization.verificationHistory || organization.verificationHistory.length === 0 ? (
              <p className="text-muted small mb-0">No audit events recorded yet.</p>
            ) : (
              <ul className="list-group list-group-flush">
                {organization.verificationHistory.map((event) => (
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
          isOpen={modalMode === 'APPROVE'}
          title="Confirm Approval"
          message={`Approve "${organization.name}" as a verified partner organization?`}
          confirmLabel="Confirm Approve"
          confirmVariant="success"
          submitting={submitting}
          onConfirm={handleConfirmDecision}
          onCancel={() => !submitting && setModalMode(null)}
        />

        <ConfirmModal
          isOpen={modalMode === 'REJECT'}
          title="Confirm Rejection"
          message={`Reject "${organization.name}" with reason: "${rejectReason.trim()}"?`}
          confirmLabel="Confirm Reject"
          confirmVariant="danger"
          submitting={submitting}
          onConfirm={handleConfirmDecision}
          onCancel={() => !submitting && setModalMode(null)}
        />
      </div>
    </div>
  );
}
