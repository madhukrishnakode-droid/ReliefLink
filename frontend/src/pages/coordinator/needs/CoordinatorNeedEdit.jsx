import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { getNeedById, updateNeed } from '../../../api/needApi';
import { NeedStatusBadge } from '../../../components/NeedBadges';
import NeedForm from '../../../components/NeedForm';
import { NEED_STATUSES } from '../../../utils/constants';

export default function CoordinatorNeedEdit() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [need, setNeed] = useState(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [apiError, setApiError] = useState('');
  const [serverFieldErrors, setServerFieldErrors] = useState({});

  const loadNeed = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getNeedById(id);
      setNeed(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load community need.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadNeed();
  }, [loadNeed]);

  const handleSubmit = async (payload) => {
    if (submitting) {
      return;
    }

    setSubmitting(true);
    setApiError('');
    setServerFieldErrors({});

    try {
      await updateNeed(id, payload);
      navigate(`/coordinator/needs/${id}`, {
        replace: true,
        state: { message: 'Community need updated successfully.' }
      });
    } catch (error) {
      const data = error?.response?.data;
      if (data?.fieldErrors && typeof data.fieldErrors === 'object') {
        setServerFieldErrors(data.fieldErrors);
      }
      setApiError(data?.message || 'Unable to update community need.');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading community need...</span>
        </div>
      </div>
    );
  }

  if (!need) {
    return (
      <div className="row justify-content-center">
        <div className="col-lg-8">
          <div className="alert alert-danger" role="alert">
            {apiError || 'Community need not found.'}
          </div>
          <Link to="/coordinator/needs" className="btn btn-secondary btn-sm">
            Back to Community Needs
          </Link>
        </div>
      </div>
    );
  }

  const isReadOnlyStatus = ![
    NEED_STATUSES.PENDING,
    NEED_STATUSES.OPEN,
    NEED_STATUSES.PARTIALLY_FULFILLED
  ].includes(need.status);

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
              <div>
                <h1 className="h4 mb-1">Edit Need #{need.id}</h1>
                <NeedStatusBadge status={need.status} />
              </div>
              <Link to={`/coordinator/needs/${need.id}`} className="btn btn-outline-secondary btn-sm">
                Back to Details
              </Link>
            </div>

            {apiError && (
              <div className="alert alert-danger" role="alert">
                {apiError}
              </div>
            )}

            {isReadOnlyStatus ? (
              <div className="alert alert-secondary mb-0">
                Needs in status <strong>{need.status}</strong> cannot be edited.
              </div>
            ) : (
              <NeedForm
                initialValues={need}
                currentStatus={need.status}
                submitLabel="Save Need Changes"
                submitting={submitting}
                serverFieldErrors={serverFieldErrors}
                onSubmit={handleSubmit}
                onCancel={() => navigate(`/coordinator/needs/${need.id}`)}
              />
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
