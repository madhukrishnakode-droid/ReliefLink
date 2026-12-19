import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  fetchMyCertificateBlob,
  getMyOrganization,
  resubmitOrganization,
  updateMyOrganization,
  uploadMyCertificate
} from '../../api/partnerApi';
import OrganizationForm from '../../components/OrganizationForm';
import StatusBadge from '../../components/StatusBadge';
import { VERIFICATION_STATUSES } from '../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function PartnerOrganizationProfile() {
  const location = useLocation();
  const [organization, setOrganization] = useState(null);
  const [notRegistered, setNotRegistered] = useState(false);
  const [loading, setLoading] = useState(true);
  const [editing, setEditing] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [resubmitting, setResubmitting] = useState(false);
  const [apiError, setApiError] = useState('');
  const [serverFieldErrors, setServerFieldErrors] = useState({});
  const [successMessage, setSuccessMessage] = useState(location.state?.message || '');

  const loadOrganization = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getMyOrganization();
      setOrganization(data);
      setNotRegistered(false);
    } catch (error) {
      if (error?.response?.status === 404) {
        setOrganization(null);
        setNotRegistered(true);
      } else {
        setApiError(error?.response?.data?.message || 'Unable to load organization profile.');
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOrganization();
  }, [loadOrganization]);

  const handleUpdate = async (payload, certificateFile = null) => {
    if (submitting) {
      return;
    }

    setSubmitting(true);
    setApiError('');
    setSuccessMessage('');
    setServerFieldErrors({});

    try {
      let updated = await updateMyOrganization(payload);
      if (certificateFile) {
        updated = await uploadMyCertificate(certificateFile, payload.certificateNumber);
      }
      setOrganization(updated);
      setEditing(false);
      setSuccessMessage('Organization profile updated successfully.');
    } catch (error) {
      const data = error?.response?.data;
      if (data?.fieldErrors && typeof data.fieldErrors === 'object') {
        setServerFieldErrors(data.fieldErrors);
      }
      setApiError(data?.message || 'Unable to update organization profile.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleViewCertificate = async () => {
    setApiError('');
    try {
      const { url } = await fetchMyCertificateBlob();
      window.open(url, '_blank', 'noopener,noreferrer');
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to open uploaded NGO certificate.');
    }
  };

  const handleResubmit = async () => {
    if (resubmitting) {
      return;
    }

    setResubmitting(true);
    setApiError('');
    setSuccessMessage('');

    try {
      const updated = await resubmitOrganization();
      setOrganization(updated);
      setEditing(false);
      setSuccessMessage(
        'Organization resubmitted for verification. Status has returned to PENDING.'
      );
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to resubmit organization.');
    } finally {
      setResubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading organization profile...</span>
        </div>
      </div>
    );
  }

  if (notRegistered) {
    return (
      <div className="row justify-content-center">
        <div className="col-lg-8">
          <div className="card shadow-sm">
            <div className="card-body p-4 text-center">
              <h1 className="h4 mb-2">Organization Registration Required</h1>
              <p className="text-muted mb-4">
                You have not registered a partner organization yet. Register your organization to
                submit it for administrator verification before publishing resource offers.
              </p>
              <Link to="/partner/organization/register" className="btn btn-primary">
                Register Organization
              </Link>
            </div>
          </div>
        </div>
      </div>
    );
  }

  const status = organization?.verificationStatus;
  const isVerified = status === VERIFICATION_STATUSES.VERIFIED;
  const isPending = status === VERIFICATION_STATUSES.PENDING;
  const isRejected = status === VERIFICATION_STATUSES.REJECTED;

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
              <div>
                <h1 className="h4 mb-1">{organization?.name || 'My Organization'}</h1>
                <div className="small text-muted">
                  Verification Status: <StatusBadge status={status} />
                </div>
              </div>

              {!editing && organization && (
                <div className="d-flex gap-2">
                  <button
                    type="button"
                    className="btn btn-outline-primary btn-sm"
                    onClick={() => {
                      setApiError('');
                      setSuccessMessage('');
                      setEditing(true);
                    }}
                  >
                    {isVerified ? 'Edit Contact Details' : 'Edit Organization'}
                  </button>
                  {isRejected && (
                    <button
                      type="button"
                      className="btn btn-warning btn-sm"
                      onClick={handleResubmit}
                      disabled={resubmitting}
                    >
                      {resubmitting ? 'Resubmitting...' : 'Resubmit for Verification'}
                    </button>
                  )}
                </div>
              )}
            </div>

            {successMessage && (
              <div className="alert alert-success" role="status">
                {successMessage}
              </div>
            )}

            {apiError && (
              <div className="alert alert-danger" role="alert">
                {apiError}
              </div>
            )}

            {isPending && (
              <div className="alert alert-warning" role="note">
                <strong>Awaiting Administrator Review:</strong> Your organization application is
                currently pending verification. You can sign in and update your details or
                certificate while waiting, but publishing resource offers unlocks only after
                Administrator approval.
              </div>
            )}

            {isVerified && (
              <div className="alert alert-success" role="note">
                <strong>Verified Organization:</strong> Your organization is verified and eligible
                to publish resource offers.
              </div>
            )}

            {isRejected && (
              <div className="alert alert-danger" role="alert">
                <div className="fw-semibold mb-1">Application Rejected</div>
                <div>
                  <strong>Reason:</strong>{' '}
                  {organization.verificationRemarks || 'No rejection reason provided.'}
                </div>
                <div className="small mt-2">
                  Please correct your organization details using Edit Organization, then click
                  Resubmit for Verification.
                </div>
              </div>
            )}

            {editing ? (
              <OrganizationForm
                initialValues={organization}
                submitLabel="Save Changes"
                submitting={submitting}
                lockIdentityFields={isVerified}
                requireCertificate={!isVerified && Boolean(organization?.certificateNumber)}
                showCertificateUpload={!isVerified}
                serverFieldErrors={serverFieldErrors}
                onSubmit={handleUpdate}
                onCancel={() => {
                  setEditing(false);
                  setApiError('');
                  setServerFieldErrors({});
                }}
              />
            ) : (
              organization && (
                <div className="row g-3 mt-1">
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
                    <div className="text-muted small">Registration Date</div>
                    <div>{formatDateTime(organization.createdAt)}</div>
                  </div>
                  <div className="col-md-6">
                    <div className="text-muted small">Verification Decision Date</div>
                    <div>{formatDateTime(organization.verifiedAt)}</div>
                  </div>
                  <div className="col-md-6">
                    <div className="text-muted small">NGO Certificate Number</div>
                    <div className="fw-medium">{organization.certificateNumber || 'Not provided'}</div>
                  </div>
                  <div className="col-md-6">
                    <div className="text-muted small">Issued NGO Certificate</div>
                    <div className="d-flex flex-wrap align-items-center gap-2">
                      <span>{organization.certificateFileName || 'No certificate file uploaded'}</span>
                      {organization.hasCertificate && (
                        <button
                          type="button"
                          className="btn btn-outline-primary btn-sm py-0 px-2"
                          onClick={handleViewCertificate}
                        >
                          View Certificate
                        </button>
                      )}
                    </div>
                  </div>
                  {organization.verificationRemarks && !isRejected && (
                    <div className="col-12">
                      <div className="text-muted small">Verification Remarks</div>
                      <div>{organization.verificationRemarks}</div>
                    </div>
                  )}
                </div>
              )
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
