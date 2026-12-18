import { Link } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { getDashboardPathForRole } from '../utils/constants';

export default function NotFoundPage() {
  const { isAuthenticated, role, loading } = useAuth();

  if (loading) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading page...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="row justify-content-center">
      <div className="col-md-7 col-lg-6">
        <div className="card shadow-sm border-warning">
          <div className="card-body p-4 text-center">
            <h1 className="h4 text-dark mb-2">Page Not Found (404)</h1>
            <p className="text-muted mb-4">
              The ReliefLink page or resource you requested does not exist or may have moved.
            </p>
            <div className="d-flex flex-wrap justify-content-center gap-2">
              <Link className="btn btn-outline-secondary" to="/">
                Return Home
              </Link>
              {isAuthenticated && (
                <Link className="btn btn-primary" to={getDashboardPathForRole(role)}>
                  Go to My Dashboard
                </Link>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
