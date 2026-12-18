import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getCoordinatorAllocations } from '../../../api/allocationApi';
import AllocationStatusBadge from '../../../components/AllocationStatusBadge';
import { ResourceMatchingTabs } from '../../../components/layout/WorkspaceTabs';
import { UrgencyBadge } from '../../../components/NeedBadges';
import { ALLOCATION_STATUSES, RESOURCE_CATEGORIES } from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorAllocationsList() {
  const [searchParams] = useSearchParams();
  const [filters, setFilters] = useState(() => ({
    search: searchParams.get('search') || '',
    status: searchParams.get('status') || '',
    activeOnly: searchParams.get('activeOnly') === 'true',
    category: searchParams.get('category') || '',
    area: searchParams.get('area') || '',
    sort: 'createdAt,desc',
    page: 0,
    size: 10
  }));
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadAllocations = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getCoordinatorAllocations(filters);
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load allocations.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadAllocations();
  }, [loadAllocations]);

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
      status: '',
      activeOnly: false,
      category: '',
      area: '',
      sort: 'createdAt,desc',
      page: 0,
      size: 10
    });
  };

  const allocations = pageData?.content || [];

  return (
    <>
      <ResourceMatchingTabs />
      <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Resource Allocations</h1>
            <p className="text-muted small mb-0">
              Review reservations connecting verified community needs with partner resource offers.
            </p>
          </div>
          <Link className="btn btn-primary btn-sm" to="/coordinator/matching">
            Match Resources
          </Link>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="coord-alloc-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="coord-alloc-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="ID, resource, partner, or area"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-2">
            <label htmlFor="coord-alloc-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="coord-alloc-status"
              className="form-select form-select-sm"
              value={filters.status}
              onChange={handleFilterChange('status')}
            >
              <option value="">All Statuses</option>
              {Object.values(ALLOCATION_STATUSES).map((st) => (
                <option key={st} value={st}>
                  {st}
                </option>
              ))}
            </select>
          </div>
          <div className="col-md-2">
            <label htmlFor="coord-alloc-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="coord-alloc-category"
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
            <label htmlFor="coord-alloc-area" className="form-label small mb-1">
              Area
            </label>
            <input
              id="coord-alloc-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>
          <div className="col-md-2">
            <label htmlFor="coord-alloc-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="coord-alloc-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="createdAt,desc">Newest First</option>
              <option value="createdAt,asc">Oldest First</option>
              <option value="allocatedQty,desc">Quantity (Highest)</option>
              <option value="allocatedQty,asc">Quantity (Lowest)</option>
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

        {apiError && (
          <div className="alert alert-danger" role="alert">
            {apiError}
          </div>
        )}

        {loading ? (
          <div className="d-flex justify-content-center py-4">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading allocations...</span>
            </div>
          </div>
        ) : allocations.length === 0 ? (
          <div className="alert alert-info mb-0">No allocations matched your filters.</div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Need</th>
                    <th>Offer / Partner</th>
                    <th>Allocated Qty</th>
                    <th>Area Coordination</th>
                    <th>Status</th>
                    <th>Created</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {allocations.map((alloc) => (
                    <tr key={alloc.id}>
                      <td>#{alloc.id}</td>
                      <td>
                        <div>
                          Need #{alloc.needId} ({alloc.needCategory})
                        </div>
                        <div className="small text-muted d-flex align-items-center gap-1">
                          <span>{alloc.needArea}</span>
                          <UrgencyBadge urgency={alloc.needUrgency} />
                        </div>
                      </td>
                      <td>
                        <div>
                          Offer #{alloc.offerId}: {alloc.resourceName}
                        </div>
                        <div className="small text-muted">
                          {alloc.partnerName} ({alloc.offerArea})
                        </div>
                      </td>
                      <td className="fw-semibold">
                        {alloc.allocatedQty} {alloc.unit}
                      </td>
                      <td>
                        {alloc.crossArea ? (
                          <span className="badge bg-warning text-dark">Cross-Area</span>
                        ) : (
                          <span className="badge bg-success-subtle text-success border">Same Area</span>
                        )}
                      </td>
                      <td>
                        <AllocationStatusBadge status={alloc.status} />
                      </td>
                      <td>{formatDateTime(alloc.createdAt)}</td>
                      <td>
                        <Link
                          className="btn btn-sm btn-outline-primary"
                          to={`/coordinator/allocations/${alloc.id}`}
                        >
                          View Details
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {pageData && (
              <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
                <span className="small text-muted">
                  Page {pageData.page + 1} of {Math.max(1, pageData.totalPages)} ({pageData.totalElements} allocation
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
