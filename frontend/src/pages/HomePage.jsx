import { useEffect, useState } from 'react';
import { fetchHealthStatus } from '../api/healthApi';

export default function HomePage() {
  const [health, setHealth] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    fetchHealthStatus()
      .then((data) => {
        if (active) {
          setHealth(data);
          setError('');
        }
      })
      .catch(() => {
        if (active) {
          setError('Unable to reach backend API at this time.');
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="row justify-content-center">
      <div className="col-lg-8">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h1 className="h4 mb-2">ReliefLink Foundation</h1>
            <p className="text-muted mb-4">
              Module 1: Project Foundation is initialized. Backend connectivity status is shown below.
            </p>

            {loading && <div className="alert alert-secondary mb-0">Checking backend connectivity...</div>}

            {!loading && error && <div className="alert alert-warning mb-0">{error}</div>}

            {!loading && health && (
              <div className="alert alert-success mb-0">
                <div>
                  <strong>Backend Status:</strong> {health.status}
                </div>
                <div>
                  <strong>Application:</strong> {health.application}
                </div>
                <div>
                  <strong>Timestamp:</strong> {health.timestamp}
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
