import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import { partnerApi } from '../api/partnerApi';
import { extractApiError } from '../api/axiosConfig';
import { formatDateTime } from '../utils/constants';

export default function VerificationStatus() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [resubmitting, setResubmitting] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadStatus = () => {
    setLoading(true);
    partnerApi
      .getMyVerification()
      .then((res) => setData(res))
      .catch((err) => setError(extractApiError(err, 'Failed to fetch verification status').message))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    loadStatus();
  }, []);

  const handleResubmit = async () => {
    setError('');
    setNotice('');
    setResubmitting(true);
    try {
      const updated = await partnerApi.resubmitVerification();
      setData(updated);
      setNotice('Organization resubmitted for verification review.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to resubmit').message);
    } finally {
      setResubmitting(false);
    }
  };

  const handleOpenCert = async () => {
    try {
      const { url } = await partnerApi.fetchMyCertificateBlob();
      window.open(url, '_blank', 'noopener,noreferrer');
    } catch (err) {
      setError(extractApiError(err, 'Could not open certificate').message);
    }
  };

  if (loading) {
    return <PartnerLayout><LoadingSpinner label="Loading verification status..." /></PartnerLayout>;
  }

  return (
    <PartnerLayout>
      <div style={{ maxWidth: 860, margin: '0 auto' }}>
        <div className="page-header">
          <div>
            <h1 className="page-title">Verification & Certificate Status</h1>
            <p className="page-subtitle">Review your organization approval status and submitted credentials.</p>
          </div>
          <StatusBadge status={data?.verificationStatus} />
        </div>

        {notice && <div className="alert alert-success" style={{ marginBottom: '1rem' }}>{notice}</div>}
        {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

        <div className="card" style={{ marginBottom: '1.25rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
            <div>
              <div style={{ fontSize: '1.08rem', fontWeight: 700 }}>{data?.name}</div>
              <div style={{ fontSize: '0.84rem', color: '#525B56' }}>
                Certificate #: <span className="mono">{data?.certificateNumber || 'Not provided'}</span>
                {data?.hasCertificate && <> · File: <span className="mono">{data.certificateFileName}</span></>}
              </div>
            </div>
            {data?.hasCertificate && (
              <button type="button" className="btn btn-outline btn-sm" onClick={handleOpenCert}>
                View Certificate
              </button>
            )}
          </div>

          {data?.verificationStatus === 'PENDING' && (
            <div className="alert alert-warning">
              <div>
                Your organization is currently <strong>awaiting reviewer approval</strong>. Resource offer publishing and request donations remain locked until approved.
              </div>
            </div>
          )}

          {data?.verificationStatus === 'VERIFIED' && (
            <div className="alert alert-success">
              <div>
                Your organization is <strong>VERIFIED</strong> and authorized to respond to disaster requests and publish resource offers.
                <div style={{ marginTop: '0.5rem', display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <Link to="/partner/requests" className="btn btn-primary btn-sm">Browse Disaster Requests</Link>
                  <Link to="/partner/resources/new" className="btn btn-outline btn-sm">Publish Resource Offer</Link>
                </div>
              </div>
            </div>
          )}

          {data?.verificationStatus === 'REJECTED' && (
            <div className="alert alert-error">
              <div style={{ width: '100%' }}>
                <strong>Rejection Reason:</strong> {data?.rejectionReason || 'No reason provided.'}
                <p style={{ margin: '0.4rem 0 0.7rem' }}>
                  Update your profile or upload a clearer certificate, then resubmit for review.
                </p>
                <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
                  <Link to="/partner/profile" className="btn btn-outline btn-sm">Edit Profile & Certificate</Link>
                  <button type="button" className="btn btn-primary btn-sm" onClick={handleResubmit} disabled={resubmitting}>
                    {resubmitting ? 'Resubmitting...' : 'Resubmit for Verification'}
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0, fontSize: '1rem' }}>Verification Review History</h3>
          {data?.verificationHistory?.length ? (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Timestamp</th>
                    <th>Transition</th>
                    <th>Reviewer</th>
                    <th>Notes / Reason</th>
                  </tr>
                </thead>
                <tbody>
                  {data.verificationHistory.map((item) => (
                    <tr key={item.id}>
                      <td className="mono" style={{ fontSize: '0.8rem' }}>{formatDateTime(item.reviewedAt)}</td>
                      <td>
                        <StatusBadge status={item.previousStatus} /> → <StatusBadge status={item.newStatus} />
                      </td>
                      <td>{item.reviewedBy}</td>
                      <td>{item.reason || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <p style={{ color: '#767E79', fontSize: '0.88rem', margin: 0 }}>
              No verification review transitions recorded yet.
            </p>
          )}
        </div>
      </div>
    </PartnerLayout>
  );
}
