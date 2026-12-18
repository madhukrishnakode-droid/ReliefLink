import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { APP_NAME, getDashboardPathForRole } from '../utils/constants';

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
        <div className="d-flex align-items-center gap-3 ms-auto">
          {isAuthenticated ? (
            <>
              <span className="navbar-text text-light small mb-0">
                {user?.name} <span className="badge bg-secondary ms-1">{role}</span>
              </span>
              <Link className="btn btn-outline-light btn-sm" to={getDashboardPathForRole(role)}>
                Dashboard
              </Link>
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
