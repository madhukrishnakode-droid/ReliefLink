import { Link } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth';
import { ROLES, getDashboardPathForRole, getRoleLabel } from '../../utils/constants';

export default function UserProfilePage() {
  const { user, role, assignedAreas, active } = useAuth();

  return (
    <div className="row justify-content-center">
      <div className="col-lg-8">
        <div className="card shadow-sm border-0">
          <div className="card-body p-4">
            <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4">
              <div>
                <h1 className="h4 mb-1">My Profile</h1>
                <p className="text-muted small mb-0">
                  Account identity, role permissions, and assigned operational scope.
                </p>
              </div>
              <Link className="btn btn-outline-primary btn-sm" to={getDashboardPathForRole(role)}>
                Back to Overview
              </Link>
            </div>

            <div className="row g-3">
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Full Name</div>
                  <div className="fw-semibold">{user?.name || '—'}</div>
                </div>
              </div>
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Email Address</div>
                  <div className="fw-semibold">{user?.email || '—'}</div>
                </div>
              </div>
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Role</div>
                  <div>
                    <span className="badge bg-primary">{getRoleLabel(role)}</span>
                  </div>
                </div>
              </div>
              <div className="col-sm-6">
                <div className="p-3 bg-light rounded">
                  <div className="text-muted small">Account Status</div>
                  <div>
                    <span className={`badge ${active ? 'bg-success' : 'bg-danger'}`}>
                      {active ? 'Active' : 'Inactive'}
                    </span>
                  </div>
                </div>
              </div>
            </div>

            {role === ROLES.COORDINATOR && (
              <div className="mt-4 pt-3 border-top">
                <h2 className="h6 mb-2">Assigned Service Areas</h2>
                {assignedAreas.length > 0 ? (
                  <div className="d-flex flex-wrap gap-2">
                    {assignedAreas.map((area) => (
                      <span key={area} className="badge bg-info text-dark fs-6 fw-normal px-3 py-2">
                        {area}
                      </span>
                    ))}
                  </div>
                ) : (
                  <div className="alert alert-warning mb-0 small">
                    No service areas are assigned to your Field Coordinator account yet. Contact an
                    Administrator to assign service areas before recording needs or managing
                    distributions.
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
