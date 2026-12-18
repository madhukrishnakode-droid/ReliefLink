import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getOrganizationById } from '../../api/partnerApi';
import StatusBadge from '../../components/StatusBadge';

export default function CoordinatorPartnerReview() {
  const { id } = useParams();
  const [organization, setOrganization] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadOrganization = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getOrganizationById(id);
      setOrganization(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load verified organization profile.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadOrganization();
  }, [loadOrganization]);

  if (loading) {
    return (
      <div className="card shadow-sm border-0">
        <div className="card-body p-4 text-center text-muted">Loading organization profile...</div>
      </div>
    );
  }

  if (!organization) {
    return (
      <div className="card shadow-sm border-0">
        <div className="card-body p-4">
          <div className="alert alert-danger mb-3">{apiError || 'Organization not accessible.'}</div>
          <Link to="/coordinator/partners" className="btn btn-outline-secondary btn-sm">
            Back to Verified Partners
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
          <div>
            <Link to="/coordinator/partners" className="small text-decoration-none">
              ← Back to Verified Partners
            </Link>
            <h1 className="h4 mt-1 mb-0">{organization.name}</h1>
            <p className="text-muted small mb-0">{organization.type}</p>
          </div>
          <StatusBadge status={organization.verificationStatus} />
        </div>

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
            <strong>Account Contact:</strong> {organization.accountOwnerEmail || organization.accountOwnerName}
          </div>
        </div>
      </div>
    </div>
  );
}
