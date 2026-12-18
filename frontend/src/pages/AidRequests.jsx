import React, { useCallback, useEffect, useState } from 'react';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import { requestApi } from '../api/requestApi';
import { offerApi } from '../api/offerApi';
import { partnerApi } from '../api/partnerApi';
import { extractApiError } from '../api/axiosConfig';
import { RESOURCE_CATEGORIES, formatDateTime } from '../utils/constants';

export default function AidRequests() {
  const [requests, setRequests] = useState([]);
  const [myOffers, setMyOffers] = useState([]);
  const [verificationStatus, setVerificationStatus] = useState('PENDING');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [placeFilter, setPlaceFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [donateTarget, setDonateTarget] = useState(null);
  const [selectedOfferId, setSelectedOfferId] = useState('');
  const [donateQty, setDonateQty] = useState('');
  const [donateNotes, setDonateNotes] = useState('');
  const [donateError, setDonateError] = useState('');
  const [donating, setDonating] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = {};
      if (categoryFilter) params.category = categoryFilter;
      if (placeFilter.trim()) params.place = placeFilter.trim();

      const [reqs, offersPage, verif] = await Promise.all([
        requestApi.getOpenRequests(params),
        offerApi.getMyOffers({ page: 0, size: 50 }),
        partnerApi.getMyVerification()
      ]);
      setRequests(reqs);
      setMyOffers(offersPage.content || []);
      setVerificationStatus(verif.verificationStatus);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load disaster resource requests').message);
    } finally {
      setLoading(false);
    }
  }, [categoryFilter, placeFilter]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openDonateModal = (req) => {
    setDonateTarget(req);
    setSelectedOfferId('');
    setDonateQty(String(req.remainingQuantity));
    setDonateNotes('');
    setDonateError('');
  };

  const compatibleOffers = donateTarget
    ? myOffers.filter(
        (o) =>
          o.category === donateTarget.category &&
          o.unit.toLowerCase() === donateTarget.unit.toLowerCase() &&
          (o.status === 'AVAILABLE' || o.status === 'PARTIALLY_ALLOCATED') &&
          Number(o.availableQuantity) > 0
      )
    : [];

  const handleDonateSubmit = async (e) => {
    e.preventDefault();
    if (!donateTarget) return;
    setDonateError('');
    setDonating(true);
    try {
      await requestApi.donateToRequest(donateTarget.id, {
        offerId: selectedOfferId ? Number(selectedOfferId) : null,
        quantity: Number(donateQty),
        notes: donateNotes
      });
      setNotice(
        `Donated ${donateQty} ${donateTarget.unit} to ${donateTarget.place}. Remaining need updated automatically.`
      );
      setDonateTarget(null);
      loadData();
    } catch (err) {
      setDonateError(extractApiError(err, 'Donation failed').message);
    } finally {
      setDonating(false);
    }
  };

  return (
    <PartnerLayout>
      <div className="page-header">
        <div>
          <h1 className="page-title">Disaster Resource Requests</h1>
          <p className="page-subtitle">
            View active field needs raised by Field Coordinators, choose a place in need, and donate resources. Remaining quantities update automatically.
          </p>
        </div>
        <button type="button" className="btn btn-outline" onClick={loadData}>Refresh</button>
      </div>

      {verificationStatus !== 'VERIFIED' && (
        <div className="alert alert-warning" style={{ marginBottom: '1rem' }}>
          <div>
            Your organization status is <strong>{verificationStatus}</strong>. You can browse open disaster needs, but only verified organizations can donate resources.
          </div>
        </div>
      )}

      {notice && <div className="alert alert-success" style={{ marginBottom: '1rem' }}>{notice}</div>}
      {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      <div className="card" style={{ marginBottom: '1.2rem' }}>
        <div className="grid grid-2">
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Filter by Place / Disaster Area</label>
            <input
              className="form-control"
              placeholder="e.g. Wayanad, Camp 2, Kochi..."
              value={placeFilter}
              onChange={(e) => setPlaceFilter(e.target.value)}
            />
          </div>
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Category</label>
            <select className="form-control" value={categoryFilter} onChange={(e) => setCategoryFilter(e.target.value)}>
              <option value="">All Categories</option>
              {RESOURCE_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
            </select>
          </div>
        </div>
      </div>

      <div className="card">
        {loading ? (
          <LoadingSpinner label="Loading field requests..." />
        ) : requests.length === 0 ? (
          <p style={{ color: '#767E79', margin: 0 }}>No active disaster resource requests match your filters.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Place / Location</th>
                  <th>Need</th>
                  <th>Category</th>
                  <th>Urgency</th>
                  <th>Remaining / Required</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {requests.map((req) => (
                  <tr key={req.id}>
                    <td>
                      <div style={{ fontWeight: 600 }}>{req.place}</div>
                      <div style={{ fontSize: '0.78rem', color: '#767E79' }}>
                        {req.disasterType || 'Relief Request'} · By {req.createdByName || req.createdByEmail}
                      </div>
                    </td>
                    <td>
                      <div style={{ fontWeight: 600 }}>{req.title}</div>
                      {req.description && <div style={{ fontSize: '0.78rem', color: '#525B56' }}>{req.description}</div>}
                      {req.neededBy && <div style={{ fontSize: '0.75rem', color: '#767E79' }}>Needed by: {formatDateTime(req.neededBy)}</div>}
                    </td>
                    <td>{req.category}</td>
                    <td><span className="badge badge-warning">{req.urgency}</span></td>
                    <td className="mono">
                      <strong>{req.remainingQuantity}</strong> / {req.requiredQuantity} {req.unit}
                    </td>
                    <td><StatusBadge status={req.status} /></td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-primary btn-sm"
                        disabled={verificationStatus !== 'VERIFIED'}
                        onClick={() => openDonateModal(req)}
                      >
                        Donate Resources
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {donateTarget && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-box">
            <h3 style={{ marginTop: 0, marginBottom: '0.4rem' }}>Donate to {donateTarget.place}</h3>
            <p style={{ marginTop: 0, fontSize: '0.86rem', color: '#525B56' }}>
              Request: <strong>{donateTarget.title}</strong> ({donateTarget.category}). Remaining needed:{' '}
              <strong className="mono">{donateTarget.remainingQuantity} {donateTarget.unit}</strong>.
            </p>

            {donateError && <div className="alert alert-error" style={{ marginBottom: '0.9rem' }}>{donateError}</div>}

            <form onSubmit={handleDonateSubmit}>
              <div className="form-group">
                <label className="form-label">Deduct From Your Existing Offer (Optional)</label>
                <select
                  className="form-control"
                  value={selectedOfferId}
                  onChange={(e) => {
                    const id = e.target.value;
                    setSelectedOfferId(id);
                    const matched = compatibleOffers.find((o) => String(o.id) === id);
                    if (matched) {
                      const maxVal = Math.min(Number(matched.availableQuantity), Number(donateTarget.remainingQuantity));
                      setDonateQty(String(maxVal));
                    }
                  }}
                >
                  <option value="">Direct NGO pledge (no offer stock deduction)</option>
                  {compatibleOffers.map((o) => (
                    <option key={o.id} value={o.id}>
                      Offer #{o.id}: {o.title || o.category} — {o.availableQuantity} {o.unit} available ({o.area})
                    </option>
                  ))}
                </select>
                <span className="form-hint">
                  If you select an offer, both the offer's available stock and the place's remaining need will reduce automatically.
                </span>
              </div>

              <div className="form-group">
                <label className="form-label">Quantity to Donate ({donateTarget.unit}) *</label>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  max={donateTarget.remainingQuantity}
                  className="form-control"
                  value={donateQty}
                  onChange={(e) => setDonateQty(e.target.value)}
                  required
                />
              </div>

              <div className="form-group">
                <label className="form-label">Pickup / Handover Notes (Optional)</label>
                <textarea
                  rows="2"
                  className="form-control"
                  value={donateNotes}
                  onChange={(e) => setDonateNotes(e.target.value)}
                  placeholder="Warehouse address, contact timings for volunteer pickup..."
                />
              </div>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setDonateTarget(null)}>Cancel</button>
                <button type="submit" className="btn btn-primary" disabled={donating}>
                  {donating ? 'Confirming Donation...' : 'Confirm Donation'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </PartnerLayout>
  );
}
