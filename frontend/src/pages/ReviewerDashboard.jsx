import React, { useCallback, useEffect, useState } from 'react';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import { partnerApi } from '../api/partnerApi';
import { extractApiError } from '../api/axiosConfig';
import { formatDateTime } from '../utils/constants';

export default function ReviewerDashboard() {
  const [partners, setPartners] = useState([]);
  const [selected, setSelected] = useState(null);
  const [statusFilter, setStatusFilter] = useState('PENDING');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState(false);
  const [rejectionReason, setRejectionReason] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadPartners = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = {};
      if (statusFilter) params.status = statusFilter;
      if (search.trim()) params.search = search.trim();
      const list = await partnerApi.listPartners(params);
      setPartners(list);
      setSelected((prev) => {
        if (prev) {
          return list.find((p) => p.id === prev.id) || list[0] || null;
        }
        return list[0] || null;
      });
    } catch (err) {
      setError(extractApiError(err, 'Failed to load partner organizations').message);
    } finally {
      setLoading(false);
    }
  }, [statusFilter, search]);

  useEffect(() => {
    loadPartners();
  }, [loadPartners]);

  const handleDecision = async (targetStatus) => {
    if (!selected) return;
    setError('');
    setNotice('');
    if (targetStatus === 'REJECTED' && !rejectionReason.trim()) {
      setError('Please enter a rejection reason before rejecting.');
      return;
    }

    setActionLoading(true);
    try {
      const updated = await partnerApi.verifyPartner(selected.id, {
        verificationStatus: targetStatus,
        reason: targetStatus === 'REJECTED' ? rejectionReason.trim() : 'Certificate and organization verified'
      });
      setSelected(updated);
      setRejectionReason('');
      setNotice(`Organization '${updated.name}' marked as ${updated.verificationStatus}.`);
      loadPartners();
    } catch (err) {
      setError(extractApiError(err, 'Verification action failed').message);
    } finally {
      setActionLoading(false);
    }
  };

  const handleViewCertificate = async (partnerId) => {
    try {
      const { url } = await partnerApi.fetchPartnerCertificateBlob(partnerId);
      window.open(url, '_blank', 'noopener,noreferrer');
    } catch (err) {
      setError(extractApiError(err, 'Could not open uploaded certificate').message);
    }
  };

  return (
    <PartnerLayout>
      <div className="page-header">
        <div>
          <h1 className="page-title">Partner Verification Queue</h1>
          <p className="page-subtitle">
            Inspect NGO certificate credentials, open uploaded certificates, and approve or reject organizations.
          </p>
        </div>
        <button type="button" className="btn btn-outline" onClick={loadPartners}>Refresh</button>
      </div>

      {notice && <div className="alert alert-success" style={{ marginBottom: '1rem' }}>{notice}</div>}
      {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      <div className="card" style={{ marginBottom: '1.2rem' }}>
        <div className="grid grid-2">
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Search Organizations</label>
            <input
              className="form-control"
              placeholder="Search by name, service area, or email..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>

          <div className="form-group" style={{ marginBottom: 0 }}>
            <label className="form-label">Verification Status</label>
            <select className="form-control" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
              <option value="PENDING">Pending Review</option>
              <option value="VERIFIED">Verified</option>
              <option value="REJECTED">Rejected</option>
              <option value="">All Organizations</option>
            </select>
          </div>
        </div>
      </div>

      <div className="grid grid-2">
        <div className="card">
          <h3 style={{ marginTop: 0, fontSize: '1rem' }}>Organizations ({partners.length})</h3>
          {loading ? (
            <LoadingSpinner label="Loading organizations..." />
          ) : partners.length === 0 ? (
            <p style={{ color: '#767E79', fontSize: '0.88rem', margin: 0 }}>No organizations found for this filter.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Organization</th>
                    <th>Service Area</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {partners.map((p) => (
                    <tr
                      key={p.id}
                      onClick={() => {
                        setSelected(p);
                        setRejectionReason('');
                      }}
                      style={{
                        cursor: 'pointer',
                        backgroundColor: selected?.id === p.id ? '#E5EFEA' : undefined
                      }}
                    >
                      <td className="mono">#{p.id}</td>
                      <td>
                        <div style={{ fontWeight: 600 }}>{p.name}</div>
                        <div style={{ fontSize: '0.78rem', color: '#767E79' }}>{p.email}</div>
                      </td>
                      <td>{p.serviceArea}</td>
                      <td><StatusBadge status={p.verificationStatus} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0, fontSize: '1rem' }}>Organization & Certificate Inspector</h3>
          {!selected ? (
            <p style={{ color: '#767E79', fontSize: '0.88rem' }}>Select an organization to inspect details.</p>
          ) : (
            <>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.85rem' }}>
                <strong style={{ fontSize: '1.08rem' }}>{selected.name}</strong>
                <StatusBadge status={selected.verificationStatus} />
              </div>

              <div style={{ display: 'grid', gap: '0.45rem', fontSize: '0.88rem', marginBottom: '1rem' }}>
                <div><strong>Type:</strong> {selected.type}</div>
                <div><strong>Contact Person:</strong> {selected.contactPerson}</div>
                <div><strong>Phone:</strong> <span className="mono">{selected.phone}</span></div>
                <div><strong>Email:</strong> {selected.email}</div>
                <div><strong>Service Area:</strong> {selected.serviceArea}</div>
                <div><strong>NGO Certificate #:</strong> <span className="mono">{selected.certificateNumber || '—'}</span></div>
                <div><strong>Trust / Society Reg #:</strong> <span className="mono">{selected.registrationNumber || '—'}</span></div>
                <div><strong>Uploaded Certificate:</strong>{' '}
                  {selected.hasCertificate ? (
                    <button
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => handleViewCertificate(selected.id)}
                      style={{ marginLeft: '0.35rem' }}
                    >
                      View / Download ({selected.certificateFileName})
                    </button>
                  ) : (
                    'None uploaded'
                  )}
                </div>
                <div><strong>Website:</strong> {selected.website || '—'}</div>
                <div><strong>Description:</strong> {selected.description || '—'}</div>
                <div><strong>Registered:</strong> <span className="mono">{formatDateTime(selected.createdAt)}</span></div>
              </div>

              {selected.verificationStatus === 'PENDING' && (
                <div style={{ borderTop: '1px solid #DFDBD0', paddingTop: '1rem', marginBottom: '1rem' }}>
                  <div className="form-group">
                    <label className="form-label">Rejection Reason (Required if rejecting)</label>
                    <textarea
                      rows="2"
                      className="form-control"
                      value={rejectionReason}
                      onChange={(e) => setRejectionReason(e.target.value)}
                      placeholder="Specify invalid certificate or missing registration details..."
                    />
                  </div>
                  <div style={{ display: 'flex', gap: '0.6rem' }}>
                    <button type="button" className="btn btn-primary" disabled={actionLoading} onClick={() => handleDecision('VERIFIED')}>
                      Approve Organization
                    </button>
                    <button type="button" className="btn btn-danger" disabled={actionLoading} onClick={() => handleDecision('REJECTED')}>
                      Reject
                    </button>
                  </div>
                </div>
              )}

              <div style={{ borderTop: '1px solid #DFDBD0', paddingTop: '0.85rem' }}>
                <strong style={{ fontSize: '0.86rem' }}>Verification History</strong>
                {selected.verificationHistory?.length ? (
                  <ul style={{ paddingLeft: '1.1rem', fontSize: '0.82rem', color: '#525B56' }}>
                    {selected.verificationHistory.map((h) => (
                      <li key={h.id} style={{ marginBottom: '0.3rem' }}>
                        <span className="mono">{formatDateTime(h.reviewedAt)}</span> — <strong>{h.previousStatus} → {h.newStatus}</strong> by {h.reviewedBy}
                        {h.reason ? ` (${h.reason})` : ''}
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p style={{ fontSize: '0.82rem', color: '#767E79', margin: '0.35rem 0 0' }}>No review decisions recorded yet.</p>
                )}
              </div>
            </>
          )}
        </div>
      </div>
    </PartnerLayout>
  );
}
