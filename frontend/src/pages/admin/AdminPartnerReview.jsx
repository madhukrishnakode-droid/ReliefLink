import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  approveAdminOrganization,
  fetchAdminPartnerCertificateBlob,
  getAdminOrganizationById,
  rejectAdminOrganization
} from '../../api/adminApi';
import ConfirmModal from '../../components/ConfirmModal';
import StatusBadge from '../../components/StatusBadge';
import { VERIFICATION_STATUSES } from '../../utils/constants';

function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function AdminPartnerReview() {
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
      const data = await getAdminOrganizationById(id);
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

  const handleConfirmDecision = async () => {
    if (!modalMode || submitting) return;
    setSubmitting(true);
    setApiError('');
    setActionMessage('');
    try {
      const updated =
        modalMode === 'APPROVE'
          ? await approveAdminOrganization(id, approveRemarks)
          : await rejectAdminOrganization(id, rejectReason.trim());
      setOrganization(updated);
      setActionMessage(
        modalMode === 'APPROVE'
          ? 'Organization verified successfully.'
          : 'Organization rejected with feedback recorded.'
      );
      setModalMode(null);
      setApproveRemarks('');
      setRejectReason('');
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to apply verification decision.');
      setModalMode(null);
      await loadOrganization();
    } finally {
      setSubmitting(false);
    }
  };

  const handleViewCertificate = async () => {
    setApiError('');
    try {
      const { url } = await fetchAdminPartnerCertificateBlob(id);
      window.open(url, '_blank', 'noopener,noreferrer');
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load NGO certificate file.');
    }
  };

  if (loading) {
    return (
      <div className="card shadow-sm border-0">
        <div className="card-body p-4 text-center text-muted">Loading organization details...</div>
      </div>
    );
  }

  if (!organization) {
    return (
      <div className="card shadow-sm border-0">
        <div className="card-body p-4">
          <div className="alert alert-danger mb-3">{apiError || 'Organization not found.'}</div>
          <Link to="/admin/organizations" className="btn btn-outline-secondary btn-sm">
            Back to Organizations
          </Link>
        </div>
      </div>
    );
  }

  const isPending = organization.verificationStatus === VERIFICATION_STATUSES.PENDING;

  return (
    <div className="row g-4">
      <div className="col-lg-8">
        <div className="card shadow-sm border-0 mb-4">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
              <div>
                <Link to="/admin/organizations" className="small text-decoration-none">
                  ← Back to Organizations
                </Link>
                <h1 className="h4 mt-1 mb-0">{organization.name}</h1>
                <p className="text-muted small mb-0">{organization.type}</p>
              </div>
              <StatusBadge status={organization.verificationStatus} />
            </div>

            {actionMessage && <div className="alert alert-success py-2 small">{actionMessage}</div>}
            {apiError && <div className="alert alert-danger py-2 small">{apiError}</div>}

            <div className="row g-3 small">
              <div className="col-sm-6">
                <strong>Contact Person:</strong> {organization.contactPerson}
              </div>
              <div className="col-sm-6">
                <strong>Contact Number:</strong> {organization.contactNumber}
              </div>
              <div className="col-sm-6">
                <strong>Service Area:</strong> {organization.serviceArea}
              </div>
              <div className="col-sm-6">
                <strong>Registered By:</strong> {organization.accountOwnerEmail || organization.accountOwnerName}
              </div>
              <div className="col-sm-6">
                <strong>Submitted:</strong> {formatDateTime(organization.createdAt)}
              </div>
              <div className="col-sm-6">
                <strong>NGO Certificate Number:</strong>{' '}
                {organization.certificateNumber || 'Not provided'}
              </div>
              <div className="col-sm-6">
                <strong>Issued Certificate:</strong>{' '}
                {organization.hasCertificate ? (
                  <>
                    <span>{organization.certificateFileName}</span>{' '}
                    <button
                      type="button"
                      className="btn btn-outline-primary btn-sm py-0 px-2 ms-1"
                      onClick={handleViewCertificate}
                    >
                      View Issued Certificate
                    </button>
                  </>
                ) : (
                  <span className="text-muted">Not uploaded</span>
                )}
              </div>
              {organization.verifiedAt && (
                <div className="col-sm-6">
                  <strong>Last Decision:</strong> {formatDateTime(organization.verifiedAt)} (
                  {organization.verifiedByEmail || organization.verifiedByName})
                </div>
              )}
              {organization.verificationRemarks && (
                <div className="col-12">
                  <div className="p-2 bg-light rounded border">
                    <strong>Verification Remarks:</strong> {organization.verificationRemarks}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        <div className="card shadow-sm border-0">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Verification Audit History</h2>
            {(organization.verificationHistory || []).length === 0 ? (
              <p className="text-muted small mb-0">No history events recorded.</p>
            ) : (
              <ul className="list-group list-group-flush small">
                {organization.verificationHistory.map((ev) => (
                  <li key={ev.id} className="list-group-item px-0">
                    <div className="d-flex justify-content-between">
                      <strong>{ev.action}</strong>
                      <span className="text-muted">{formatDateTime(ev.createdAt)}</span>
                    </div>
                    <div className="text-muted">{ev.description}</div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      </div>

      <div className="col-lg-4">
        <div className="card shadow-sm border-0">
          <div className="card-body p-4">
            <h2 className="h6 mb-3">Administrator Verification Decision</h2>
            {isPending ? (
              <>
                <div className="mb-3">
                  <label htmlFor="review-approve-remarks" className="form-label small fw-semibold">
                    Approval Remarks (optional)
                  </label>
                  <textarea
                    id="review-approve-remarks"
                    rows={2}
                    className="form-control form-control-sm"
                    value={approveRemarks}
                    onChange={(e) => setApproveRemarks(e.target.value)}
                  />
                  <button
                    type="button"
                    className="btn btn-success btn-sm w-100 mt-2"
                    onClick={() => setModalMode('APPROVE')}
                  >
                    Approve &amp; Verify Organization
                  </button>
                </div>

                <hr />

                <div>
                  <label htmlFor="review-reject-reason" className="form-label small fw-semibold">
                    Rejection Reason
                  </label>
                  <textarea
                    id="review-reject-reason"
                    rows={3}
                    className={`form-control form-control-sm${rejectError ? ' is-invalid' : ''}`}
                    value={rejectReason}
                    onChange={(e) => {
                      setRejectReason(e.target.value);
                      if (rejectError) setRejectError('');
                    }}
                  />
                  {rejectError && <div className="invalid-feedback">{rejectError}</div>}
                  <button
                    type="button"
                    className="btn btn-outline-danger btn-sm w-100 mt-2"
                    onClick={() => {
                      if (!rejectReason.trim()) {
                        setRejectError('Rejection reason is required.');
                        return;
                      }
                      setModalMode('REJECT');
                    }}
                  >
                    Reject Application
                  </button>
                </div>
              </>
            ) : (
              <div className="alert alert-light border small mb-0">
                Current status is <strong>{organization.verificationStatus}</strong>. Only pending
                applications can be approved or rejected.
              </div>
            )}
          </div>
        </div>
      </div>

      <ConfirmModal
        isOpen={Boolean(modalMode)}
        title={modalMode === 'APPROVE' ? 'Approve Partner Organization' : 'Reject Partner Organization'}
        confirmLabel={modalMode === 'APPROVE' ? 'Approve Organization' : 'Reject Organization'}
        confirmVariant={modalMode === 'APPROVE' ? 'success' : 'danger'}
        submitting={submitting}
        onCancel={() => setModalMode(null)}
        onConfirm={handleConfirmDecision}
      >
        <p className="mb-0">
          {modalMode === 'APPROVE'
            ? `Verify "${organization.name}" so it can publish resource offers?`
            : `Reject "${organization.name}" with reason: "${rejectReason}"?`}
        </p>
      </ConfirmModal>
    </div>
  );
}
