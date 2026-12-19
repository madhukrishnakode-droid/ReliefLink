import { useState } from 'react';
import { Link } from 'react-router-dom';
import { getAdminDashboard } from '../../api/adminApi';
import StatusBadge from '../../components/StatusBadge';
import DashboardActivityList from '../../components/dashboard/DashboardActivityList';
import DashboardAttentionPanel from '../../components/dashboard/DashboardAttentionPanel';
import DashboardEmptyState from '../../components/dashboard/DashboardEmptyState';
import DashboardHeader from '../../components/dashboard/DashboardHeader';
import DashboardStatCard from '../../components/dashboard/DashboardStatCard';
import { DashboardErrorState, DashboardLoadingSkeleton } from '../../components/dashboard/DashboardStates';
import { useAuth } from '../../hooks/useAuth';
import { useDashboardPolling } from '../../hooks/useDashboardPolling';
import { formatDashboardDateTime } from '../../utils/constants';

export default function AdminDashboard() {
  const { user } = useAuth();
  const { data, loading, refreshing, error, lastUpdated, refresh } = useDashboardPolling(
    getAdminDashboard
  );
  const [showSecondary, setShowSecondary] = useState(false);

  const unassignedCoordinatorList = Array.isArray(data?.unassignedCoordinatorPreviews)
    ? data.unassignedCoordinatorPreviews
    : Array.isArray(data?.unassignedCoordinators)
      ? data.unassignedCoordinators
      : [];
  const unassignedCount =
    typeof data?.unassignedCoordinators === 'number'
      ? data.unassignedCoordinators
      : (data?.unassignedCoordinatorsCount ?? unassignedCoordinatorList.length);
  const recentActivityList = Array.isArray(data?.recentActivity)
    ? data.recentActivity
    : Array.isArray(data?.recentActivities)
      ? data.recentActivities
      : [];

  return (
    <div data-testid="admin-dashboard">
      <DashboardHeader
        title="System Administration Overview"
        userName={user?.name}
        roleLabel="Administrator"
        lastUpdated={lastUpdated}
        refreshing={refreshing}
        onRefresh={refresh}
      />

      {error ? <DashboardErrorState message={error} onRetry={refresh} /> : null}

      {loading && !data ? (
        <DashboardLoadingSkeleton />
      ) : data ? (
        <>
          <div className="row g-3 mb-4">
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Active Users"
                value={data.activeUsers}
                subtitle={`Total ${data.totalUsers} • Inactive ${data.inactiveUsers}`}
                tone="primary"
                to="/admin/users"
                actionLabel="Manage users"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Pending Organizations"
                value={data.pendingOrganizations}
                subtitle={`Verified ${data.verifiedOrganizations} • Rejected ${data.rejectedOrganizations}`}
                tone="warning"
                to="/admin/organizations"
                actionLabel="Review applications"
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Field Coordinators"
                value={data.activeCoordinators}
                subtitle={`Total ${data.totalCoordinators} • Pending ${data.pendingCoordinators ?? 0} • Unassigned ${unassignedCount}`}
                tone="info"
                to={
                  (data.pendingCoordinators ?? 0) > 0
                    ? '/admin/coordinators?tab=PENDING'
                    : '/admin/coordinators'
                }
                actionLabel={
                  (data.pendingCoordinators ?? 0) > 0
                    ? 'Review applications'
                    : 'Assign service areas'
                }
              />
            </div>
            <div className="col-12 col-sm-6 col-xl-3">
              <DashboardStatCard
                title="Verified Deliveries"
                value={data.verifiedDeliveries}
                subtitle={`Open needs ${data.openNeeds} • Pending verif ${data.pendingDeliveries}`}
                tone="success"
                to="/admin/reports"
                actionLabel="System reports"
              />
            </div>
          </div>

          <div className="card shadow-sm border-0 mb-4">
            <div className="card-body p-3 d-flex flex-wrap justify-content-between align-items-center gap-2">
              <div className="d-flex flex-wrap gap-2">
                <Link className="btn btn-primary btn-sm" to="/admin/organizations">
                  Review Partner Organizations
                </Link>
                <Link className="btn btn-outline-primary btn-sm" to="/admin/coordinators">
                  Manage Field Coordinators
                </Link>
                <Link className="btn btn-outline-secondary btn-sm" to="/admin/users">
                  User Directory
                </Link>
                <Link className="btn btn-outline-dark btn-sm" to="/admin/audit">
                  Audit History
                </Link>
                <Link className="btn btn-outline-success btn-sm" to="/tracking">
                  Delivery Tracking
                </Link>
              </div>
              <button
                type="button"
                className="btn btn-link btn-sm text-decoration-none p-0"
                onClick={() => setShowSecondary((prev) => !prev)}
              >
                {showSecondary ? 'Hide Breakdown Metrics' : 'Show Breakdown Metrics'}
              </button>
            </div>

            {showSecondary && (
              <div className="card-footer bg-light border-top py-3 px-3">
                <div className="row g-2 small text-center">
                  <div className="col-6 col-md-2">
                    <div className="p-2 bg-white rounded border">
                      <div className="text-muted">Partners</div>
                      <div className="fw-bold">{data.totalPartners}</div>
                    </div>
                  </div>
                  <div className="col-6 col-md-2">
                    <div className="p-2 bg-white rounded border">
                      <div className="text-muted">Volunteers</div>
                      <div className="fw-bold">{data.totalVolunteers}</div>
                    </div>
                  </div>
                  <div className="col-6 col-md-2">
                    <div className="p-2 bg-white rounded border">
                      <div className="text-muted">Community Needs</div>
                      <div className="fw-bold">{data.totalNeeds}</div>
                    </div>
                  </div>
                  <div className="col-6 col-md-2">
                    <div className="p-2 bg-white rounded border">
                      <div className="text-muted">Available Offers</div>
                      <div className="fw-bold">{data.availableOffers}</div>
                    </div>
                  </div>
                  <div className="col-6 col-md-2">
                    <div className="p-2 bg-white rounded border">
                      <div className="text-muted">Active Allocations</div>
                      <div className="fw-bold">{data.activeAllocations}</div>
                    </div>
                  </div>
                  <div className="col-6 col-md-2">
                    <div className="p-2 bg-white rounded border">
                      <div className="text-muted">Overdue Tasks</div>
                      <div className="fw-bold text-danger">{data.overdueTasks}</div>
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>

          <DashboardAttentionPanel items={data.attentionItems} />

          <div className="row g-4 mb-4">
            <div className="col-12 col-lg-6">
              <div className="card shadow-sm h-100">
                <div className="card-header bg-white d-flex justify-content-between align-items-center">
                  <h2 className="h6 mb-0">Pending Partner Applications</h2>
                  <Link className="btn btn-link btn-sm p-0" to="/admin/organizations">
                    Review Queue
                  </Link>
                </div>
                <div className="card-body p-0">
                  {(data.pendingOrganizationPreviews || []).length === 0 ? (
                    <div className="p-3">
                      <DashboardEmptyState message="All partner organization applications are reviewed." />
                    </div>
                  ) : (
                    <ul className="list-group list-group-flush">
                      {data.pendingOrganizationPreviews.map((org) => (
                        <li key={org.id} className="list-group-item">
                          <div className="d-flex justify-content-between align-items-center gap-2">
                            <div>
                              <Link to={`/admin/organizations/${org.id}`} className="fw-semibold text-decoration-none">
                                {org.name}
                              </Link>
                              <div className="text-muted small">
                                {org.type} • Service Area: {org.serviceArea}
                              </div>
                            </div>
                            <StatusBadge status={org.verificationStatus} />
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </div>
            </div>

            <div className="col-12 col-lg-6">
              <div className="card shadow-sm h-100">
                <div className="card-header bg-white d-flex justify-content-between align-items-center">
                  <h2 className="h6 mb-0">Coordinators Needing Area Assignment</h2>
                  <Link className="btn btn-link btn-sm p-0" to="/admin/coordinators">
                    Manage Coordinators
                  </Link>
                </div>
                <div className="card-body p-0">
                  {unassignedCoordinatorList.length === 0 ? (
                    <div className="p-3">
                      <DashboardEmptyState message="All active Field Coordinators have assigned service areas." />
                    </div>
                  ) : (
                    <ul className="list-group list-group-flush">
                      {unassignedCoordinatorList.map((coord) => (
                        <li key={coord.id} className="list-group-item d-flex justify-content-between align-items-center">
                          <div>
                            <div className="fw-semibold">{coord.name}</div>
                            <div className="text-muted small">{coord.email}</div>
                          </div>
                          <span className="badge bg-warning text-dark">
                            Created {formatDashboardDateTime(coord.createdAt)}
                          </span>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </div>
            </div>
          </div>

          <DashboardActivityList activities={recentActivityList} />
        </>
      ) : null}
    </div>
  );
}
