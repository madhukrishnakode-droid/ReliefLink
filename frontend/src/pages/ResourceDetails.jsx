import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import ConfirmDialog from '../components/ConfirmDialog';
import { offerApi } from '../api/offerApi';
import { extractApiError } from '../api/axiosConfig';
import { formatDateTime } from '../utils/constants';

export default function ResourceDetails() {
  const { id } = useParams();
  const [offer, setOffer] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [newQty, setNewQty] = useState('');
  const [updatingQty, setUpdatingQty] = useState(false);
  const [confirmCancel, setConfirmCancel] = useState(false);
  const [cancelling, setCancelling] = useState(false);

  const loadOffer = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await offerApi.getOfferById(id);
      setOffer(data);
      setNewQty(String(data.quantity));
    } catch (err) {
      setError(extractApiError(err, 'Failed to load resource details').message);
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadOffer();
  }, [loadOffer]);

  const handleUpdateQty = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setUpdatingQty(true);
    try {
      const updated = await offerApi.updateQuantity(id, Number(newQty));
      setOffer(updated);
      setNotice('Quantity updated successfully.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to update quantity').message);
    } finally {
      setUpdatingQty(false);
    }
  };

  const handleCancelOffer = async () => {
    setCancelling(true);
    setError('');
    try {
      const updated = await offerApi.cancelOffer(id);
      setOffer(updated);
      setNotice('Resource offer cancelled.');
      setConfirmCancel(false);
    } catch (err) {
      setError(extractApiError(err, 'Unable to cancel offer').message);
      setConfirmCancel(false);
    } finally {
      setCancelling(false);
    }
  };

  if (loading) {
    return <PartnerLayout><LoadingSpinner label="Loading resource details..." /></PartnerLayout>;
  }

  if (!offer) {
    return (
      <PartnerLayout>
        <div className="alert alert-error">{error || 'Resource not found.'}</div>
        <Link to="/partner/resources" className="btn btn-outline" style={{ marginTop: '1rem' }}>← Back to My Resources</Link>
      </PartnerLayout>
    );
  }

  const total = Number(offer.quantity || 0);
  const committed = Number(offer.committedQuantity ?? (total - Number(offer.availableQuantity || 0)));
  const utilizationPct = total > 0 ? Math.min(100, Math.round((committed / total) * 100)) : 0;
  const modifiable = offer.status !== 'CANCELLED' && offer.status !== 'EXPIRED';

  return (
    <PartnerLayout>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: '0.75rem' }}>
        <div>
          <Link to="/partner/resources" style={{ fontSize: '0.86rem', color: '#0D9488', fontWeight: 600 }}>← Back to My Resources</Link>
          <h1 style={{ margin: '0.25rem 0 0', fontSize: '1.5rem' }}>
            Resource Offer #{offer.id} {offer.title ? `· ${offer.title}` : ''}
          </h1>
        </div>
        <StatusBadge status={offer.status} />
      </div>

      {notice && <div className="alert alert-success" style={{ marginBottom: '1rem' }}>{notice}</div>}
      {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      <div className="grid grid-2" style={{ marginBottom: '1.25rem' }}>
        <div className="card">
          <h3 style={{ marginTop: 0 }}>Offer Summary</h3>
          <div style={{ display: 'grid', gap: '0.6rem', fontSize: '0.92rem' }}>
            <div><strong>Organization:</strong> {offer.partnerName}</div>
            <div><strong>Category:</strong> {offer.category}</div>
            <div><strong>Description:</strong> {offer.description || '—'}</div>
            <div><strong>Availability Area:</strong> {offer.area}</div>
            <div><strong>Available From:</strong> {formatDateTime(offer.availableFrom)}</div>
            <div><strong>Available Until:</strong> {formatDateTime(offer.availableUntil)}</div>
            <div><strong>Created At:</strong> {formatDateTime(offer.createdAt)}</div>
            <div><strong>Last Updated:</strong> {formatDateTime(offer.updatedAt)}</div>
          </div>
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0 }}>Stock & Allocation Utilization</h3>
          <div className="grid grid-3" style={{ marginBottom: '1rem' }}>
            <div>
              <div style={{ fontSize: '0.78rem', color: '#64748B' }}>Total Quantity</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700 }}>{offer.quantity} {offer.unit}</div>
            </div>
            <div>
              <div style={{ fontSize: '0.78rem', color: '#64748B' }}>Available</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#16A34A' }}>{offer.availableQuantity} {offer.unit}</div>
            </div>
            <div>
              <div style={{ fontSize: '0.78rem', color: '#64748B' }}>Committed</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#0284C7' }}>{committed} {offer.unit}</div>
            </div>
          </div>

          {total > 0 && (
            <div style={{ marginBottom: '1.25rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.82rem', marginBottom: '0.35rem' }}>
                <span>Allocated Utilization</span>
                <strong>{utilizationPct}%</strong>
              </div>
              <div style={{ height: 10, backgroundColor: '#E2E8F0', borderRadius: 999, overflow: 'hidden' }}>
                <div style={{ width: `${utilizationPct}%`, height: '100%', backgroundColor: '#0D9488' }} />
              </div>
            </div>
          )}

          {modifiable ? (
            <>
              <form onSubmit={handleUpdateQty} style={{ display: 'flex', gap: '0.6rem', alignItems: 'flex-end', flexWrap: 'wrap', marginBottom: '1rem' }}>
                <div className="form-group" style={{ flex: 1, minWidth: 160, marginBottom: 0 }}>
                  <label className="form-label">Update Total Quantity ({offer.unit})</label>
                  <input type="number" step="0.01" min="0.01" className="form-control" value={newQty} onChange={(e) => setNewQty(e.target.value)} required />
                </div>
                <button type="submit" className="btn btn-primary" disabled={updatingQty}>
                  {updatingQty ? 'Saving...' : 'Update Quantity'}
                </button>
              </form>

              <button
                type="button"
                className="btn btn-danger"
                disabled={committed > 0}
                onClick={() => setConfirmCancel(true)}
              >
                {committed > 0 ? 'Cannot Cancel (Resources Committed)' : 'Cancel Resource Offer'}
              </button>
            </>
          ) : (
            <div className="alert alert-info">
              This offer is <strong>{offer.status}</strong> and can no longer be modified.
            </div>
          )}
        </div>
      </div>

      <ConfirmDialog
        open={confirmCancel}
        title="Cancel Resource Offer"
        message={`Cancel offer #${offer.id}? Cancelled offers cannot be re-activated.`}
        confirmLabel="Cancel Offer"
        loading={cancelling}
        onConfirm={handleCancelOffer}
        onCancel={() => setConfirmCancel(false)}
      />
    </PartnerLayout>
  );
}
