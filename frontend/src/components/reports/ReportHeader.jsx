import { formatDashboardDateTime } from '../../utils/constants';
import ExportCSVButton from './ExportCSVButton';

export default function ReportHeader({
  title,
  subtitle,
  dateBasis,
  generatedAt,
  appliedFilters,
  exportType,
  exportConfig,
  exportDisabled = false,
  children
}) {
  const filterChips = [];
  if (appliedFilters?.from) {
    filterChips.push(`From: ${appliedFilters.from}`);
  }
  if (appliedFilters?.to) {
    filterChips.push(`To: ${appliedFilters.to}`);
  }
  if (appliedFilters?.category) {
    filterChips.push(`Category: ${appliedFilters.category}`);
  }
  if (appliedFilters?.area) {
    filterChips.push(`Area: ${appliedFilters.area}`);
  }
  if (appliedFilters?.status) {
    filterChips.push(`Status: ${appliedFilters.status}`);
  }
  if (appliedFilters?.unit) {
    filterChips.push(`Unit: ${appliedFilters.unit}`);
  }
  if (appliedFilters?.mode) {
    filterChips.push(`Mode: ${appliedFilters.mode}`);
  }

  return (
    <div className="card shadow-sm mb-4 border-0 bg-white">
      <div className="card-body p-3 p-md-4">
        <div className="d-flex flex-wrap justify-content-between align-items-start gap-3">
          <div>
            <h1 className="h4 mb-1">{title}</h1>
            {subtitle ? <p className="text-muted small mb-1">{subtitle}</p> : null}
            {dateBasis ? (
              <p className="text-muted small mb-1">
                <strong>Date basis:</strong> {dateBasis}
              </p>
            ) : null}
            <p className="text-muted small mb-0">
              Non-emergency humanitarian coordination analytics. Generated:{' '}
              <strong>{generatedAt ? formatDashboardDateTime(generatedAt) : '—'}</strong>
            </p>
            {filterChips.length > 0 ? (
              <div className="d-flex flex-wrap gap-1 mt-2" data-testid="applied-filter-chips">
                {filterChips.map((chip) => (
                  <span key={chip} className="badge bg-light text-dark border">
                    {chip}
                  </span>
                ))}
              </div>
            ) : null}
          </div>
          <div className="d-flex flex-wrap align-items-center gap-2">
            {children}
            {exportType ? (
              <ExportCSVButton
                reportType={exportType}
                filters={appliedFilters}
                exportConfig={exportConfig}
                disabled={exportDisabled}
              />
            ) : null}
          </div>
        </div>
      </div>
    </div>
  );
}
