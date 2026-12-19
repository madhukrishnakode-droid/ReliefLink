import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getPartnerAllocations } from '../../../api/allocationApi';
import AllocationStatusBadge from '../../../components/AllocationStatusBadge';
import { ContributionTrackingTabs } from '../../../components/layout/WorkspaceTabs';
import { UrgencyBadge } from '../../../components/NeedBadges';
import { ALLOCATION_STATUSES, RESOURCE_CATEGORIES } from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function PartnerAllocationsList() {
  const [searchParams] = useSearchParams();
  const [filters, setFilters] = useState(() => ({
    search: searchParams.get('search') || '',
    status: searchParams.get('status') || '',
    activeOnly: searchParams.get('activeOnly') === 'true',
    category: searchParams.get('category') || '',
    sort: 'createdAt,desc',
    page: 0,
    size: 10
  }));
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [missingOrg, setMissingOrg] = useState(false);

  const loadAllocations = useCallback(async () => {
    setLoading(true);
    setApiError('');
    setMissingOrg(false);
    try {
      const data = await getPartnerAllocations(filters);
      setPageData(data);
    } catch (error) {
      const status = error?.response?.status;
      if (status === 404) {
        setMissingOrg(true);
      }
      setApiError(error?.response?.data?.message || 'Unable to load organization allocations.');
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

  const allocations = pageData?.content || [];

  return (
    <>
      <ContributionTrackingTabs />
      <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">My Resource Allocations</h1>
            <p className="text-muted small mb-0">
              View coordinator reservations assigned to your organization&apos;s resource offers (read-only).
            </p>
          </div>
          <Link className="btn btn-outline-primary btn-sm" to="/partner/offers">
            My Resource Offers
          </Link>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-4">
            <label htmlFor="partner-alloc-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="partner-alloc-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Allocation ID, offer resource, or area"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-3">
            <label htmlFor="partner-alloc-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="partner-alloc-status"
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
          <div className="col-md-3">
            <label htmlFor="partner-alloc-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="partner-alloc-category"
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
          <div className="col-md-2 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={() =>
                setFilters({ search: '', status: '', category: '', sort: 'createdAt,desc', page: 0, size: 10 })
              }
            >
              Reset
            </button>
          </div>
        </div>

        {apiError && (
          <div className="alert alert-warning" role="alert">
            <div>{apiError}</div>
            {missingOrg && (
              <Link className="btn btn-sm btn-primary mt-2" to="/partner/organization/register">
                Register Organization
              </Link>
            )}
          </div>
        )}

        {loading ? (
          <div className="d-flex justify-content-center py-4">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading allocations...</span>
            </div>
          </div>
        ) : allocations.length === 0 && !missingOrg ? (
          <div className="alert alert-info mb-0">
            No allocations have been created for your resource offers yet.
          </div>
        ) : allocations.length > 0 ? (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Your Resource Offer</th>
                    <th>Community Need Area</th>
                    <th>Reserved Qty</th>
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
                        <div className="fw-medium">{alloc.resourceName}</div>
                        <div className="small text-muted">
                          Offer #{alloc.offerId} &middot; {alloc.offerCategory}
                        </div>
                      </td>
                      <td>
                        <div>
                          {alloc.needArea} (Need #{alloc.needId})
                        </div>
                        <div className="d-flex align-items-center gap-1 small mt-1">
                          <UrgencyBadge urgency={alloc.needUrgency} />
                          {alloc.crossArea && <span className="badge bg-warning text-dark">Cross-Area</span>}
                        </div>
                      </td>
                      <td className="fw-semibold">
                        {alloc.allocatedQty} {alloc.unit}
                      </td>
                      <td>
                        <AllocationStatusBadge status={alloc.status} />
                      </td>
                      <td>{formatDateTime(alloc.createdAt)}</td>
                      <td>
                        <div className="d-flex flex-wrap gap-1">
                          <Link
                            className="btn btn-sm btn-outline-primary"
                            to={`/partner/allocations/${alloc.id}`}
                          >
                            View Details
                          </Link>
                          {alloc.hasDispatchTask && alloc.dispatchId && (
                            <Link
                              className="btn btn-sm btn-primary"
                              to={`/tracking/${alloc.dispatchId}`}
                            >
                              Track Delivery
                            </Link>
                          )}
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
        ) : null}
      </div>
    </div>
    </>
  );
}
