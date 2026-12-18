import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { PlusCircle, RefreshCw, Search, Eye, Edit3, XCircle } from 'lucide-react';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import ConfirmDialog from '../components/ConfirmDialog';
import { offerApi } from '../api/offerApi';
import { partnerApi } from '../api/partnerApi';
import { extractApiError } from '../api/axiosConfig';
import { OFFER_STATUSES, RESOURCE_CATEGORIES, formatDateTime } from '../utils/constants';

export default function MyResources() {
  const [offersPage, setOffersPage] = useState(null);
  const [verificationStatus, setVerificationStatus] = useState('PENDING');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [filters, setFilters] = useState({
    keyword: '',
    category: '',
    status: '',
    area: '',
    sortBy: 'createdAt',
    sortDir: 'desc',
    page: 0,
    size: 10
  });

  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelLoading, setCancelLoading] = useState(false);

  const [qtyTarget, setQtyTarget] = useState(null);
  const [newQuantity, setNewQuantity] = useState('');
  const [qtyLoading, setQtyLoading] = useState(false);
  const [qtyError, setQtyError] = useState('');

  const fetchOffers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = {
        page: filters.page,
        size: filters.size,
        sortBy: filters.sortBy,
        sortDir: filters.sortDir
      };
      if (filters.keyword.trim()) params.keyword = filters.keyword.trim();
      if (filters.category) params.category = filters.category;
      if (filters.status) params.status = filters.status;
      if (filters.area.trim()) params.area = filters.area.trim();

      const [pageData, profile] = await Promise.all([
        offerApi.getMyOffers(params),
        partnerApi.getMyVerification()
      ]);
      setOffersPage(pageData);
      setVerificationStatus(profile.verificationStatus);
    } catch (err) {
      setError(extractApiError(err, 'Failed to fetch resource offers').message);
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    fetchOffers();
  }, [fetchOffers]);

  const handleFilterChange = (field, value) => {
    setFilters((prev) => ({ ...prev, [field]: value, page: 0 }));
  };

  const handleCancelConfirm = async () => {
    if (!cancelTarget) return;
    setCancelLoading(true);
    setError('');
    try {
      await offerApi.cancelOffer(cancelTarget.id);
      setNotice(`Offer #${cancelTarget.id} cancelled successfully.`);
      setCancelTarget(null);
      fetchOffers();
    } catch (err) {
      setError(extractApiError(err, 'Failed to cancel offer').message);
      setCancelTarget(null);
    } finally {
      setCancelLoading(false);
    }
  };

  const handleQuantitySubmit = async (e) => {
    e.preventDefault();
    if (!qtyTarget) return;
    setQtyError('');
    setQtyLoading(true);
    try {
      await offerApi.updateQuantity(qtyTarget.id, Number(newQuantity));
      setNotice(`Offer #${qtyTarget.id} quantity updated to ${newQuantity} ${qtyTarget.unit}.`);
      setQtyTarget(null);
      fetchOffers();
    } catch (err) {
      setQtyError(extractApiError(err, 'Failed to update quantity').message);
    } finally {
      setQtyLoading(false);
    }
  };

  const isModifiable = (offer) =>
    offer.status !== 'CANCELLED' && offer.status !== 'EXPIRED';

  return (
    <PartnerLayout>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem', marginBottom: '1.25rem' }}>
        <div>
          <h1 style={{ margin: 0, fontSize: '1.5rem' }}>My Resource Offers</h1>
          <p style={{ margin: '0.25rem 0 0', color: '#64748B', fontSize: '0.9rem' }}>
            Search, filter, update quantities, and manage your published humanitarian supplies.
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.6rem' }}>
          <button type="button" className="btn btn-outline" onClick={fetchOffers}>
            <RefreshCw size={16} /> Refresh
          </button>
          {verificationStatus === 'VERIFIED' && (
            <Link to="/partner/resources/new" className="btn btn-primary">
              <PlusCircle size={16} /> Add Resource
            </Link>
          )}
        </div>
      </div>

      {notice && <div className="alert alert-success" style={{ marginBottom: '1rem' }}>{notice}</div>}
      {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      <div className="card" style={{ marginBottom: '1.25rem' }}>
        <div className="grid" style={{ gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))' }}>
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Search</label>
            <div style={{ position: 'relative' }}>
              <Search size={15} color="#64748B" style={{ position: 'absolute', left: 10, top: 12 }} />
              <input
                className="form-control"
                style={{ paddingLeft: '2rem' }}
                placeholder="Keyword, title, unit..."
                value={filters.keyword}
                onChange={(e) => handleFilterChange('keyword', e.target.value)}
              />
            </div>
          </div>

          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Category</label>
            <select className="form-control" value={filters.category} onChange={(e) => handleFilterChange('category', e.target.value)}>
              <option value="">All Categories</option>
              {RESOURCE_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
            </select>
          </div>

          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Status</label>
            <select className="form-control" value={filters.status} onChange={(e) => handleFilterChange('status', e.target.value)}>
              <option value="">All Statuses</option>
              {OFFER_STATUSES.map((s) => <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>)}
            </select>
          </div>

          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Area</label>
            <input
              className="form-control"
              placeholder="Filter by area"
              value={filters.area}
              onChange={(e) => handleFilterChange('area', e.target.value)}
            />
          </div>

          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Sort By</label>
            <select
              className="form-control"
              value={`${filters.sortBy}:${filters.sortDir}`}
              onChange={(e) => {
                const [sortBy, sortDir] = e.target.value.split(':');
                setFilters((prev) => ({ ...prev, sortBy, sortDir, page: 0 }));
              }}
            >
              <option value="createdAt:desc">Newest First</option>
              <option value="createdAt:asc">Oldest First</option>
              <option value="quantity:desc">Highest Quantity</option>
              <option value="quantity:asc">Lowest Quantity</option>
              <option value="availableUntil:asc">Expiring Soonest</option>
              <option value="availableUntil:desc">Expiring Latest</option>
            </select>
          </div>
        </div>
      </div>

      <div className="card">
        {loading ? (
          <LoadingSpinner label="Loading resources..." />
        ) : !offersPage?.content?.length ? (
          <div style={{ textAlign: 'center', padding: '2rem', color: '#64748B' }}>
            <p style={{ marginBottom: '0.75rem' }}>No resource offers match your filters.</p>
            {verificationStatus === 'VERIFIED' && (
              <Link to="/partner/resources/new" className="btn btn-primary btn-sm">
                Publish Your First Resource
              </Link>
            )}
          </div>
        ) : (
          <>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Category</th>
                    <th>Title</th>
                    <th>Total Qty</th>
                    <th>Available Qty</th>
                    <th>Unit</th>
                    <th>Area</th>
                    <th>Available Until</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {offersPage.content.map((offer) => (
                    <tr key={offer.id}>
                      <td>#{offer.id}</td>
                      <td>{offer.category}</td>
                      <td>{offer.title || '—'}</td>
                      <td>{offer.quantity}</td>
                      <td>{offer.availableQuantity}</td>
                      <td>{offer.unit}</td>
                      <td>{offer.area}</td>
                      <td>{formatDateTime(offer.availableUntil)}</td>
                      <td><StatusBadge status={offer.status} /></td>
                      <td>
                        <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                          <Link to={`/partner/resources/${offer.id}`} className="btn btn-outline btn-sm" title="View Details">
                            <Eye size={14} /> View
                          </Link>
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            disabled={!isModifiable(offer)}
                            onClick={() => {
                              setQtyTarget(offer);
                              setNewQuantity(String(offer.quantity));
                              setQtyError('');
                            }}
                          >
                            <Edit3 size={14} /> Qty
                          </button>
                          <button
                            type="button"
                            className="btn btn-danger btn-sm"
                            disabled={!isModifiable(offer) || Number(offer.committedQuantity || 0) > 0}
                            onClick={() => setCancelTarget(offer)}
                            title={Number(offer.committedQuantity || 0) > 0 ? 'Committed offers cannot be cancelled' : 'Cancel Offer'}
                          >
                            <XCircle size={14} /> Cancel
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '1rem', flexWrap: 'wrap', gap: '0.75rem' }}>
              <span style={{ fontSize: '0.85rem', color: '#64748B' }}>
                Showing page {offersPage.page + 1} of {Math.max(1, offersPage.totalPages)} ({offersPage.totalElements} total offers)
              </span>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  disabled={offersPage.first}
                  onClick={() => setFilters((p) => ({ ...p, page: p.page - 1 }))}
                >
                  Previous
                </button>
                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  disabled={offersPage.last}
                  onClick={() => setFilters((p) => ({ ...p, page: p.page + 1 }))}
                >
                  Next
                </button>
              </div>
            </div>
          </>
        )}
      </div>

      <ConfirmDialog
        open={Boolean(cancelTarget)}
        title="Cancel Resource Offer"
        message={`Are you sure you want to cancel offer #${cancelTarget?.id} (${cancelTarget?.category})? Cancelled offers are retained for audit history and cannot be reactivated.`}
        confirmLabel="Yes, Cancel Offer"
        loading={cancelLoading}
        onConfirm={handleCancelConfirm}
        onCancel={() => setCancelTarget(null)}
      />

      {qtyTarget && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-box">
            <h3 style={{ marginTop: 0 }}>Update Total Quantity (Offer #{qtyTarget.id})</h3>
            <p style={{ fontSize: '0.88rem', color: '#475569' }}>
              Committed quantity: <strong>{qtyTarget.committedQuantity ?? 0} {qtyTarget.unit}</strong>. New total quantity cannot be below committed quantity.
            </p>
            {qtyError && <div className="alert alert-error" style={{ marginBottom: '0.9rem' }}>{qtyError}</div>}
            <form onSubmit={handleQuantitySubmit}>
              <div className="form-group">
                <label className="form-label">New Total Quantity ({qtyTarget.unit})</label>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  className="form-control"
                  value={newQuantity}
                  onChange={(e) => setNewQuantity(e.target.value)}
                  required
                />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setQtyTarget(null)}>Cancel</button>
                <button type="submit" className="btn btn-primary" disabled={qtyLoading}>
                  {qtyLoading ? 'Updating...' : 'Update Quantity'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </PartnerLayout>
  );
}
