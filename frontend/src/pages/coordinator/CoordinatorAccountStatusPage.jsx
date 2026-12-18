import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { resubmitCoordinatorRegistration } from '../../api/authApi';
import { useAuth } from '../../hooks/useAuth';
import { COORDINATOR_APPROVAL_STATUSES, formatDashboardDateTime } from '../../utils/constants';

export default function CoordinatorAccountStatusPage() {
  const {
    user,
    approvalStatus,
    preferredServiceArea,
    approvalRemarks,
    reviewedAt,
    assignedAreas,
    restoreAuth
  } = useAuth();

  const [nameInput, setNameInput] = useState(user?.name || '');
  const [areaInput, setAreaInput] = useState(preferredServiceArea || '');
  const [refreshing, setRefreshing] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState('');
  const [apiError, setApiError] = useState('');

  useEffect(() => {
    setNameInput(user?.name || '');
    setAreaInput(preferredServiceArea || '');
  }, [user?.name, preferredServiceArea]);

  const effectiveStatus = approvalStatus || COORDINATOR_APPROVAL_STATUSES.APPROVED;

  const handleRefresh = async () => {
    setRefreshing(true);
    setApiError('');
    try {
      await restoreAuth();
    } catch {
      setApiError('Unable to refresh account status right now.');
    } finally {
      setRefreshing(false);
    }
  };

  const handleResubmit = async (event) => {
    event.preventDefault();
    if (submitting) return;

    const trimmedArea = areaInput.trim();
    if (!trimmedArea) {
      setApiError('Preferred service area is required.');
      return;
    }

    setSubmitting(true);
    setApiError('');
    setFeedback('');
    try {
      await resubmitCoordinatorRegistration({
        name: nameInput.trim() || undefined,
        preferredServiceArea: trimmedArea
      });
      await restoreAuth();
      setFeedback('Your Field Coordinator registration was resubmitted and is now pending Administrator review.');
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to resubmit registration.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="row justify-content-center" data-testid="coordinator-status-page">
      <div className="col-lg-8">
        <div className="card shadow-sm border-0">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-4">
              <div>
                <h1 className="h4 mb-1">Field Coordinator Account Status</h1>
                <p className="text-muted small mb-0">
                  Review your approval status before Field Coordinator operational tools are enabled.
                </p>
              </div>
              <button
                type="button"
                className="btn btn-outline-primary btn-sm"
                onClick={handleRefresh}
                disabled={refreshing}
              >
                {refreshing ? 'Refreshing...' : 'Refresh Status'}
              </button>
            </div>

            {feedback && (
              <div className="alert alert-success py-2 small" role="status">
                {feedback}
              </div>
            )}
            {apiError && (
              <div className="alert alert-danger py-2 small" role="alert">
                {apiError}
              </div>
            )}

            {effectiveStatus === COORDINATOR_APPROVAL_STATUSES.PENDING && (
              <div className="alert alert-warning mb-4" role="status">
                <h2 className="h6 mb-1">Pending Administrator Approval</h2>
                <p className="small mb-0">
                  Your Field Coordinator registration is awaiting Administrator review. Your preferred
                  service area is a request and must be approved and authorized by an Administrator
                  before community needs, matching, distribution, and reports unlock.
                </p>
              </div>
            )}

            {effectiveStatus === COORDINATOR_APPROVAL_STATUSES.REJECTED && (
              <div className="alert alert-danger mb-4" role="alert">
                <h2 className="h6 mb-1">Registration Rejected</h2>
                <p className="small mb-2">
                  An Administrator reviewed your Field Coordinator registration and did not approve it yet.
                </p>
                <div className="p-2 bg-white rounded border text-dark small">
                  <strong>Rejection Reason:</strong>{' '}
                  {approvalRemarks || 'No specific reason provided.'}
                </div>
                {reviewedAt && (
                  <div className="small mt-2 text-muted">
                    Reviewed: {formatDashboardDateTime(reviewedAt)}
                  </div>
                )}
              </div>
            )}

            {effectiveStatus === COORDINATOR_APPROVAL_STATUSES.APPROVED && (
              <div className="alert alert-success mb-4" role="status">
                <h2 className="h6 mb-1">Registration Approved</h2>
                <p className="small mb-2">
                  Your Field Coordinator account is approved.{' '}
                  {assignedAreas.length > 0
                    ? `Authorized service areas: ${assignedAreas.join(', ')}.`
                    : 'Ask an Administrator to assign authorized service areas if none appear yet.'}
                </p>
                <Link className="btn btn-success btn-sm" to="/coordinator/dashboard">
                  Open Coordinator Dashboard &rarr;
                </Link>
              </div>
            )}

            <div className="row g-3 mb-4">
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Full Name</div>
                  <div className="fw-semibold">{user?.name || '—'}</div>
                </div>
              </div>
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Email Address</div>
                  <div className="fw-semibold">{user?.email || '—'}</div>
                </div>
              </div>
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Approval Status</div>
                  <div>
                    <span
                      className={`badge ${
                        effectiveStatus === COORDINATOR_APPROVAL_STATUSES.APPROVED
                          ? 'bg-success'
                          : effectiveStatus === COORDINATOR_APPROVAL_STATUSES.REJECTED
                            ? 'bg-danger'
                            : 'bg-warning text-dark'
                      }`}
                    >
                      {effectiveStatus}
                    </span>
                  </div>
                </div>
              </div>
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Preferred Service Area (Requested)</div>
                  <div className="fw-semibold">{preferredServiceArea || 'Not specified'}</div>
                </div>
              </div>
            </div>

            {effectiveStatus === COORDINATOR_APPROVAL_STATUSES.REJECTED && (
              <form onSubmit={handleResubmit} className="border-top pt-3">
                <h2 className="h6 mb-2">Update &amp; Resubmit Registration</h2>
                <p className="text-muted small mb-3">
                  Correct your coordinator details or requested service area and resubmit for Administrator approval.
                </p>
                <div className="row g-3">
                  <div className="col-md-6">
                    <label htmlFor="resubmit-coord-name" className="form-label small fw-semibold">
                      Full Name
                    </label>
                    <input
                      id="resubmit-coord-name"
                      type="text"
                      className="form-control form-control-sm"
                      value={nameInput}
                      onChange={(e) => setNameInput(e.target.value)}
                      maxLength={120}
                      disabled={submitting}
                    />
                  </div>
                  <div className="col-md-6">
                    <label htmlFor="resubmit-coord-area" className="form-label small fw-semibold">
                      Preferred Service Area
                    </label>
                    <input
                      id="resubmit-coord-area"
                      type="text"
                      className="form-control form-control-sm"
                      value={areaInput}
                      onChange={(e) => setAreaInput(e.target.value)}
                      maxLength={160}
                      disabled={submitting}
                      required
                    />
                  </div>
                </div>
                <div className="mt-3">
                  <button type="submit" className="btn btn-primary btn-sm" disabled={submitting}>
                    {submitting ? 'Resubmitting...' : 'Resubmit for Approval'}
                  </button>
                </div>
              </form>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
