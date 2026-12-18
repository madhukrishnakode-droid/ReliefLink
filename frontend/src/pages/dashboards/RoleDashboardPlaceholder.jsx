import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth';
import { ROLES } from '../../utils/constants';

export default function RoleDashboardPlaceholder({ expectedRole }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const activeRole = user?.role || expectedRole;

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="row justify-content-center">
      <div className="col-lg-8">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h1 className="h4 mb-2">Welcome to ReliefLink</h1>
            <p className="text-muted mb-3">
              Temporary role landing view. Full dashboards will be implemented in Module 9.
            </p>
            <div className="mb-4">
              <div>
                <strong>User:</strong> {user?.name}
              </div>
              <div>
                <strong>Role:</strong> {activeRole}
              </div>
            </div>
            <div className="d-flex flex-wrap gap-2">
              {activeRole === ROLES.PARTNER && (
                <>
                  <Link className="btn btn-primary" to="/partner/organization">
                    My Organization
                  </Link>
                  <Link className="btn btn-outline-primary" to="/partner/offers">
                    My Resource Offers
                  </Link>
                  <Link className="btn btn-outline-primary" to="/partner/allocations">
                    My Allocations
                  </Link>
                  <Link className="btn btn-outline-success" to="/partner/contributions">
                    My Contributions
                  </Link>
                </>
              )}
              {activeRole === ROLES.COORDINATOR && (
                <>
                  <Link className="btn btn-primary" to="/coordinator/partners">
                    Partner Organizations
                  </Link>
                  <Link className="btn btn-outline-primary" to="/coordinator/needs">
                    Community Needs
                  </Link>
                  <Link className="btn btn-outline-primary" to="/coordinator/offers">
                    Resource Offers
                  </Link>
                  <Link className="btn btn-outline-success" to="/coordinator/matching">
                    Resource Matching
                  </Link>
                  <Link className="btn btn-outline-primary" to="/coordinator/allocations">
                    Allocations
                  </Link>
                  <Link className="btn btn-outline-primary" to="/coordinator/dispatch">
                    Dispatch Management
                  </Link>
                  <Link className="btn btn-outline-primary" to="/coordinator/volunteers">
                    Volunteers
                  </Link>
                  <Link className="btn btn-outline-success" to="/coordinator/deliveries">
                    Delivery Verification
                  </Link>
                </>
              )}
              {activeRole === ROLES.VOLUNTEER && (
                <Link className="btn btn-primary" to="/volunteer/tasks">
                  My Tasks
                </Link>
              )}
              <button type="button" className="btn btn-outline-danger" onClick={handleLogout}>
                Logout
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
