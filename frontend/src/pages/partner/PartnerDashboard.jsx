import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts';
import { getPartnerDashboard } from '../../api/dashboardApi';
import AllocationStatusBadge from '../../components/AllocationStatusBadge';
import StatusBadge from '../../components/StatusBadge';
import VerificationStatusBadge from '../../components/VerificationStatusBadge';
import DashboardAttentionPanel from '../../components/dashboard/DashboardAttentionPanel';
import DashboardChartCard from '../../components/dashboard/DashboardChartCard';
import DashboardEmptyState from '../../components/dashboard/DashboardEmptyState';
import DashboardHeader from '../../components/dashboard/DashboardHeader';
import DashboardQuickActions from '../../components/dashboard/DashboardQuickActions';
import DashboardStatCard from '../../components/dashboard/DashboardStatCard';
import { DashboardErrorState, DashboardLoadingSkeleton } from '../../components/dashboard/DashboardStates';
import { useAuth } from '../../hooks/useAuth';
import { useDashboardPolling } from '../../hooks/useDashboardPolling';
import { DASHBOARD_STATUS_COLORS, VERIFICATION_STATUSES, formatDashboardDateTime } from '../../utils/constants';

export default function PartnerDashboard() {
  const { user } = useAuth();
  const { data, loading, refreshing, error, lastUpdated, refresh } = useDashboardPolling(
    getPartnerDashboard
  );
  const [showSecondaryCards, setShowSecondaryCards] = useState(false);

  const offerDistribution = (data?.offerStatusDistribution || []).filter((item) => item.count > 0);
  const contributionBars = (data?.resourceContributionSummaries || []).map((item) => ({
    label: `${item.resourceName} (${item.unit})`,
    verifiedDelivered: Number(item.verifiedDeliveredQuantity ?? 0),
    activeReserved: Number(item.activeReservedQuantity ?? 0),
    remainingUncommitted: Number(item.remainingUncommittedQuantity ?? 0),
    allocatable: item.allocatable,
    availabilityNote: item.availabilityNote
  }));

  const isVerified = Boolean(data?.verifiedOrganization);
  const orgRegistered = Boolean(data?.organizationProfileExists);
  const hasOffers = (data?.totalOffers ?? 0) > 0;
  const hasContributions = (data?.verifiedDeliveries ?? 0) > 0 || (data?.activeAllocations ?? 0) > 0;

  const quickActions = [
    {
      label: orgRegistered ? 'My Organization' : 'Register Organization',
      to: orgRegistered ? '/partner/organization' : '/partner/organization/register',
      variant: 'primary'
    },
    {
      label: 'Publish Resource Offer',
      to: '/partner/offers/create',
      variant: 'outline-success',
      disabled: !isVerified,
      disabledReason: 'Your organization must be VERIFIED by an administrator before publishing offers.'
    },
    { label: 'Resource Offers', to: '/partner/offers', variant: 'outline-primary' },
    { label: 'Contribution Tracking', to: '/partner/contributions', variant: 'outline-success' }
  ];

  return (
    <div data-testid="partner-dashboard">
      <DashboardHeader
        title="Partner Organization Dashboard"
        userName={user?.name}
        roleLabel="Partner Organization"
        badgeNode={
          data?.organizationProfileExists ? (
            <StatusBadge status={data.verificationStatus} />
          ) : null
        }
        lastUpdated={lastUpdated}
        refreshing={refreshing}
        onRefresh={refresh}
      />

      {error ? <DashboardErrorState message={error} onRetry={refresh} /> : null}

      {loading && !data ? (
        <DashboardLoadingSkeleton />
      ) : data ? (
        <>
          {/* Guided Partner Onboarding & Status Card */}
          <div className="card shadow-sm mb-4 border-0">
            <div className="card-body p-3 p-md-4">
              <div className="rl-stepper mb-3">
                <span className={`rl-step-pill ${orgRegistered ? 'done' : 'current'}`}>
                  1. Register Organization
                </span>
                <span
                  className={`rl-step-pill ${
                    isVerified ? 'done' : orgRegistered ? 'current' : ''
                  }`}
                >
                  2. Admin Verification
                </span>
                <span
                  className={`rl-step-pill ${
                    hasOffers ? 'done' : isVerified ? 'current' : ''
                  }`}
                >
                  3. Publish Resource Offers
                </span>
                <span className={`rl-step-pill ${hasContributions ? 'done' : hasOffers ? 'current' : ''}`}>
                  4. Track Contributions
                </span>
              </div>

              {!data.organizationProfileExists ? (
                <div className="d-flex flex-wrap justify-content-between align-items-center gap-3">
                  <div>
                    <h2 className="h6 mb-1">Organization Profile Required</h2>
                    <p className="text-muted small mb-0">
                      Complete your partner organization registration so an administrator can verify your account and enable resource offer publishing.
                    </p>
                  </div>
                  <Link to="/partner/organization/register" className="btn btn-primary btn-sm">
                    Register Organization
                  </Link>
                </div>
              ) : (
                <div className="d-flex flex-wrap justify-content-between align-items-start gap-3">
                  <div>
                    <div className="d-flex align-items-center gap-2 mb-1">
                      <h2 className="h5 mb-0">{data.organizationName}</h2>
                      <StatusBadge status={data.verificationStatus} />
                    </div>
                    <div className="text-muted small">
                      {data.organizationType} &bull; Service Area: <strong>{data.serviceArea}</strong>
                      {data.verifiedAt ? ` • Verified At: ${formatDashboardDateTime(data.verifiedAt)}` : ''}
                    </div>
                    {data.verificationStatus === VERIFICATION_STATUSES.PENDING ? (
                      <p className="text-warning-emphasis small mt-2 mb-0">
                        Verification pending: Administrator approval is required before publishing new resource offers.
                      </p>
                    ) : null}
                    {data.verificationStatus === VERIFICATION_STATUSES.REJECTED ? (
                      <p className="text-danger small mt-2 mb-0">
                        Rejection reason: {data.verificationRemarks || 'See organization profile for details.'}
                      </p>
                    ) : null}
                    {data.verificationStatus === VERIFICATION_STATUSES.VERIFIED && data.verificationRemarks ? (
                      <p className="text-muted small mt-2 mb-0">
                        Verification remarks: {data.verificationRemarks}
                      </p>
                    ) : null}
                  </div>
                  <div className="d-flex gap-2">
                    <Link to="/partner/organization" className="btn btn-outline-primary btn-sm">
                      {data.verificationStatus === VERIFICATION_STATUSES.REJECTED
                        ? 'Update & Resubmit Profile'
                        : 'View Organization Profile'}
                    </Link>
                  </div>
                </div>
              )}
            </div>
          </div>

          {/* 4 Focused Primary Summary Cards */}
          <div className="row g-3 mb-3">
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Available Offers"
                value={data.availableOffers}
                subtitle={`Total ${data.totalOffers} • Expired ${data.expiredOffers}`}
                tone="success"
                to="/partner/offers?status=AVAILABLE"
                actionLabel="Manage offers"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Active Allocations"
                value={data.activeAllocations}
                subtitle={`Upcoming Pickups ${data.upcomingPickups}`}
                tone="info"
                to="/partner/allocations?activeOnly=true"
                actionLabel="View allocations"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Pending Verification"
                value={data.pendingDeliveryVerification}
                subtitle={`In Transit ${data.inTransitDeliveries}`}
                tone="warning"
                to="/partner/allocations?status=DISPATCHED"
                actionLabel="Track transit"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Verified Deliveries"
                value={data.verifiedDeliveries}
                subtitle="Confirmed contributions"
                tone="primary"
                to="/partner/contributions"
                actionLabel="My contributions"
              />
            </div>
          </div>

          <div className="d-flex justify-content-end mb-3">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              onClick={() => setShowSecondaryCards((prev) => !prev)}
            >
              {showSecondaryCards ? 'Hide Additional Offer Details' : 'Show More Offer Details'}
            </button>
          </div>

          {showSecondaryCards && (
            <div className="row g-3 mb-4">
              <div className="col-12 col-md-6">
                <DashboardStatCard
                  title="Total Offers"
                  value={data.totalOffers}
                  subtitle={`Scheduled ${data.scheduledOffers} • Exhausted ${data.exhaustedOffers} • Withdrawn ${data.withdrawnOffers}`}
                  tone="primary"
                  to="/partner/offers"
                  actionLabel="All offers"
                />
              </div>
              <div className="col-12 col-md-6">
                <DashboardStatCard
                  title="In-Transit Deliveries"
                  value={data.inTransitDeliveries}
                  subtitle={`Dispatched ${data.dispatchedAllocations}`}
                  tone="info"
                  to="/partner/allocations?status=DISPATCHED"
                  actionLabel="In-transit tracking"
                />
              </div>
            </div>
          )}

          {/* Visualization Section */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-8">
              <DashboardChartCard
                title="Resource Offer Contribution Progress"
                subtitle="Each bar shows one offer in its own measurement unit (reservations vs verified deliveries)."
                isEmpty={contributionBars.length === 0}
                emptyMessage="No resource offers published yet."
                footer={<Link to="/partner/offers">Go to My Resource Offers &rarr;</Link>}
              >
                <ResponsiveContainer width="100%" height={260} minWidth={260} minHeight={220}>
                  <BarChart data={contributionBars} layout="vertical">
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis type="number" />
                    <YAxis dataKey="label" type="category" width={140} tick={{ fontSize: 11 }} />
                    <Tooltip />
                    <Legend />
                    <Bar dataKey="verifiedDelivered" stackId="a" name="Verified Delivered" fill="#198754" isAnimationActive={false} />
                    <Bar dataKey="activeReserved" stackId="a" name="Active Reserved" fill="#0d6efd" isAnimationActive={false} />
                    <Bar dataKey="remainingUncommitted" stackId="a" name="Remaining Uncommitted" fill="#adb5bd" isAnimationActive={false} />
                  </BarChart>
                </ResponsiveContainer>
              </DashboardChartCard>
            </div>

            <div className="col-12 col-lg-4">
              <DashboardChartCard
                title="Offer Status Distribution"
                subtitle={`Total Offers: ${data.totalOffers}`}
                isEmpty={offerDistribution.length === 0}
                emptyMessage="No resource offers published yet."
              >
                <ResponsiveContainer width="100%" height={260} minWidth={240} minHeight={220}>
                  <PieChart>
                    <Pie
                      data={offerDistribution}
                      dataKey="count"
                      nameKey="label"
                      cx="50%"
                      cy="50%"
                      innerRadius={48}
                      outerRadius={78}
                      isAnimationActive={false}
                    >
                      {offerDistribution.map((entry) => (
                        <Cell
                          key={entry.status}
                          fill={DASHBOARD_STATUS_COLORS[entry.status] || '#6c757d'}
                        />
                      ))}
                    </Pie>
                    <Tooltip />
                    <Legend />
                  </PieChart>
                </ResponsiveContainer>
              </DashboardChartCard>
            </div>
          </div>

          {/* Resource Offer Quantity Table (distinguishing uncommitted vs currently allocatable) */}
          {(data.resourceContributionSummaries || []).length > 0 ? (
            <div className="card shadow-sm mb-4">
              <div className="card-body p-3 p-md-4">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h2 className="h6 mb-0">Resource Quantity Overview</h2>
                  <Link to="/partner/offers" className="small fw-semibold">
                    View All Offers &rarr;
                  </Link>
                </div>
                <div className="table-responsive">
                  <table className="table table-sm align-middle mb-0">
                    <thead className="table-light">
                      <tr>
                        <th>Resource</th>
                        <th>Offered</th>
                        <th>Reserved</th>
                        <th>Verified Delivered</th>
                        <th>Uncommitted</th>
                        <th>Currently Allocatable</th>
                        <th>Availability Note</th>
                      </tr>
                    </thead>
                    <tbody>
                      {data.resourceContributionSummaries.map((item) => (
                        <tr key={item.offerId}>
                          <td>
                            <Link to={`/partner/offers/${item.offerId}`} className="fw-semibold text-decoration-none">
                              {item.resourceName}
                            </Link>{' '}
                            <span className="text-muted small">({item.category})</span>
                          </td>
                          <td>{item.offeredQuantity} {item.unit}</td>
                          <td>{item.activeReservedQuantity} {item.unit}</td>
                          <td className="text-success fw-semibold">{item.verifiedDeliveredQuantity} {item.unit}</td>
                          <td>{item.remainingUncommittedQuantity} {item.unit}</td>
                          <td>
                            <strong>{item.currentlyAllocatableQuantity} {item.unit}</strong>
                          </td>
                          <td className="small text-muted">{item.availabilityNote}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          ) : null}

          {/* Recent Allocations & Recent Verified Contributions */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <h2 className="h6 mb-0">Recent Allocations & Handovers</h2>
                    <Link to="/partner/allocations" className="small fw-semibold">
                      View All Allocations &rarr;
                    </Link>
                  </div>
                  {(data.recentAllocations || []).length === 0 ? (
                    <DashboardEmptyState message="No resource allocations created for your offers yet." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Allocation</th>
                            <th>Qty</th>
                            <th>Delivery Area</th>
                            <th>Status</th>
                            <th>Verification</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.recentAllocations.map((a) => (
                            <tr key={a.id}>
                              <td>
                                <Link to={`/partner/allocations/${a.id}`} className="fw-semibold text-decoration-none">
                                  #{a.id} {a.resourceName}
                                </Link>
                              </td>
                              <td>{a.allocatedQty} {a.unit}</td>
                              <td>{a.needArea}</td>
                              <td><AllocationStatusBadge status={a.status} /></td>
                              <td>
                                {a.verificationStatus ? (
                                  <VerificationStatusBadge status={a.verificationStatus} />
                                ) : (
                                  <span className="text-muted small">{a.dispatchStatus || 'Pending dispatch'}</span>
                                )}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>
            </div>

            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <h2 className="h6 mb-0">Recent Verified Contributions</h2>
                    <Link to="/partner/contributions" className="small fw-semibold">
                      View All Contributions &rarr;
                    </Link>
                  </div>
                  {(data.recentContributions || []).length === 0 ? (
                    <DashboardEmptyState message="No verified contributions yet." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Resource</th>
                            <th>Delivered</th>
                            <th>Area</th>
                            <th>Verified At</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.recentContributions.map((c) => (
                            <tr key={c.allocationId}>
                              <td className="fw-semibold">{c.resourceName}</td>
                              <td className="text-success fw-semibold">{c.verifiedDeliveredQty} {c.unit}</td>
                              <td>{c.area}</td>
                              <td className="small">{formatDashboardDateTime(c.confirmedAt)}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>

          {/* Attention Items & Quick Actions */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-7">
              <DashboardAttentionPanel title="Partner Attention Items" items={data.attentionItems || []} />
            </div>
            <div className="col-12 col-lg-5">
              <DashboardQuickActions actions={quickActions} />
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
}
