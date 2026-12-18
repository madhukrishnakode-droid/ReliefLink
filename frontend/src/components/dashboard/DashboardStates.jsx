export function DashboardLoadingSkeleton() {
  return (
    <div data-testid="dashboard-loading-skeleton">
      <div className="row g-3 mb-4">
        {[1, 2, 3, 4, 5, 6].map((idx) => (
          <div className="col-12 col-sm-6 col-lg-4 col-xl-2" key={idx}>
            <div className="card shadow-sm h-100">
              <div className="card-body placeholder-glow">
                <span className="placeholder col-7 mb-2 d-block" />
                <span className="placeholder col-4 placeholder-lg d-block" />
              </div>
            </div>
          </div>
        ))}
      </div>
      <div className="row g-3">
        <div className="col-12 col-lg-6">
          <div className="card shadow-sm" style={{ minHeight: '220px' }}>
            <div className="card-body placeholder-glow">
              <span className="placeholder col-5 mb-3 d-block" />
              <span className="placeholder col-12 d-block" style={{ height: '140px' }} />
            </div>
          </div>
        </div>
        <div className="col-12 col-lg-6">
          <div className="card shadow-sm" style={{ minHeight: '220px' }}>
            <div className="card-body placeholder-glow">
              <span className="placeholder col-5 mb-3 d-block" />
              <span className="placeholder col-12 d-block" style={{ height: '140px' }} />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export function DashboardErrorState({ message, onRetry }) {
  return (
    <div className="alert alert-danger d-flex flex-wrap justify-content-between align-items-center gap-2" role="alert">
      <span>{message || 'Failed to load dashboard data.'}</span>
      {onRetry ? (
        <button type="button" className="btn btn-outline-danger btn-sm" onClick={onRetry}>
          Retry
        </button>
      ) : null}
    </div>
  );
}
