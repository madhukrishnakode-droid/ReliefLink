import { Link } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth';
import { getDashboardPathForRole } from '../../utils/constants';

export default function Unauthorized() {
  const { isAuthenticated, role } = useAuth();

  return (
    <div className="row justify-content-center">
      <div className="col-md-7 col-lg-6">
        <div className="card shadow-sm border-danger">
          <div className="card-body p-4 text-center">
            <h1 className="h4 text-danger mb-2">Access Denied (403)</h1>
            <p className="text-muted mb-4">
              You do not have permission to view this page with your current role.
            </p>
            {isAuthenticated ? (
              <Link className="btn btn-primary" to={getDashboardPathForRole(role)}>
                Return to My Dashboard
              </Link>
            ) : (
              <Link className="btn btn-primary" to="/login">
                Go to Login
              </Link>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
