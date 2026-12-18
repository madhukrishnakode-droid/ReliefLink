import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getMyTasks } from '../../api/volunteerApi';
import DispatchStatusBadge from '../../components/DispatchStatusBadge';
import { DISPATCH_STATUSES } from '../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function VolunteerTasksList() {
  const [searchParams] = useSearchParams();
  const [filters, setFilters] = useState(() => ({
    search: searchParams.get('search') || '',
    status: searchParams.get('status') || '',
    plannedDate: searchParams.get('plannedDate') || '',
    overdue: searchParams.get('overdue') || '',
    upcoming: searchParams.get('upcoming') === 'true',
    sort: 'priority',
    page: 0,
    size: 10
  }));
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadTasks = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getMyTasks(filters);
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load assigned dispatch tasks.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadTasks();
  }, [loadTasks]);

  const handleFilterChange = (field) => (event) => {
    setFilters((prev) => ({
      ...prev,
      [field]: event.target.value,
      page: 0
    }));
  };

  const tasks = pageData?.content || [];

  return (
    <div className="card shadow-sm">
      <div className="card-body p-3 p-md-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">My Distribution Tasks</h1>
            <p className="text-muted small mb-0">
              Review assigned humanitarian pickups and deliveries, check schedules, and accept or decline assignments.
            </p>
          </div>
          <Link to="/volunteer/history" className="btn btn-outline-secondary btn-sm">
            Delivery History
          </Link>
        </div>

        <div className="rl-workspace-tabs mb-3" role="tablist" aria-label="Task queue tabs">
          {[
            { label: 'All Active & Assigned', status: '' },
            { label: 'New Assignments', status: 'ASSIGNED' },
            { label: 'Accepted', status: 'ACCEPTED' },
            { label: 'In Transit', status: 'PICKED_UP' },
            { label: 'Awaiting Verification', status: 'DELIVERED' }
          ].map((tab) => (
            <button
              key={tab.label}
              type="button"
              role="tab"
              aria-selected={filters.status === tab.status}
              className={`btn btn-sm border-0 rl-workspace-tab${filters.status === tab.status ? ' active' : ''}`}
              onClick={() => setFilters((prev) => ({ ...prev, status: tab.status, page: 0 }))}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="row g-2 mb-3">
          <div className="col-12 col-md-3">
            <label htmlFor="vol-task-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="vol-task-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Task ID or resource name"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-6 col-md-2">
            <label htmlFor="vol-task-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="vol-task-status"
              className="form-select form-select-sm"
              value={filters.status}
              onChange={handleFilterChange('status')}
            >
              <option value="">All Statuses</option>
              {Object.values(DISPATCH_STATUSES).map((st) => (
                <option key={st} value={st}>
                  {st}
                </option>
              ))}
            </select>
          </div>
          <div className="col-6 col-md-2">
            <label htmlFor="vol-task-date" className="form-label small mb-1">
              Planned Date
            </label>
            <input
              id="vol-task-date"
              type="date"
              className="form-control form-control-sm"
              value={filters.plannedDate}
              onChange={handleFilterChange('plannedDate')}
            />
          </div>
          <div className="col-6 col-md-2">
            <label htmlFor="vol-task-overdue" className="form-label small mb-1">
              Schedule
            </label>
            <select
              id="vol-task-overdue"
              className="form-select form-select-sm"
              value={filters.overdue}
              onChange={handleFilterChange('overdue')}
            >
              <option value="">All</option>
              <option value="true">Overdue Only</option>
              <option value="false">On Time</option>
            </select>
          </div>
          <div className="col-6 col-md-2">
            <label htmlFor="vol-task-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="vol-task-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="priority">Action Required First</option>
              <option value="plannedDeliveryAt,asc">Planned Delivery (Soonest)</option>
              <option value="assignedAt,desc">Recently Assigned</option>
            </select>
          </div>
          <div className="col-12 col-md-1 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={() =>
                setFilters({
                  search: '',
                  status: '',
                  plannedDate: '',
                  overdue: '',
                  sort: 'priority',
                  page: 0,
                  size: 10
                })
              }
            >
              Reset
            </button>
          </div>
        </div>

        {apiError && (
          <div className="alert alert-danger" role="alert">
            {apiError}
          </div>
        )}

        {loading ? (
          <div className="d-flex justify-content-center py-4">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading assigned tasks...</span>
            </div>
          </div>
        ) : tasks.length === 0 ? (
          <div className="alert alert-info mb-0">No dispatch tasks matched your filters.</div>
        ) : (
          <>
            <div className="row g-3">
              {tasks.map((task) => (
                <div key={task.id} className="col-12 col-md-6">
                  <div className={`card h-100 ${task.overdue ? 'border-warning' : ''}`}>
                    <div className="card-body">
                      <div className="d-flex justify-content-between align-items-start gap-2 mb-2">
                        <div>
                          <h2 className="h6 mb-0">
                            Task #{task.id}: {task.resourceName}
                          </h2>
                          <div className="small text-muted">
                            {task.allocatedQty} {task.unit} &middot; {task.partnerName}
                          </div>
                        </div>
                        <DispatchStatusBadge status={task.status} overdue={task.overdue} />
                      </div>
                      <div className="small mb-2">
                        <div>
                          <strong>Pickup Area:</strong> {task.pickupArea} ({formatDateTime(task.plannedPickupAt)})
                        </div>
                        <div>
                          <strong>Delivery Area:</strong> {task.deliveryArea} ({formatDateTime(task.plannedDeliveryAt)})
                        </div>
                        <div className="text-muted">Assigned: {formatDateTime(task.assignedAt)}</div>
                      </div>
                      <Link className="btn btn-sm btn-outline-primary" to={`/volunteer/tasks/${task.id}`}>
                        View Details
                      </Link>
                    </div>
                  </div>
                </div>
              ))}
            </div>

            {pageData && (
              <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
                <span className="small text-muted">
                  Page {pageData.page + 1} of {Math.max(1, pageData.totalPages)} ({pageData.totalElements} task
                  {pageData.totalElements === 1 ? '' : 's'})
                </span>
                <div className="d-flex gap-2">
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    disabled={pageData.first}
                    onClick={() => setFilters((prev) => ({ ...prev, page: Math.max(0, prev.page - 1) }))}
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    disabled={pageData.last}
                    onClick={() => setFilters((prev) => ({ ...prev, page: prev.page + 1 }))}
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}
