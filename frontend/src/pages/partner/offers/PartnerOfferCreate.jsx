import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { createOffer } from '../../../api/offerApi';
import { getMyOrganization } from '../../../api/partnerApi';
import OfferForm from '../../../components/OfferForm';
import { VERIFICATION_STATUSES } from '../../../utils/constants';

export default function PartnerOfferCreate() {
  const navigate = useNavigate();
  const [org, setOrg] = useState(null);
  const [checkingOrg, setCheckingOrg] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [apiError, setApiError] = useState('');
  const [serverFieldErrors, setServerFieldErrors] = useState({});

  useEffect(() => {
    let active = true;
    getMyOrganization()
      .then((data) => {
        if (active) {
          setOrg(data);
        }
      })
      .catch(() => {
        if (active) {
          setOrg(null);
        }
      })
      .finally(() => {
        if (active) {
          setCheckingOrg(false);
        }
      });

    return () => {
      active = false;
    };
  }, []);

  const handleSubmit = async (payload) => {
    if (submitting) {
      return;
    }

    setSubmitting(true);
    setApiError('');
    setServerFieldErrors({});

    try {
      const created = await createOffer(payload);
      navigate(`/partner/offers/${created.id}`, {
        replace: true,
        state: { message: 'Resource offer published successfully.' }
      });
    } catch (error) {
      const data = error?.response?.data;
      if (data?.fieldErrors && typeof data.fieldErrors === 'object') {
        setServerFieldErrors(data.fieldErrors);
      }
      setApiError(data?.message || 'Unable to publish resource offer.');
    } finally {
      setSubmitting(false);
    }
  };

  if (checkingOrg) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Checking organization verification...</span>
        </div>
      </div>
    );
  }

  const isVerified = org?.verificationStatus === VERIFICATION_STATUSES.VERIFIED;

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <div className="d-flex justify-content-between align-items-center mb-3">
              <h1 className="h4 mb-0">Publish Resource Offer</h1>
              <Link to="/partner/offers" className="btn btn-outline-secondary btn-sm">
                Back to My Offers
              </Link>
            </div>

            {!isVerified ? (
              <div className="alert alert-warning mb-0" role="alert">
                <h2 className="h6 mb-2">Organization Verification Required</h2>
                <p className="mb-3">
                  {org
                    ? `Your organization "${org.name}" currently has status ${org.verificationStatus}. Only VERIFIED partner organizations can publish resource offers.`
                    : 'You must register and verify your partner organization before publishing resource offers.'}
                </p>
                <Link to="/partner/organization" className="btn btn-primary btn-sm">
                  Go to My Organization
                </Link>
              </div>
            ) : (
              <>
                {apiError && (
                  <div className="alert alert-danger" role="alert">
                    {apiError}
                  </div>
                )}

                <OfferForm
                  submitLabel="Publish Resource Offer"
                  submitting={submitting}
                  serverFieldErrors={serverFieldErrors}
                  onSubmit={handleSubmit}
                  onCancel={() => navigate('/partner/offers')}
                />
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
