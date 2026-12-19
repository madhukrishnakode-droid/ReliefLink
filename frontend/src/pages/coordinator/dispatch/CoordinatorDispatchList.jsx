import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getCoordinatorDispatches } from '../../../api/dispatchApi';
import { getVolunteers } from '../../../api/volunteerApi';
import DispatchStatusBadge from '../../../components/DispatchStatusBadge';
import { DistributionTabs } from '../../../components/layout/WorkspaceTabs';
import { DISPATCH_STATUSES, RESOURCE_CATEGORIES } from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorDispatchList() {
  const [searchParams] = useSearchParams();
  const initialVolunteerId = searchParams.get('volunteerId') || '';

  const [filters, setFilters] = useState(() => ({
    search: searchParams.get('search') || '',
    volunteerId: initialVolunteerId,
    status: searchParams.get('status') || '',
    category: searchParams.get('category') || '',
    area: searchParams.get('area') || '',
    overdue: searchParams.get('overdue') || '',
    sort: 'plannedDeliveryAt,asc',
    page: 0,
    size: 10
  }));
  const [pageData, setPageData] = useState(null);
  const [volunteers, setVolunteers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  useEffect(() => {
    getVolunteers({ size: 50 })
      .then((res) => setVolunteers(res?.content || []))
      .catch(() => setVolunteers([]));
  }, []);

  const loadDispatches = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getCoordinatorDispatches(filters);
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load dispatch tasks.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadDispatches();
  }, [loadDispatches]);

  const handleFilterChange = (field) => (event) => {
    setFilters((prev) => ({
      ...prev,
      [field]: event.target.value,
      page: 0
    }));
  };

  const handleReset = () => {
    setFilters({
      search: '',
      volunteerId: '',
      status: '',
      category: '',
      area: '',
      overdue: '',
      sort: 'plannedDeliveryAt,asc',
      page: 0,
      size: 10
    });
  };

  const tasks = pageData?.content || [];

  return (
    <>
      <DistributionTabs />
      <div className="card shadow-sm border-0">
        <div className="card-body p-4">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
            <div>
              <h1 className="h4 mb-1">Distribution Tasks</h1>
              <p className="text-muted small mb-0">
                Coordinate volunteer assignments, pickup/delivery schedules, and field distribution tasks.
            </p>
          </div>
          <div className="d-flex gap-2">
            <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/volunteers">
              Volunteers
            </Link>
            <Link className="btn btn-primary btn-sm" to="/coordinator/dispatch/create">
              Create Dispatch
            </Link>
          </div>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="coord-dispatch-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="coord-dispatch-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Dispatch ID, allocation, resource, volunteer"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-2">
            <label htmlFor="coord-dispatch-volunteer" className="form-label small mb-1">
              Volunteer
            </label>
            <select
              id="coord-dispatch-volunteer"
              className="form-select form-select-sm"
              value={filters.volunteerId}
              onChange={handleFilterChange('volunteerId')}
            >
              <option value="">All Volunteers</option>
              {volunteers.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.name} (#{v.id})
                </option>
              ))}
            </select>
          </div>
          <div className="col-md-2">
            <label htmlFor="coord-dispatch-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="coord-dispatch-status"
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
          <div className="col-md-2">
            <label htmlFor="coord-dispatch-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="coord-dispatch-category"
              className="form-select form-select-sm"
              value={filters.category}
              onChange={handleFilterChange('category')}
            >
              <option value="">All Categories</option>
              {RESOURCE_CATEGORIES.map((cat) => (
                <option key={cat} value={cat}>
                  {cat}
                </option>
              ))}
            </select>
          </div>
          <div className="col-md-2">
            <label htmlFor="coord-dispatch-overdue" className="form-label small mb-1">
              Overdue
            </label>
            <select
              id="coord-dispatch-overdue"
              className="form-select form-select-sm"
              value={filters.overdue}
              onChange={handleFilterChange('overdue')}
            >
              <option value="">All Tasks</option>
              <option value="true">Overdue Only</option>
              <option value="false">On Schedule</option>
            </select>
          </div>
          <div className="col-md-1 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={handleReset}
            >
              Reset
            </button>
          </div>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="coord-dispatch-area" className="form-label small mb-1">
              Area
            </label>
            <input
              id="coord-dispatch-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Pickup or delivery area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>
          <div className="col-md-3">
            <label htmlFor="coord-dispatch-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="coord-dispatch-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="plannedDeliveryAt,asc">Planned Delivery (Soonest)</option>
              <option value="plannedPickupAt,asc">Planned Pickup (Soonest)</option>
              <option value="assignedAt,desc">Recently Assigned</option>
              <option value="createdAt,desc">Newest First</option>
            </select>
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
              <span className="visually-hidden">Loading dispatch tasks...</span>
            </div>
          </div>
        ) : tasks.length === 0 ? (
          <div className="alert alert-info mb-0">No dispatch tasks matched your filters.</div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>Dispatch</th>
                    <th>Resource &amp; Qty</th>
                    <th>Partner</th>
                    <th>Volunteer</th>
                    <th>Pickup &rarr; Delivery</th>
                    <th>Planned Delivery</th>
                    <th>Status</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {tasks.map((task) => (
                    <tr key={task.id} className={task.overdue ? 'table-warning' : ''}>
                      <td>
                        <div className="fw-medium">#{task.id}</div>
                        <div className="small text-muted">Alloc #{task.allocationId}</div>
                      </td>
                      <td>
                        <div>{task.resourceName}</div>
                        <div className="small text-muted">
                          {task.allocatedQty} {task.unit} &middot; {task.category}
                        </div>
                      </td>
                      <td>{task.partnerName}</td>
                      <td>{task.volunteerName || 'Unassigned'}</td>
                      <td>
                        <div className="small">
                          <strong>From:</strong> {task.pickupArea}
                        </div>
                        <div className="small">
                          <strong>To:</strong> {task.deliveryArea}
                        </div>
                      </td>
                      <td>{formatDateTime(task.plannedDeliveryAt)}</td>
                      <td>
                        <DispatchStatusBadge status={task.status} overdue={task.overdue} />
                      </td>
                      <td>
                        <div className="d-flex flex-wrap gap-1">
                          <Link className="btn btn-sm btn-outline-primary" to={`/coordinator/dispatch/${task.id}`}>
                            View Details
                          </Link>
                          <Link className="btn btn-sm btn-primary" to={`/tracking/${task.id}`}>
                            Track Delivery
                          </Link>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {pageData && (
              <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
                <span className="small text-muted">
                  Page {pageData.page + 1} of {Math.max(1, pageData.totalPages)} ({pageData.totalElements} dispatch task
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
    </>
  );
}
