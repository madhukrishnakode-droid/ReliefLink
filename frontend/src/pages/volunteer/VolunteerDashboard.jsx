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
import { getVolunteerDashboard } from '../../api/dashboardApi';
import DispatchStatusBadge from '../../components/DispatchStatusBadge';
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
import { DASHBOARD_STATUS_COLORS, formatDashboardDateTime } from '../../utils/constants';

export default function VolunteerDashboard() {
  const { user } = useAuth();
  const { data, loading, refreshing, error, lastUpdated, refresh } = useDashboardPolling(
    getVolunteerDashboard
  );
  const [showMoreStats, setShowMoreStats] = useState(false);

  const taskDistribution = (data?.taskStatusDistribution || []).filter((item) => item.count > 0);
  const weeklyActivity = data?.weeklyVerifiedDeliveryActivity || [];
  const nextTask = (data?.tasksRequiringAction || [])[0] || (data?.upcomingTasks || [])[0] || null;

  const quickActions = [
    { label: 'Review Assigned Tasks', to: '/volunteer/tasks?status=ASSIGNED', variant: 'primary' },
    { label: 'Active Deliveries', to: '/volunteer/tasks?status=PICKED_UP', variant: 'outline-primary' },
    { label: 'Awaiting Verification', to: '/volunteer/tasks?status=DELIVERED', variant: 'outline-warning' },
    { label: 'Delivery History', to: '/volunteer/history', variant: 'outline-success' }
  ];

  return (
    <div data-testid="volunteer-dashboard">
      <DashboardHeader
        title="Volunteer Dispatch Dashboard"
        userName={user?.name}
        roleLabel="Volunteer"
        lastUpdated={lastUpdated}
        refreshing={refreshing}
        onRefresh={refresh}
      />

      {error ? <DashboardErrorState message={error} onRetry={refresh} /> : null}

      {loading && !data ? (
        <DashboardLoadingSkeleton />
      ) : data ? (
        <>
          {nextTask && (
            <div className="alert alert-primary d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4" role="region" aria-label="Next task action">
              <div>
                <strong>Next Operational Step — Task #{nextTask.id}:</strong> {nextTask.resourceName} ({nextTask.allocatedQty}{' '}
                {nextTask.unit}) &bull; {nextTask.pickupArea} &rarr; {nextTask.deliveryArea}
              </div>
              <Link to={`/volunteer/tasks/${nextTask.id}`} className="btn btn-primary btn-sm">
                Continue Task #{nextTask.id} &rarr;
              </Link>
            </div>
          )}

          {/* Focused 4 Primary Cards */}
          <div className="row g-3 mb-3">
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="New Assignments"
                value={data.assignedTasks}
                subtitle={`Today's Tasks ${data.todaysTasks}`}
                tone="primary"
                to="/volunteer/tasks?status=ASSIGNED"
                actionLabel="Review assigned"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Active Tasks"
                value={(data.acceptedTasks ?? 0) + (data.pickedUpTasks ?? 0)}
                subtitle={`Accepted ${data.acceptedTasks} • Picked Up ${data.pickedUpTasks}`}
                tone="info"
                to="/volunteer/tasks?status=PICKED_UP"
                actionLabel="Open active tasks"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Pending Verification"
                value={data.pendingDeliveryVerification}
                subtitle={`Rejected Proof ${data.rejectedDeliveryEvidence}`}
                tone="warning"
                to="/volunteer/tasks?status=DELIVERED"
                actionLabel="Submit code / proof"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Verified Deliveries"
                value={data.verifiedDeliveries}
                subtitle={`Total Tasks ${data.totalTasks}`}
                tone="success"
                to="/volunteer/tasks?status=CONFIRMED"
                actionLabel="Delivery history"
              />
            </div>
          </div>

          <div className="d-flex justify-content-end mb-3">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              onClick={() => setShowMoreStats((prev) => !prev)}
            >
              {showMoreStats ? 'Hide Additional Counts' : 'Show More Task Counts'}
            </button>
          </div>

          {showMoreStats && (
            <div className="row g-3 mb-4">
              <div className="col-12 col-md-4">
                <DashboardStatCard
                  title="Accepted Tasks"
                  value={data.acceptedTasks}
                  subtitle={`Upcoming ${data.upcomingTaskCount}`}
                  tone="info"
                  to="/volunteer/tasks?status=ACCEPTED"
                  actionLabel="View accepted"
                />
              </div>
              <div className="col-12 col-md-4">
                <DashboardStatCard
                  title="Picked-Up Tasks"
                  value={data.pickedUpTasks}
                  subtitle="In transit for delivery"
                  tone="primary"
                  to="/volunteer/tasks?status=PICKED_UP"
                  actionLabel="Active deliveries"
                />
              </div>
              <div className="col-12 col-md-4">
                <DashboardStatCard
                  title="Overdue Tasks"
                  value={data.overdueTasks}
                  subtitle={`Declined ${data.declinedTasks}`}
                  tone="danger"
                  to="/volunteer/tasks?overdue=true"
                  actionLabel="View overdue"
                />
              </div>
            </div>
          )}

          {/* Operational Task Action Priorities (before decorative charts per Section 54) */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <h2 className="h6 mb-0">Tasks Requiring Immediate Action</h2>
                    <Link to="/volunteer/tasks" className="small fw-semibold">
                      View All Tasks &rarr;
                    </Link>
                  </div>
                  {(data.tasksRequiringAction || []).length === 0 ? (
                    <DashboardEmptyState message="No assigned tasks currently require immediate action." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Task</th>
                            <th>Resource</th>
                            <th>Qty</th>
                            <th>Status</th>
                            <th />
                          </tr>
                        </thead>
                        <tbody>
                          {data.tasksRequiringAction.map((t) => (
                            <tr key={t.id}>
                              <td className="fw-semibold">#{t.id}</td>
                              <td>
                                <div>{t.resourceName}</div>
                                <div className="text-muted small">
                                  {t.pickupArea} &rarr; {t.deliveryArea}
                                </div>
                              </td>
                              <td>{t.allocatedQty} {t.unit}</td>
                              <td>
                                <DispatchStatusBadge status={t.status} overdue={t.overdue} />
                                {t.verificationStatus === 'REJECTED' ? (
                                  <div className="mt-1">
                                    <VerificationStatusBadge status="REJECTED" />
                                  </div>
                                ) : null}
                              </td>
                              <td className="text-end">
                                <Link to={`/volunteer/tasks/${t.id}`} className="btn btn-outline-primary btn-sm">
                                  View Task
                                </Link>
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
                    <h2 className="h6 mb-0">Upcoming Scheduled Tasks</h2>
                    <Link to="/volunteer/tasks?upcoming=true" className="small fw-semibold">
                      View All Upcoming &rarr;
                    </Link>
                  </div>
                  {(data.upcomingTasks || []).length === 0 ? (
                    <DashboardEmptyState message="No upcoming scheduled tasks." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Task</th>
                            <th>Route</th>
                            <th>Pickup / Delivery Window</th>
                            <th>Status</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.upcomingTasks.map((t) => (
                            <tr key={t.id}>
                              <td>
                                <Link to={`/volunteer/tasks/${t.id}`} className="fw-semibold text-decoration-none">
                                  #{t.id} {t.resourceName}
                                </Link>
                                <div className="small text-muted">
                                  {t.allocatedQty} {t.unit} &bull; {t.partnerName}
                                </div>
                              </td>
                              <td className="small">{t.pickupArea} &rarr; {t.deliveryArea}</td>
                              <td className="small">
                                <div>Pickup: {formatDashboardDateTime(t.plannedPickupAt)}</div>
                                <div>Due: {formatDashboardDateTime(t.plannedDeliveryAt)}</div>
                              </td>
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
          </div>

          {/* Visualization Section */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-5">
              <DashboardChartCard
                title="Task Status Distribution"
                subtitle={`Total Tasks: ${data.totalTasks} (Overdue highlighted separately: ${data.overdueTasks})`}
                isEmpty={taskDistribution.length === 0}
                emptyMessage="No assigned tasks recorded yet."
              >
                <ResponsiveContainer width="100%" height={240} minWidth={240} minHeight={220}>
                  <PieChart>
                    <Pie
                      data={taskDistribution}
                      dataKey="count"
                      nameKey="label"
                      cx="50%"
                      cy="50%"
                      innerRadius={48}
                      outerRadius={78}
                      isAnimationActive={false}
                    >
                      {taskDistribution.map((entry) => (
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

            <div className="col-12 col-lg-7">
              <DashboardChartCard
                title="Weekly Verified Delivery Activity (Last 4 Weeks)"
                subtitle="Counts confirmed deliveries based on verification completion date"
                isEmpty={weeklyActivity.length === 0}
                emptyMessage="No weekly delivery history yet."
              >
                <ResponsiveContainer width="100%" height={240} minWidth={240} minHeight={220}>
                  <BarChart data={weeklyActivity}>
                    <CartesianGrid strokeDasharray="3 3" />
                    <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                    <YAxis allowDecimals={false} />
                    <Tooltip />
                    <Bar dataKey="count" name="Verified Deliveries" fill="#198754" isAnimationActive={false} />
                  </BarChart>
                </ResponsiveContainer>
              </DashboardChartCard>
            </div>
          </div>

          {/* Supporting Section: Completed Deliveries + Attention Items + Quick Actions */}
          <div className="row g-3 mb-4">
            <div className="col-12 col-lg-6">
              <div className="card h-100 shadow-sm">
                <div className="card-body p-3 p-md-4">
                  <div className="d-flex justify-content-between align-items-center mb-3">
                    <h2 className="h6 mb-0">Recent Verified Completed Deliveries</h2>
                    <Link to="/volunteer/tasks?status=CONFIRMED" className="small fw-semibold">
                      View Completed &rarr;
                    </Link>
                  </div>
                  {(data.recentCompletedDeliveries || []).length === 0 ? (
                    <DashboardEmptyState message="No verified deliveries completed yet." />
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-sm align-middle mb-0">
                        <thead className="table-light">
                          <tr>
                            <th>Task</th>
                            <th>Verified Qty</th>
                            <th>Area</th>
                            <th>Confirmed At</th>
                          </tr>
                        </thead>
                        <tbody>
                          {data.recentCompletedDeliveries.map((d) => (
                            <tr key={d.id}>
                              <td>
                                <Link to={`/volunteer/tasks/${d.id}`} className="fw-semibold text-decoration-none">
                                  #{d.id} {d.resourceName}
                                </Link>
                              </td>
                              <td className="text-success fw-semibold">
                                {d.reportedDeliveredQty ?? d.allocatedQty} {d.unit}
                              </td>
                              <td>{d.deliveryArea}</td>
                              <td className="small">{formatDashboardDateTime(d.confirmedAt)}</td>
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
              <DashboardAttentionPanel title="Personal Attention Items" items={data.attentionItems || []} />
            </div>
          </div>

          <DashboardQuickActions actions={quickActions} />
        </>
      ) : null}
    </div>
  );
}
