import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getPartnerContributions } from '../../../api/deliveryApi';
import { ContributionTrackingTabs } from '../../../components/layout/WorkspaceTabs';
import { RESOURCE_CATEGORIES } from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function PartnerContributionsList() {
  const [filters, setFilters] = useState({
    search: '',
    category: '',
    area: '',
    sort: 'confirmedAt,desc',
    page: 0,
    size: 10
  });
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [missingOrg, setMissingOrg] = useState(false);

  const loadContributions = useCallback(async () => {
    setLoading(true);
    setApiError('');
    setMissingOrg(false);
    try {
      const data = await getPartnerContributions(filters);
      setPageData(data);
    } catch (error) {
      if (error?.response?.status === 404) {
        setMissingOrg(true);
      }
      setApiError(error?.response?.data?.message || 'Unable to load verified contribution history.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadContributions();
  }, [loadContributions]);

  const handleFilterChange = (field) => (event) => {
    setFilters((prev) => ({
      ...prev,
      [field]: event.target.value,
      page: 0
    }));
  };

  const contributions = pageData?.content || [];

  return (
    <>
      <ContributionTrackingTabs />
      <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">My Verified Contributions</h1>
            <p className="text-muted small mb-0">
              Completed humanitarian deliveries verified by recipient acknowledgement or coordinator review.
            </p>
          </div>
          <Link className="btn btn-outline-primary btn-sm" to="/partner/allocations">
            View My Allocations
          </Link>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-4">
            <label htmlFor="contrib-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="contrib-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Resource, offer ID, allocation ID, or area"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-3">
            <label htmlFor="contrib-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="contrib-category"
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
          <div className="col-md-3">
            <label htmlFor="contrib-area" className="form-label small mb-1">
              Delivery Area
            </label>
            <input
              id="contrib-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>
          <div className="col-md-2 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={() =>
                setFilters({ search: '', category: '', area: '', sort: 'confirmedAt,desc', page: 0, size: 10 })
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
              <span className="visually-hidden">Loading contributions...</span>
            </div>
          </div>
        ) : contributions.length === 0 && !missingOrg ? (
          <div className="alert alert-info mb-0">
            No verified deliveries have been completed for your organization yet.
          </div>
        ) : contributions.length > 0 ? (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>Resource</th>
                    <th>Category</th>
                    <th>Allocation / Offer</th>
                    <th>Verified Qty</th>
                    <th>Delivery Area</th>
                    <th>Delivered</th>
                    <th>Verified At</th>
                    <th>Status</th>
                    <th>Tracking</th>
                  </tr>
                </thead>
                <tbody>
                  {contributions.map((c) => (
                    <tr key={c.allocationId}>
                      <td className="fw-medium">{c.resourceName}</td>
                      <td>{c.category}</td>
                      <td>
                        <Link to={`/partner/allocations/${c.allocationId}`}>Alloc #{c.allocationId}</Link> &middot;{' '}
                        <Link to={`/partner/offers/${c.offerId}`}>Offer #{c.offerId}</Link>
                      </td>
                      <td className="fw-semibold">
                        {c.verifiedDeliveredQty} {c.unit}
                      </td>
                      <td>{c.area}</td>
                      <td>{formatDateTime(c.deliveredAt)}</td>
                      <td>{formatDateTime(c.confirmedAt)}</td>
                      <td>
                        <span className="badge bg-success">VERIFIED</span>
                      </td>
                      <td>
                        {c.dispatchId ? (
                          <Link className="btn btn-sm btn-outline-primary" to={`/tracking/${c.dispatchId}`}>
                            Track Delivery
                          </Link>
                        ) : (
                          '—'
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {pageData && (
              <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
                <span className="small text-muted">
                  Page {pageData.page + 1} of {Math.max(1, pageData.totalPages)} ({pageData.totalElements} verified contribution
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
