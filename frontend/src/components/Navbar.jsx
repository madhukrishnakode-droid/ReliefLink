import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { APP_NAME, ROLES, getDashboardPathForRole } from '../utils/constants';
import NotificationBell from './notifications/NotificationBell';

export default function Navbar() {
  const { isAuthenticated, user, role, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <nav className="navbar navbar-expand-lg navbar-dark bg-dark">
      <div className="container">
        <Link className="navbar-brand fw-semibold" to="/">
          {APP_NAME}
        </Link>
        <div className="d-flex flex-wrap align-items-center gap-2 ms-auto">
          {isAuthenticated ? (
            <>
              <span className="navbar-text text-light small mb-0 me-1">
                {user?.name} <span className="badge bg-secondary ms-1">{role}</span>
              </span>
              <Link className="btn btn-outline-light btn-sm" to={getDashboardPathForRole(role)}>
                Dashboard
              </Link>
              {role === ROLES.PARTNER && (
                <>
                  <Link className="btn btn-outline-info btn-sm" to="/partner/organization">
                    My Organization
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/partner/offers">
                    My Resource Offers
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/partner/allocations">
                    My Allocations
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/partner/contributions">
                    My Contributions
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/partner/reports">
                    My Reports
                  </Link>
                </>
              )}
              {role === ROLES.COORDINATOR && (
                <>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/partners">
                    Partner Organizations
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/needs">
                    Community Needs
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/offers">
                    Resource Offers
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/matching">
                    Resource Matching
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/allocations">
                    Allocations
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/dispatch">
                    Dispatch Management
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/volunteers">
                    Volunteers
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/deliveries">
                    Delivery Verification
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/reports">
                    Reports &amp; Analytics
                  </Link>
                  <Link className="btn btn-outline-info btn-sm" to="/coordinator/audit">
                    Audit History
                  </Link>
                </>
              )}
              {role === ROLES.VOLUNTEER && (
                <Link className="btn btn-outline-info btn-sm" to="/volunteer/tasks">
                  My Tasks
                </Link>
              )}
              <NotificationBell />
              <button type="button" className="btn btn-danger btn-sm" onClick={handleLogout}>
                Logout
              </button>
            </>
          ) : (
            <>
              <Link className="btn btn-outline-light btn-sm" to="/login">
                Login
              </Link>
              <Link className="btn btn-primary btn-sm" to="/register">
                Register
              </Link>
            </>
          )}
        </div>
      </div>
    </nav>
  );
}
