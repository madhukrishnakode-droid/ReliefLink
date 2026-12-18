import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { getMyOfferById, updateOffer } from '../../../api/offerApi';
import OfferForm from '../../../components/OfferForm';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import { OFFER_STATUSES } from '../../../utils/constants';

export default function PartnerOfferEdit() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [offer, setOffer] = useState(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [apiError, setApiError] = useState('');
  const [serverFieldErrors, setServerFieldErrors] = useState({});

  const loadOffer = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getMyOfferById(id);
      setOffer(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load resource offer.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadOffer();
  }, [loadOffer]);

  const handleSubmit = async (payload) => {
    if (submitting) {
      return;
    }

    setSubmitting(true);
    setApiError('');
    setServerFieldErrors({});

    try {
      await updateOffer(id, payload);
      navigate(`/partner/offers/${id}`, {
        replace: true,
        state: { message: 'Resource offer updated successfully.' }
      });
    } catch (error) {
      const data = error?.response?.data;
      if (data?.fieldErrors && typeof data.fieldErrors === 'object') {
        setServerFieldErrors(data.fieldErrors);
      }
      setApiError(data?.message || 'Unable to update resource offer.');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading resource offer...</span>
        </div>
      </div>
    );
  }

  if (!offer) {
    return (
      <div className="row justify-content-center">
        <div className="col-lg-8">
          <div className="alert alert-danger" role="alert">
            {apiError || 'Resource offer not found.'}
          </div>
          <Link to="/partner/offers" className="btn btn-secondary btn-sm">
            Back to My Offers
          </Link>
        </div>
      </div>
    );
  }

  const isLocked = [
    OFFER_STATUSES.EXPIRED,
    OFFER_STATUSES.WITHDRAWN,
    OFFER_STATUSES.EXHAUSTED
  ].includes(offer.status);

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
              <div>
                <h1 className="h4 mb-1">Edit Offer #{offer.id}</h1>
                <OfferStatusBadge status={offer.status} availableFrom={offer.availableFrom} />
              </div>
              <Link to={`/partner/offers/${offer.id}`} className="btn btn-outline-secondary btn-sm">
                Back to Details
              </Link>
            </div>

            {apiError && (
              <div className="alert alert-danger" role="alert">
                {apiError}
              </div>
            )}

            {isLocked ? (
              <div className="alert alert-secondary mb-0">
                Offers in status <strong>{offer.status}</strong> cannot be edited. Publish a new
                offer when resources become available.
              </div>
            ) : (
              <OfferForm
                initialValues={offer}
                submitLabel="Save Offer Changes"
                submitting={submitting}
                serverFieldErrors={serverFieldErrors}
                onSubmit={handleSubmit}
                onCancel={() => navigate(`/partner/offers/${offer.id}`)}
              />
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
