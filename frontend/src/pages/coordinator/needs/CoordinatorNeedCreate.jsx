import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { createNeed } from '../../../api/needApi';
import NeedForm from '../../../components/NeedForm';

export default function CoordinatorNeedCreate() {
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
      const created = await createNeed(payload);
      navigate(`/coordinator/needs/${created.id}`, {
        replace: true,
        state: {
          message:
            'Community need registered with PENDING status. Explicit verification is required before resource matching.'
        }
      });
    } catch (error) {
      const data = error?.response?.data;
      if (data?.fieldErrors && typeof data.fieldErrors === 'object') {
        setServerFieldErrors(data.fieldErrors);
      }
      setApiError(data?.message || 'Unable to register community need.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <h1 className="h4 mb-0">Register Community Need</h1>
              <Link to="/coordinator/needs" className="btn btn-outline-secondary btn-sm">
                Back to Community Needs
              </Link>
            </div>

            <div className="alert alert-info small" role="note">
              Newly registered needs default to <strong>PENDING</strong> and require coordinator
              verification before becoming eligible for resource matching.
            </div>

            {apiError && (
              <div className="alert alert-danger" role="alert">
                {apiError}
              </div>
            )}

            <NeedForm
              submitLabel="Create Community Need"
              submitting={submitting}
              serverFieldErrors={serverFieldErrors}
              onSubmit={handleSubmit}
              onCancel={() => navigate('/coordinator/needs')}
            />
          </div>
        </div>
      </div>
    </div>
  );
}
