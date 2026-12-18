import React, { useEffect, useState } from 'react';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import { requestApi } from '../api/requestApi';
import { extractApiError } from '../api/axiosConfig';
import { formatDateTime } from '../utils/constants';

export default function MyDonationsProofs() {
  const [donations, setDonations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [proofPreview, setProofPreview] = useState(null);
  const [loadingProof, setLoadingProof] = useState(false);

  const loadDonations = async () => {
    setLoading(true);
    setError('');
    try {
      const list = await requestApi.getMyDonations();
      setDonations(list);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load donation history').message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDonations();
  }, []);

  const openProofModal = async (donation) => {
    setLoadingProof(true);
    setError('');
    try {
      const imageUrl = await requestApi.fetchProofImageUrl(donation.id);
      setProofPreview({ donation, imageUrl });
    } catch (err) {
      setError(extractApiError(err, 'Could not load distribution proof image').message);
    } finally {
      setLoadingProof(false);
    }
  };

  const closeProofModal = () => {
    if (proofPreview?.imageUrl) {
      URL.revokeObjectURL(proofPreview.imageUrl);
    }
    setProofPreview(null);
  };

  return (
    <PartnerLayout>
      <div className="page-header">
        <div>
          <h1 className="page-title">My Donations & Distribution Proofs</h1>
          <p className="page-subtitle">
            Track your organization's donations, volunteer pickup assignments, and Field Coordinator proof-of-distribution photos.
          </p>
        </div>
        <button type="button" className="btn btn-outline" onClick={loadDonations}>Refresh</button>
      </div>

      {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      <div className="card">
        {loading ? (
          <LoadingSpinner label="Loading donations..." />
        ) : donations.length === 0 ? (
          <p style={{ color: '#767E79', margin: 0 }}>
            You have not donated to any disaster requests yet. Visit <strong>Disaster Requests & Donate</strong> to respond to active needs.
          </p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Place & Request</th>
                  <th>Category</th>
                  <th>Donated Qty</th>
                  <th>Assigned Volunteer</th>
                  <th>Status</th>
                  <th>Proof of Distribution</th>
                </tr>
              </thead>
              <tbody>
                {donations.map((d) => (
                  <tr key={d.id}>
                    <td className="mono">#{d.id}</td>
                    <td>
                      <div style={{ fontWeight: 600 }}>{d.requestPlace}</div>
                      <div style={{ fontSize: '0.78rem', color: '#767E79' }}>{d.requestTitle}</div>
                    </td>
                    <td>{d.category}</td>
                    <td className="mono"><strong>{d.donatedQuantity} {d.unit}</strong></td>
                    <td>{d.volunteerName || <span style={{ color: '#767E79' }}>Awaiting volunteer</span>}</td>
                    <td><StatusBadge status={d.status} /></td>
                    <td>
                      {d.hasProofImage ? (
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          disabled={loadingProof}
                          onClick={() => openProofModal(d)}
                        >
                          View Proof Photo
                        </button>
                      ) : (
                        <span style={{ fontSize: '0.8rem', color: '#767E79' }}>Pending distribution</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {proofPreview && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-box" style={{ maxWidth: 640 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
              <h3 style={{ margin: 0 }}>Proof of Distribution — {proofPreview.donation.requestPlace}</h3>
              <button type="button" className="btn btn-outline btn-sm" onClick={closeProofModal}>Close</button>
            </div>
            <div style={{ marginBottom: '0.85rem', border: '1px solid #DFDBD0', borderRadius: 6, overflow: 'hidden', background: '#F4F1EA' }}>
              <img
                src={proofPreview.imageUrl}
                alt="Proof of distribution"
                style={{ display: 'block', width: '100%', maxHeight: 400, objectFit: 'contain' }}
              />
            </div>
            <div style={{ fontSize: '0.86rem', color: '#525B56', display: 'grid', gap: '0.3rem' }}>
              <div><strong>Delivered Quantity:</strong> <span className="mono">{proofPreview.donation.donatedQuantity} {proofPreview.donation.unit}</span></div>
              <div><strong>Volunteer:</strong> {proofPreview.donation.volunteerName || '—'}</div>
              <div><strong>Coordinator Notes:</strong> {proofPreview.donation.proofNotes || '—'}</div>
              <div><strong>Uploaded By:</strong> {proofPreview.donation.proofUploadedBy} on {formatDateTime(proofPreview.donation.proofUploadedAt)}</div>
            </div>
          </div>
        </div>
      )}
    </PartnerLayout>
  );
}
