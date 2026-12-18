import { Link } from 'react-router-dom';
import { APP_NAME } from '../utils/constants';

export default function Navbar() {
  return (
    <nav className="navbar navbar-expand-lg navbar-dark bg-dark">
      <div className="container">
        <Link className="navbar-brand fw-semibold" to="/">
          {APP_NAME}
        </Link>
        <span className="navbar-text text-light small">
          Disaster Resource Coordination Platform
        </span>
      </div>
    </nav>
  );
}
