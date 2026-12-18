import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { registerOrganization } from '../../api/partnerApi';
import OrganizationForm from '../../components/OrganizationForm';

export default function PartnerOrganizationRegister() {
  const navigate = useNavigate();
  const [submitting, setSubmitting] = useState(false);
  const [apiError, setApiError] = useState('');
  const [serverFieldErrors, setServerFieldErrors] = useState({});

  const handleSubmit = async (payload) => {
    if (submitting) {
      return;
    }

    setSubmitting(true);
    setApiError('');
    setServerFieldErrors({});

    try {
      await registerOrganization(payload);
      navigate('/partner/organization', {
        replace: true,
        state: {
          message:
            'Organization registered successfully and submitted for coordinator verification.'
        }
      });
    } catch (error) {
      const data = error?.response?.data;
      if (data?.fieldErrors && typeof data.fieldErrors === 'object') {
        setServerFieldErrors(data.fieldErrors);
      }
      setApiError(
        data?.message || 'Unable to register your organization. Please check your details.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="row justify-content-center">
      <div className="col-lg-8">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <h1 className="h4 mb-0">Register Partner Organization</h1>
              <Link to="/partner/organization" className="btn btn-outline-secondary btn-sm">
                Back to Profile
              </Link>
            </div>

            <div className="alert alert-info small" role="note">
              Your organization must be reviewed and verified by a field coordinator before your
              account becomes eligible to publish resource offers.
            </div>

            {apiError && (
              <div className="alert alert-danger" role="alert">
                {apiError}
              </div>
            )}

            <OrganizationForm
              submitLabel="Register Organization"
              submitting={submitting}
              serverFieldErrors={serverFieldErrors}
              onSubmit={handleSubmit}
              onCancel={() => navigate('/partner/organization')}
            />
          </div>
        </div>
      </div>
    </div>
  );
}
