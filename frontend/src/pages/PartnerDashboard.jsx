import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid, Cell } from 'recharts';
import PartnerLayout from '../layouts/PartnerLayout';
import StatCard from '../components/StatCard';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import { partnerApi } from '../api/partnerApi';
import { extractApiError } from '../api/axiosConfig';
import { formatDateTime } from '../utils/constants';

export default function PartnerDashboard() {
  const [dashboard, setDashboard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    partnerApi
      .getDashboard()
      .then((data) => {
        if (active) setDashboard(data);
      })
      .catch((err) => {
        if (active) setError(extractApiError(err, 'Failed to load dashboard').message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  if (loading) {
    return (
      <PartnerLayout>
        <LoadingSpinner label="Loading organization overview..." />
      </PartnerLayout>
    );
  }

  if (error) {
    return (
      <PartnerLayout>
        <div className="alert alert-error">{error}</div>
      </PartnerLayout>
    );
  }

  const isVerified = dashboard.verificationStatus === 'VERIFIED';

  const chartData = [
    { name: 'Active', count: dashboard.activeOffers, color: '#1F6E43' },
    { name: 'Partial', count: dashboard.partiallyAllocatedOffers, color: '#1D4E89' },
    { name: 'Full', count: dashboard.fullyAllocatedOffers, color: '#1E2421' },
    { name: 'Expired', count: dashboard.expiredOffers, color: '#767E79' },
    { name: 'Cancelled', count: dashboard.cancelledOffers, color: '#A62626' }
  ];

  return (
    <PartnerLayout>
      <div className="page-header">
        <div>
          <h1 className="page-title">{dashboard.partnerName}</h1>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.55rem', marginTop: '0.3rem', color: '#525B56', fontSize: '0.88rem' }}>
            <span>Service Area: <strong>{dashboard.serviceArea}</strong></span>
            <span>·</span>
            <StatusBadge status={dashboard.verificationStatus} />
          </div>
        </div>

        <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
          <Link to="/partner/requests" className="btn btn-outline">
            Browse Disaster Requests
          </Link>
          {isVerified ? (
            <Link to="/partner/resources/new" className="btn btn-primary">
              Publish Resource Offer
            </Link>
          ) : (
            <button type="button" className="btn btn-primary" disabled title="Verification required">
              Publish Resource Offer
            </button>
          )}
        </div>
      </div>

      {!isVerified && (
        <div className={`alert ${dashboard.verificationStatus === 'REJECTED' ? 'alert-error' : 'alert-warning'}`} style={{ marginBottom: '1.25rem' }}>
          <div>
            <strong>
              {dashboard.verificationStatus === 'REJECTED'
                ? 'Organization Verification Rejected'
                : 'Verification Pending Review'}
            </strong>
            <div style={{ marginTop: '0.2rem' }}>
              {dashboard.verificationStatus === 'REJECTED'
                ? `Reason: ${dashboard.rejectionReason || 'Not specified'}. Update your profile or certificate and resubmit.`
                : 'Your organization certificate is awaiting reviewer approval. Publishing offers and donating to requests unlocks once verified.'}
            </div>
            <div style={{ marginTop: '0.4rem' }}>
              <Link to="/partner/verification" style={{ fontWeight: 600, textDecoration: 'underline' }}>
                Go to Verification & Certificate →
              </Link>
            </div>
          </div>
        </div>
      )}

      <div className="grid grid-stats" style={{ marginBottom: '1.25rem' }}>
        <StatCard title="Total Offers" value={dashboard.totalOffers} accent="#1E2421" />
        <StatCard title="Active Offers" value={dashboard.activeOffers} accent="#1F6E43" />
        <StatCard title="Partially Allocated" value={dashboard.partiallyAllocatedOffers} accent="#1D4E89" />
        <StatCard title="Total Donations" value={dashboard.integrationMetrics?.totalAllocations ?? 0} accent="#1F513F" />
        <StatCard title="Pending Dispatch" value={dashboard.integrationMetrics?.pendingDispatches ?? 0} accent="#9A5B13" />
        <StatCard title="Distributed Proofs" value={dashboard.integrationMetrics?.completedDeliveries ?? 0} accent="#1F6E43" />
      </div>

      <div className="grid grid-2" style={{ marginBottom: '1.25rem' }}>
        <div className="card">
          <h3 style={{ marginTop: 0, marginBottom: '0.9rem', fontSize: '1rem' }}>Offer Status Breakdown</h3>
          <div style={{ width: '100%', height: 240 }}>
            <ResponsiveContainer>
              <BarChart data={chartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#E5E1D8" />
                <XAxis dataKey="name" tick={{ fontSize: 12, fill: '#525B56' }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 12, fill: '#525B56' }} />
                <Tooltip />
                <Bar dataKey="count" radius={[4, 4, 0, 0]}>
                  {chartData.map((entry) => (
                    <Cell key={entry.name} fill={entry.color} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0, marginBottom: '0.75rem', fontSize: '1rem' }}>Expiring Within 72 Hours</h3>
          {dashboard.upcomingExpirations?.length ? (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Resource</th>
                    <th>Available</th>
                    <th>Expires</th>
                  </tr>
                </thead>
                <tbody>
                  {dashboard.upcomingExpirations.map((offer) => (
                    <tr key={offer.id}>
                      <td>
                        <Link to={`/partner/resources/${offer.id}`} style={{ fontWeight: 600, color: '#1F513F' }}>
                          {offer.title || offer.category}
                        </Link>
                      </td>
                      <td className="mono">{offer.availableQuantity} {offer.unit}</td>
                      <td className="mono" style={{ fontSize: '0.8rem' }}>{formatDateTime(offer.availableUntil)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <p style={{ color: '#767E79', fontSize: '0.88rem', margin: 0 }}>No active offers expiring within the next 72 hours.</p>
          )}
        </div>
      </div>

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
          <h3 style={{ margin: 0, fontSize: '1rem' }}>Recent Resource Offers</h3>
          <Link to="/partner/resources" style={{ color: '#1F513F', fontWeight: 600, fontSize: '0.86rem' }}>
            View All →
          </Link>
        </div>
        {dashboard.recentOffers?.length ? (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Category</th>
                  <th>Title</th>
                  <th>Available / Total</th>
                  <th>Area</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {dashboard.recentOffers.map((offer) => (
                  <tr key={offer.id}>
                    <td className="mono">#{offer.id}</td>
                    <td>{offer.category}</td>
                    <td>
                      <Link to={`/partner/resources/${offer.id}`} style={{ color: '#1F513F', fontWeight: 600 }}>
                        {offer.title || '—'}
                      </Link>
                    </td>
                    <td className="mono">{offer.availableQuantity} / {offer.quantity} {offer.unit}</td>
                    <td>{offer.area}</td>
                    <td><StatusBadge status={offer.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p style={{ color: '#767E79', fontSize: '0.88rem', margin: 0 }}>No resource offers published yet.</p>
        )}
      </div>
    </PartnerLayout>
  );
}
