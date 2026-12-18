import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getMyTasks } from '../../api/volunteerApi';
import DispatchStatusBadge from '../../components/DispatchStatusBadge';
import { formatDashboardDateTime } from '../../utils/constants';

const HISTORY_TABS = [
  { key: 'CONFIRMED', label: 'Verified Deliveries' },
  { key: 'DELIVERED', label: 'Awaiting Verification' },
  { key: 'DECLINED', label: 'Declined' },
  { key: 'CANCELLED', label: 'Cancelled' }
];

export default function VolunteerHistoryPage() {
  const [statusTab, setStatusTab] = useState('CONFIRMED');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadHistory = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getMyTasks({
        status: statusTab,
        search,
        page,
        size: 10,
        sort: 'plannedDeliveryAt,desc'
      });
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load delivery history.');
    } finally {
      setLoading(false);
    }
  }, [statusTab, search, page]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  const tasks = pageData?.content || [];

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Delivery History</h1>
            <p className="text-muted small mb-0">
              Review your completed verified deliveries and past distribution assignments.
            </p>
          </div>
          <Link to="/volunteer/tasks" className="btn btn-outline-primary btn-sm">
            Active Tasks
          </Link>
        </div>

        <div className="rl-workspace-tabs" role="tablist" aria-label="Delivery history status filter">
          {HISTORY_TABS.map((t) => (
            <button
              key={t.key}
              type="button"
              role="tab"
              aria-selected={statusTab === t.key}
              className={`btn btn-sm border-0 rl-workspace-tab${statusTab === t.key ? ' active' : ''}`}
              onClick={() => {
                setStatusTab(t.key);
                setPage(0);
              }}
            >
              {t.label}
            </button>
          ))}
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-5">
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search by task ID or resource..."
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
            />
          </div>
        </div>

        {apiError && <div className="alert alert-danger py-2 small">{apiError}</div>}

        {loading ? (
          <div className="text-center py-4 text-muted">Loading delivery history...</div>
        ) : tasks.length === 0 ? (
          <div className="alert alert-light border text-muted mb-0">
            No distribution records found in this status.
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th>Task</th>
                  <th>Resource</th>
                  <th>Pickup → Delivery Area</th>
                  <th>Scheduled Delivery</th>
                  <th>Status</th>
                  <th className="text-end">Details</th>
                </tr>
              </thead>
              <tbody>
                {tasks.map((task) => (
                  <tr key={task.id}>
                    <td className="fw-semibold">#{task.id}</td>
                    <td>
                      {task.resourceName} ({task.allocatedQty} {task.unit})
                    </td>
                    <td className="small text-muted">
                      {task.pickupArea} → {task.deliveryArea}
                    </td>
                    <td className="small text-muted">{formatDashboardDateTime(task.plannedDeliveryAt)}</td>
                    <td>
                      <DispatchStatusBadge status={task.status} />
                    </td>
                    <td className="text-end">
                      <Link className="btn btn-outline-primary btn-sm" to={`/volunteer/tasks/${task.id}`}>
                        View
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {pageData && pageData.totalPages > 1 && (
          <div className="d-flex justify-content-between align-items-center mt-3">
            <span className="small text-muted">
              Page {pageData.page + 1} of {pageData.totalPages} ({pageData.totalElements} records)
            </span>
            <div className="btn-group btn-group-sm">
              <button
                type="button"
                className="btn btn-outline-secondary"
                disabled={pageData.first}
                onClick={() => setPage((p) => p - 1)}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-outline-secondary"
                disabled={pageData.last}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
