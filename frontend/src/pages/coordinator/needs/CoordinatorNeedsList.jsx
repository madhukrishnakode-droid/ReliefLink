import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getNeeds } from '../../../api/needApi';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';
import {
  NEED_STATUSES,
  RESOURCE_CATEGORIES,
  URGENCY_LEVELS
} from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorNeedsList() {
  const [searchParams] = useSearchParams();
  const [needs, setNeeds] = useState([]);
  const [pageInfo, setPageInfo] = useState({
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true
  });
  const [filters, setFilters] = useState(() => ({
    search: searchParams.get('search') || '',
    category: searchParams.get('category') || '',
    urgency: searchParams.get('urgency') || '',
    status: searchParams.get('status') || '',
    activeOnly: searchParams.get('activeOnly') === 'true',
    area: searchParams.get('area') || '',
    from: '',
    to: '',
    sort: 'createdAt,desc',
    page: 0,
    size: 10
  }));
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadNeeds = useCallback(async (query) => {
    setLoading(true);
    setApiError('');
    try {
      const params = {
        ...query,
        from: query.from ? `${query.from}T00:00:00` : '',
        to: query.to ? `${query.to}T23:59:59` : ''
      };
      const data = await getNeeds(params);
      setNeeds(data.content || []);
      setPageInfo({
        page: data.page ?? 0,
        size: data.size ?? 10,
        totalElements: data.totalElements ?? 0,
        totalPages: data.totalPages ?? 0,
        first: Boolean(data.first),
        last: Boolean(data.last)
      });
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load community needs.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadNeeds(filters);
  }, [filters, loadNeeds]);

  const handleFilterChange = (field) => (event) => {
    const value = event.target.value;
    setFilters((prev) => ({
      ...prev,
      [field]: value,
      page: 0
    }));
  };

  const handleReset = () => {
    setFilters({
      search: '',
      category: '',
      urgency: '',
      status: '',
      activeOnly: false,
      area: '',
      from: '',
      to: '',
      sort: 'createdAt,desc',
      page: 0,
      size: 10
    });
  };

  return (
    <div className="card shadow-sm">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Community Needs</h1>
            <p className="text-muted small mb-0">
              Record, prioritize, verify, and manage non-emergency community resource needs.
            </p>
          </div>
          <div className="d-flex align-items-center gap-2">
            <span className="badge bg-secondary">{pageInfo.totalElements} total</span>
            <Link to="/coordinator/needs/create" className="btn btn-primary btn-sm">
              Add Need
            </Link>
          </div>
        </div>

        <div className="alert alert-warning small" role="note">
          ReliefLink coordinates non-emergency humanitarian resources only. Immediate life or
          safety threats must be directed to official emergency services.
        </div>

        {apiError && (
          <div className="alert alert-danger" role="alert">
            {apiError}
          </div>
        )}

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="needs-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="needs-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Need ID, area, or description"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>

          <div className="col-md-2">
            <label htmlFor="needs-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="needs-category"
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
            <label htmlFor="needs-urgency" className="form-label small mb-1">
              Urgency
            </label>
            <select
              id="needs-urgency"
              className="form-select form-select-sm"
              value={filters.urgency}
              onChange={handleFilterChange('urgency')}
            >
              <option value="">All Urgencies</option>
              {URGENCY_LEVELS.map((level) => (
                <option key={level} value={level}>
                  {level}
                </option>
              ))}
            </select>
          </div>

          <div className="col-md-2">
            <label htmlFor="needs-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="needs-status"
              className="form-select form-select-sm"
              value={filters.status}
              onChange={handleFilterChange('status')}
            >
              <option value="">All Statuses</option>
              {Object.values(NEED_STATUSES).map((status) => (
                <option key={status} value={status}>
                  {status}
                </option>
              ))}
            </select>
          </div>

          <div className="col-md-3">
            <label htmlFor="needs-area" className="form-label small mb-1">
              Area
            </label>
            <input
              id="needs-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Filter by area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>

          <div className="col-md-3">
            <label htmlFor="needs-from" className="form-label small mb-1">
              Created From
            </label>
            <input
              id="needs-from"
              type="date"
              className="form-control form-control-sm"
              value={filters.from}
              onChange={handleFilterChange('from')}
            />
          </div>

          <div className="col-md-3">
            <label htmlFor="needs-to" className="form-label small mb-1">
              Created To
            </label>
            <input
              id="needs-to"
              type="date"
              className="form-control form-control-sm"
              value={filters.to}
              onChange={handleFilterChange('to')}
            />
          </div>

          <div className="col-md-4">
            <label htmlFor="needs-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="needs-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="createdAt,desc">Newest First</option>
              <option value="createdAt,asc">Oldest First</option>
              <option value="urgency,desc">Urgency (Highest Priority First)</option>
              <option value="urgency,asc">Urgency (Lowest Priority First)</option>
              <option value="validUntil,asc">Validity Deadline (Soonest First)</option>
              <option value="quantity,desc">Quantity (Highest First)</option>
            </select>
          </div>

          <div className="col-md-2 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={handleReset}
            >
              Reset
            </button>
          </div>
        </div>

        {loading ? (
          <div className="d-flex justify-content-center py-4">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading community needs...</span>
            </div>
          </div>
        ) : needs.length === 0 ? (
          <div className="alert alert-light border text-center mb-0">
            No community needs match your current filters.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Category</th>
                    <th>Quantity</th>
                    <th>Unit</th>
                    <th>Urgency</th>
                    <th>Area</th>
                    <th>Status</th>
                    <th>Valid Until</th>
                    <th>Created</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {needs.map((need) => {
                    const isEditable = [
                      NEED_STATUSES.PENDING,
                      NEED_STATUSES.OPEN,
                      NEED_STATUSES.PARTIALLY_FULFILLED
                    ].includes(need.status);

                    return (
                      <tr key={need.id}>
                        <td>{need.id}</td>
                        <td className="fw-medium">{need.category}</td>
                        <td>{need.quantity}</td>
                        <td>{need.unit}</td>
                        <td>
                          <UrgencyBadge urgency={need.urgency} />
                        </td>
                        <td>{need.area}</td>
                        <td>
                          <NeedStatusBadge status={need.status} />
                        </td>
                        <td>{formatDateTime(need.validUntil)}</td>
                        <td>{formatDateTime(need.createdAt)}</td>
                        <td>
                          <div className="d-flex flex-wrap gap-1">
                            <Link
                              to={`/coordinator/needs/${need.id}`}
                              className="btn btn-outline-primary btn-sm"
                            >
                              View Details
                            </Link>
                            {isEditable && (
                              <Link
                                to={`/coordinator/needs/${need.id}/edit`}
                                className="btn btn-outline-secondary btn-sm"
                              >
                                Edit
                              </Link>
                            )}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            <div className="d-flex justify-content-between align-items-center mt-3">
              <div className="small text-muted">
                Page {pageInfo.page + 1} of {Math.max(pageInfo.totalPages, 1)}
              </div>
              <div className="btn-group btn-group-sm">
                <button
                  type="button"
                  className="btn btn-outline-secondary"
                  disabled={pageInfo.first}
                  onClick={() =>
                    setFilters((prev) => ({ ...prev, page: Math.max(0, prev.page - 1) }))
                  }
                >
                  Previous
                </button>
                <button
                  type="button"
                  className="btn btn-outline-secondary"
                  disabled={pageInfo.last}
                  onClick={() => setFilters((prev) => ({ ...prev, page: prev.page + 1 }))}
                >
                  Next
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
