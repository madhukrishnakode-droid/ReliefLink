import DashboardEmptyState from './DashboardEmptyState';

export default function DashboardChartCard({
  title,
  subtitle,
  isEmpty = false,
  emptyMessage = 'No data available yet.',
  footer = null,
  children
}) {
  return (
    <div className="card h-100 shadow-sm">
      <div className="card-body p-3 p-md-4 d-flex flex-column">
        <div className="mb-3">
          <h2 className="h6 mb-1">{title}</h2>
          {subtitle ? <p className="text-muted small mb-0">{subtitle}</p> : null}
        </div>
        <div className="flex-grow-1" style={{ minHeight: '240px' }}>
          {isEmpty ? <DashboardEmptyState message={emptyMessage} /> : children}
        </div>
        {footer ? <div className="mt-3 pt-2 border-top small text-muted">{footer}</div> : null}
      </div>
    </div>
  );
}
