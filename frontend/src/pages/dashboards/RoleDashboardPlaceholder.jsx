import { useNavigate } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth';

export default function RoleDashboardPlaceholder({ expectedRole }) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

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
              Temporary landing view for Module 2 authentication verification.
            </p>
            <div className="mb-4">
              <div>
                <strong>User:</strong> {user?.name}
              </div>
              <div>
                <strong>Role:</strong> {user?.role || expectedRole}
              </div>
            </div>
            <button type="button" className="btn btn-outline-danger" onClick={handleLogout}>
              Logout
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
