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
import { getCoordinatorDashboard } from '../../api/dashboardApi';
import DispatchStatusBadge from '../../components/DispatchStatusBadge';
import { NeedStatusBadge, UrgencyBadge } from '../../components/NeedBadges';
import VerificationStatusBadge from '../../components/VerificationStatusBadge';
import DashboardActivityList from '../../components/dashboard/DashboardActivityList';
import DashboardAttentionPanel from '../../components/dashboard/DashboardAttentionPanel';
import DashboardChartCard from '../../components/dashboard/DashboardChartCard';
import DashboardEmptyState from '../../components/dashboard/DashboardEmptyState';
import DashboardHeader from '../../components/dashboard/DashboardHeader';
import DashboardQuickActions from '../../components/dashboard/DashboardQuickActions';
import DashboardStatCard from '../../components/dashboard/DashboardStatCard';
import { DashboardErrorState, DashboardLoadingSkeleton } from '../../components/dashboard/DashboardStates';
import { useDashboardPolling } from '../../hooks/useDashboardPolling';
import { useAuth } from '../../hooks/useAuth';
import { DASHBOARD_STATUS_COLORS, formatDashboardDateTime } from '../../utils/constants';

export default function CoordinatorDashboard() {
  const { user, assignedAreas } = useAuth();
  const { data, loading, refreshing, error, lastUpdated, refresh } = useDashboardPolling(
    getCoordinatorDashboard
  );
  const [showMoreMetrics, setShowMoreMetrics] = useState(false);

  const needDistribution = (data?.needStatusDistribution || []).filter((item) => item.count > 0);
  const categoryFulfilmentData = (data?.categoryFulfilment || [])
    .filter((item) => item.eligibleNeedCount > 0)
    .map((item) => ({
      ...item,
      percentageValue: Number(item.averageVerifiedFulfilmentPercentage ?? 0)
    }));
  const areaFulfilmentData = (data?.areaFulfilment || []).map((item) => ({
    ...item,
    percentageValue: Number(item.averageVerifiedFulfilmentPercentage ?? 0)
  }));

  const quickActions = [
    { label: 'Record Community Need', to: '/coordinator/needs/create', variant: 'primary' },
    { label: 'Find Resource Matches', to: '/coordinator/matching', variant: 'outline-success' },
    { label: 'Schedule Distribution Task', to: '/coordinator/dispatch/create', variant: 'outline-primary' },
    { label: 'Verify Deliveries', to: '/coordinator/deliveries', variant: 'outline-success' }
  ];

  const effectiveAreas = data?.assignedAreas || assignedAreas || [];
  const noAreasAssigned = data?.areasAssigned === false;

  return (
    <div data-testid="coordinator-dashboard">
      <DashboardHeader
        title="Coordinator Operations Dashboard"
        userName={user?.name}
        roleLabel="Field Coordinator"
        badgeNode={
          effectiveAreas.length > 0 ? (
            <span className="badge bg-info text-dark">Areas: {effectiveAreas.join(', ')}</span>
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
          {noAreasAssigned && (
            <div className="alert alert-warning mb-4" role="status">
              <h2 className="h6 mb-1">No Service Areas Assigned Yet</h2>
              <p className="small mb-0">
                Your Field Coordinator account does not have assigned service areas yet. Ask an
                Administrator to assign service areas before recording community needs, matching
                resources, or managing distributions.
              </p>
            </div>
          )}

          {/* Primary Operational KPIs */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Open Needs"
                value={data.openNeeds}
                subtitle={`Total ${data.totalNeeds} • Pending ${data.pendingNeeds}`}
                tone="primary"
                to="/coordinator/needs?activeOnly=true"
                actionLabel="View active needs"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Overdue Tasks"
                value={data.overdueTasks}
                subtitle={`Assigned ${data.assignedTasks} • Picked Up ${data.pickedUpTasks}`}
                tone="danger"
                to="/coordinator/dispatch?overdue=true"
                actionLabel="Review overdue"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Pending Verification"
                value={data.pendingDeliveryVerification}
                subtitle={`Under Review ${data.underReviewDeliveries} • Discrepancies ${data.unresolvedDeliveryDiscrepancies}`}
                tone="warning"
                to="/coordinator/deliveries"
                actionLabel="Verify deliveries"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Fulfilled Needs"
                value={data.fulfilledNeeds}
                subtitle={`Partial ${data.partiallyFulfilledNeeds} • Verified Deliveries ${data.verifiedDeliveries}`}
                tone="success"
                to="/coordinator/needs?status=FULFILLED"
                actionLabel="View fulfilled"
              />
            </div>
          </div>

          <div className="d-flex justify-content-end mb-3">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              onClick={() => setShowMoreMetrics((prev) => !prev)}
            >
              {showMoreMetrics ? 'Hide Additional Metrics' : 'Show More Operational Metrics'}
            </button>
          </div>

          {showMoreMetrics && (
            <div className="row g-3 mb-4">
              <div className="col-12 col-md-4">
                <DashboardStatCard
                  title="Available Offers"
                  value={data.availableOffers}
                  subtitle={`Scheduled ${data.scheduledOffers} • Exhausted ${data.exhaustedOffers}`}
                  tone="success"
                  to="/coordinator/offers"
                  actionLabel="Browse offers"
                />
              </div>
              <div className="col-12 col-md-4">
                <DashboardStatCard
                  title="Active Allocations"
                  value={data.activeAllocations}
                  subtitle={`Reserved ${data.reservedAllocations} • Dispatched ${data.dispatchedAllocations}`}
                  tone="info"
                  to="/coordinator/allocations?activeOnly=true"
                  actionLabel="View allocations"
                />
              </div>
              <div className="col-12 col-md-4">
                <DashboardStatCard
                  title="Verified Partners"
                  value={data.verifiedPartners}
                  subtitle="Eligible partner organizations (read-only)"
                  tone="secondary"
                  to="/coordinator/partners"
                  actionLabel="View partners"
                />
              </div>
            </div>
          )}

          {/* Overall Fulfilment & Partner/Volunteer Summary */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <h2 className="h6 mb-3">Overall Verified Fulfilment Progress</h2>
                  {data.totalEligibleVerifiedNeeds === 0 ? (
                    <DashboardEmptyState message="No eligible verified community needs recorded yet." />
                  ) : (
                    <>
                      <div className="row g-3 mb-3">
                        <div className="col-6 col-md-4">
                          <div className="text-muted small">Average Need Fulfilment</div>
                          <div className="h4 fw-bold text-primary mb-0">
                            {data.averageVerifiedFulfilmentPercentage !== null
                              ? `${data.averageVerifiedFulfilmentPercentage}%`
                              : 'N/A'}
                          </div>
                        </div>
                        <div className="col-6 col-md-4">
                          <div className="text-muted small">Fully Fulfilled Rate</div>
                          <div className="h4 fw-bold text-success mb-0">
                            {data.fullyFulfilledNeedRate !== null
                              ? `${data.fullyFulfilledNeedRate}%`
                              : 'N/A'}
                          </div>
                        </div>
                        <div className="col-12 col-md-4">
                          <div className="text-muted small">Eligible Verified Needs</div>
                          <div className="h4 fw-bold mb-0">{data.totalEligibleVerifiedNeeds}</div>
                          <div className="text-muted small">
                            Full {data.fulfilledNeeds} • Partial {data.partiallyFulfilledNeeds} • Expired {data.expiredNeeds}
                          </div>
                        </div>
                      </div>
                      <div className="progress" style={{ height: '14px' }}>
                        <div
                          className="progress-bar bg-success"
                          role="progressbar"
                          style={{
                            width: `${Math.min(100, Number(data.averageVerifiedFulfilmentPercentage ?? 0))}%`
                          }}
                          aria-valuenow={Number(data.averageVerifiedFulfilmentPercentage ?? 0)}
                          aria-valuemin="0"
                          aria-valuemax="100"
                        />
                      </div>
                      <p className="text-muted small mt-2 mb-0">
                        Calculated as average verified delivered ratio per need; active reservations and unverified physical deliveries are excluded.
                      </p>
                    </>
                  )}
                </div>
              </div>
            </div>

            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <h2 className="h6 mb-3">Network & Verification Capacity</h2>
                  <div className="row g-3">
                    <div className="col-6">
                      <div className="p-2 border rounded bg-light h-100">
                        <div className="text-muted small">Verified Partner Directory</div>
                        <div className="h5 fw-bold mb-1">
                          {data.verifiedPartners} Verified Organizations
                        </div>
                        <div className="small text-muted">
                          Partner approval is managed by Administrators.
                        </div>
                        <Link to="/coordinator/partners" className="small fw-semibold">
                          View Verified Partners &rarr;
                        </Link>
                      </div>
                    </div>
                    <div className="col-6">
                      <div className="p-2 border rounded bg-light h-100">
                        <div className="text-muted small">Volunteers & Dispatches</div>
                        <div className="h5 fw-bold mb-1">
                          {data.activeVolunteers} Active / {data.totalVolunteers} Registered
                        </div>
                        <div className="small text-muted">
                          Accepted: {data.acceptedVolunteerCount} • In Progress: {data.inProgressVolunteerCount}
                        </div>
                        <Link to="/coordinator/volunteers" className="small fw-semibold">
                          View Volunteer Workload &rarr;
                        </Link>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Visualization Section */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-4">
              <DashboardChartCard
                title="Community Need Lifecycle Distribution"
                subtitle={`Total Needs: ${data.totalNeeds}`}
                isEmpty={needDistribution.length === 0}
                emptyMessage="No community needs registered yet."
              >
                <ResponsiveContainer width="100%" height={240} minWidth={240} minHeight={220}>
                  <PieChart>
                    <Pie
                      data={needDistribution}
                      dataKey="count"
                      nameKey="label"
                      cx="50%"
                      cy="50%"
                      innerRadius={48}
                      outerRadius={78}
                      isAnimationActive={false}
                    >
                      {needDistribution.map((entry) => (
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

            <div className="col-12 col-lg-4">
              <DashboardChartCard
                title="Average Need Fulfilment by Category (%)"
                subtitle="Unit-safe need-level verified fulfilment ratio"
                isEmpty={categoryFulfilmentData.length === 0}
                emptyMessage="No verified needs in resource categories yet."
              >
                <ResponsiveContainer width="100%" height={240} minWidth={240} minHeight={220}>
                  <BarChart data={categoryFulfilmentData}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="category" tick={{ fontSize: 11 }} />
                    <YAxis domain={[0, 100]} unit="%" />
                    <Tooltip formatter={(val) => [`${val}%`, 'Avg Need Fulfilment']} />
                    <Bar dataKey="percentageValue" name="Avg Need Fulfilment (%)" fill="#198754" isAnimationActive={false} />
                  </BarChart>
                </ResponsiveContainer>
              </DashboardChartCard>
            </div>

            <div className="col-12 col-lg-4">
              <DashboardChartCard
                title="Average Need Fulfilment by Service Area (%)"
                subtitle="Top approximate service areas"
                isEmpty={areaFulfilmentData.length === 0}
                emptyMessage="No service area fulfilment data yet."
                footer={<Link to="/coordinator/needs">View all community needs &rarr;</Link>}
              >
                <ResponsiveContainer width="100%" height={240} minWidth={240} minHeight={220}>
                  <BarChart data={areaFulfilmentData} layout="vertical">
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis type="number" domain={[0, 100]} unit="%" />
                    <YAxis dataKey="area" type="category" width={95} tick={{ fontSize: 11 }} />
                    <Tooltip formatter={(val) => [`${val}%`, 'Avg Need Fulfilment']} />
                    <Bar dataKey="percentageValue" name="Avg Need Fulfilment (%)" fill="#0d6efd" isAnimationActive={false} />
                  </BarChart>
                </ResponsiveContainer>
              </DashboardChartCard>
            </div>
          </div>

          {/* Operational Section: Attention Panel + Urgent Needs + Overdue + Pending Verification */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-6">
              <DashboardAttentionPanel title="Operational Attention Panel" items={data.attentionItems || []} />
            </div>

            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <h2 className="h6 mb-0">Urgent Open Needs</h2>
                    <Link to="/coordinator/needs?activeOnly=true" className="small fw-semibold">
                      View All &rarr;
                    </Link>
                  </div>
                  {(data.urgentNeeds || []).length === 0 ? (
                    <DashboardEmptyState message="No urgent open community needs right now." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Need</th>
                            <th>Qty</th>
                            <th>Area</th>
                            <th>Urgency</th>
                            <th>Valid Until</th>
                            <th>Status</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.urgentNeeds.map((n) => (
                            <tr key={n.id}>
                              <td>
                                <Link to={`/coordinator/needs/${n.id}`} className="fw-semibold text-decoration-none">
                                  #{n.id} {n.category}
                                </Link>
                              </td>
                              <td>{n.quantity} {n.unit}</td>
                              <td>{n.area}</td>
                              <td><UrgencyBadge urgency={n.urgency} /></td>
                              <td className="small">{formatDashboardDateTime(n.validUntil)}</td>
                              <td><NeedStatusBadge status={n.status} /></td>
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

          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <h2 className="h6 mb-0">Overdue Dispatch Tasks</h2>
                    <Link to="/coordinator/dispatch?overdue=true" className="small fw-semibold">
                      View All &rarr;
                    </Link>
                  </div>
                  {(data.recentOverdueTasks || []).length === 0 ? (
                    <DashboardEmptyState message="No overdue dispatch tasks." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Dispatch</th>
                            <th>Resource</th>
                            <th>Volunteer</th>
                            <th>Planned Delivery</th>
                            <th>Status</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.recentOverdueTasks.map((t) => (
                            <tr key={t.id}>
                              <td>
                                <Link to={`/coordinator/dispatch/${t.id}`} className="fw-semibold text-decoration-none">
                                  #{t.id}
                                </Link>
                              </td>
                              <td>{t.resourceName}</td>
                              <td>{t.volunteerName || 'Unassigned'}</td>
                              <td className="small">{formatDashboardDateTime(t.plannedDeliveryAt)}</td>
                              <td><DispatchStatusBadge status={t.status} overdue={t.overdue} /></td>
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
                    <h2 className="h6 mb-0">Deliveries Awaiting Verification</h2>
                    <Link to="/coordinator/deliveries" className="small fw-semibold">
                      View All &rarr;
                    </Link>
                  </div>
                  {(data.recentPendingDeliveries || []).length === 0 ? (
                    <DashboardEmptyState message="No pending delivery verification." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Dispatch</th>
                            <th>Resource</th>
                            <th>Volunteer</th>
                            <th>Delivered At</th>
                            <th>Verification</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.recentPendingDeliveries.map((d) => (
                            <tr key={d.id}>
                              <td>
                                <Link to={`/coordinator/deliveries/${d.id}`} className="fw-semibold text-decoration-none">
                                  #{d.id}
                                </Link>
                              </td>
                              <td>{d.resourceName}</td>
                              <td>{d.volunteerName}</td>
                              <td className="small">{formatDashboardDateTime(d.deliveredAt)}</td>
                              <td>
                                <VerificationStatusBadge
                                  status={d.verificationStatus || 'PENDING'}
                                  hasDiscrepancy={d.hasDiscrepancy}
                                />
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
          </div>

          {/* Supporting Section: Activity + Quick Actions */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-7">
              <DashboardActivityList activities={data.recentActivities || []} />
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
