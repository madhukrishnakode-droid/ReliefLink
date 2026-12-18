import DashboardEmptyState from '../dashboard/DashboardEmptyState';

export function ReportPagination({ page = 0, totalPages = 0, totalElements = 0, onPageChange }) {
  if (totalPages <= 1 && totalElements === 0) {
    return null;
  }
  return (
    <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
      <span className="text-muted small">
        Page {page + 1} of {Math.max(1, totalPages)} ({totalElements} matching records)
      </span>
      <div className="btn-group btn-group-sm">
        <button
          type="button"
          className="btn btn-outline-secondary"
          disabled={page <= 0}
          onClick={() => onPageChange(page - 1)}
        >
          Previous
        </button>
        <button
          type="button"
          className="btn btn-outline-secondary"
          disabled={page + 1 >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Next
        </button>
      </div>
    </div>
  );
}

export default function ReportTable({
  title,
  columns = [],
  rows = [],
  sort,
  onSortChange,
  emptyMessage = 'No matching report records found.',
  page = 0,
  totalPages = 0,
  totalElements = 0,
  onPageChange,
  unitSummaries = []
}) {
  const [sortField, sortDir] = (sort || '').split(',');

  return (
    <div className="card shadow-sm mb-4">
      <div className="card-body p-3 p-md-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <h2 className="h6 mb-0">{title}</h2>
          {unitSummaries.length > 0 ? (
            <div className="d-flex flex-wrap gap-1">
              {unitSummaries.map((u, idx) => (
                <span key={`${u.category}-${u.unit}-${idx}`} className="badge bg-light text-dark border">
                  {u.category} ({u.unit}): Verified {u.verifiedDeliveredQuantity ?? 0}
                  {u.requiredQuantity !== undefined && u.requiredQuantity !== null
                    ? ` / Req ${u.requiredQuantity}`
                    : ''}
                  {u.offeredQuantity !== undefined && u.offeredQuantity !== null
                    ? ` / Off ${u.offeredQuantity}`
                    : ''}
                </span>
              ))}
            </div>
          ) : null}
        </div>

        {rows.length === 0 ? (
          <DashboardEmptyState message={emptyMessage} />
        ) : (
          <div className="table-responsive">
            <table className="table table-sm table-hover align-middle mb-0">
              <thead className="table-light">
                <tr>
                  {columns.map((col) => (
                    <th key={col.key}>
                      {col.sortKey && onSortChange ? (
                        <button
                          type="button"
                          className="btn btn-link btn-sm p-0 text-decoration-none text-dark fw-semibold"
                          onClick={() => {
                            const nextDir =
                              sortField === col.sortKey && sortDir === 'desc' ? 'asc' : 'desc';
                            onSortChange(`${col.sortKey},${nextDir}`);
                          }}
                        >
                          {col.label}{' '}
                          {sortField === col.sortKey ? (sortDir === 'asc' ? '↑' : '↓') : ''}
                        </button>
                      ) : (
                        col.label
                      )}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {rows.map((row, idx) => (
                  <tr key={row.id || row.needId || row.offerId || row.allocationId || row.dispatchId || row.organizationId || row.volunteerId || row.category || row.area || idx}>
                    {columns.map((col) => (
                      <td key={col.key}>{col.render ? col.render(row) : row[col.key] ?? '—'}</td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {onPageChange ? (
          <ReportPagination
            page={page}
            totalPages={totalPages}
            totalElements={totalElements}
            onPageChange={onPageChange}
          />
        ) : null}
      </div>
    </div>
  );
}
