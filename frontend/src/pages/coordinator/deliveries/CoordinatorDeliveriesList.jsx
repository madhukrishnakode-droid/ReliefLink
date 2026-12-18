import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getCoordinatorDeliveries, getPendingDeliveries } from '../../../api/deliveryApi';
import DispatchStatusBadge from '../../../components/DispatchStatusBadge';
import VerificationStatusBadge from '../../../components/VerificationStatusBadge';
import { DELIVERY_VERIFICATION_STATUSES, RESOURCE_CATEGORIES } from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorDeliveriesList() {
  const [searchParams] = useSearchParams();
  const [viewMode, setViewMode] = useState(() =>
    searchParams.get('view') === 'ALL' ? 'ALL' : 'PENDING'
  ); // PENDING | ALL
  const [filters, setFilters] = useState(() => ({
    search: searchParams.get('search') || '',
    verificationStatus: searchParams.get('verificationStatus') || '',
    category: searchParams.get('category') || '',
    area: searchParams.get('area') || '',
    hasDiscrepancy: searchParams.get('hasDiscrepancy') || '',
    page: 0,
    size: 10
  }));
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadDeliveries = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data =
        viewMode === 'PENDING'
          ? await getPendingDeliveries(filters)
          : await getCoordinatorDeliveries(filters);
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load deliveries.');
    } finally {
      setLoading(false);
    }
  }, [viewMode, filters]);

  useEffect(() => {
    loadDeliveries();
  }, [loadDeliveries]);

  const handleFilterChange = (field) => (event) => {
    setFilters((prev) => ({
      ...prev,
      [field]: event.target.value,
      page: 0
    }));
  };

  const deliveries = pageData?.content || [];

  return (
    <div className="card shadow-sm">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Delivery Verification Queue</h1>
            <p className="text-muted small mb-0">
              Generate acknowledgement codes, inspect submitted evidence, review discrepancies, and confirm verified deliveries.
            </p>
          </div>
          <div className="btn-group btn-group-sm flex-wrap" role="group" aria-label="Delivery verification views">
            <button
              type="button"
              className={`btn ${viewMode === 'PENDING' && !filters.verificationStatus ? 'btn-primary' : 'btn-outline-primary'}`}
              onClick={() => {
                setViewMode('PENDING');
                setFilters((prev) => ({ ...prev, verificationStatus: '', page: 0 }));
              }}
            >
              Awaiting Verification
            </button>
            <button
              type="button"
              className={`btn ${viewMode === 'ALL' && filters.verificationStatus === 'REJECTED' ? 'btn-primary' : 'btn-outline-primary'}`}
              onClick={() => {
                setViewMode('ALL');
                setFilters((prev) => ({ ...prev, verificationStatus: 'REJECTED', page: 0 }));
              }}
            >
              Requires Correction
            </button>
            <button
              type="button"
              className={`btn ${viewMode === 'ALL' && filters.verificationStatus === 'VERIFIED' ? 'btn-primary' : 'btn-outline-primary'}`}
              onClick={() => {
                setViewMode('ALL');
                setFilters((prev) => ({ ...prev, verificationStatus: 'VERIFIED', page: 0 }));
              }}
            >
              Verified Deliveries
            </button>
            <button
              type="button"
              className={`btn ${viewMode === 'ALL' && !filters.verificationStatus ? 'btn-primary' : 'btn-outline-primary'}`}
              onClick={() => {
                setViewMode('ALL');
                setFilters((prev) => ({ ...prev, verificationStatus: '', page: 0 }));
              }}
            >
              All Deliveries
            </button>
          </div>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="deliv-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="deliv-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Dispatch ID, allocation, resource, volunteer"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-2">
            <label htmlFor="deliv-ver-status" className="form-label small mb-1">
              Verification
            </label>
            <select
              id="deliv-ver-status"
              className="form-select form-select-sm"
              value={filters.verificationStatus}
              onChange={handleFilterChange('verificationStatus')}
            >
              <option value="">All States</option>
              {Object.values(DELIVERY_VERIFICATION_STATUSES).map((st) => (
                <option key={st} value={st}>
                  {st}
                </option>
              ))}
            </select>
          </div>
          <div className="col-md-2">
            <label htmlFor="deliv-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="deliv-category"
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
            <label htmlFor="deliv-area" className="form-label small mb-1">
              Area
            </label>
            <input
              id="deliv-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Delivery area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>
          <div className="col-md-2">
            <label htmlFor="deliv-discrepancy" className="form-label small mb-1">
              Discrepancy
            </label>
            <select
              id="deliv-discrepancy"
              className="form-select form-select-sm"
              value={filters.hasDiscrepancy}
              onChange={handleFilterChange('hasDiscrepancy')}
            >
              <option value="">All</option>
              <option value="true">Has Discrepancy</option>
              <option value="false">No Discrepancy</option>
            </select>
          </div>
          <div className="col-md-1 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={() =>
                setFilters({
                  search: '',
                  verificationStatus: '',
                  category: '',
                  area: '',
                  hasDiscrepancy: '',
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
              <span className="visually-hidden">Loading deliveries...</span>
            </div>
          </div>
        ) : deliveries.length === 0 ? (
          <div className="alert alert-info mb-0">
            No deliveries matched your current verification filters.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>Dispatch / Alloc</th>
                    <th>Resource</th>
                    <th>Allocated / Reported</th>
                    <th>Volunteer / Partner</th>
                    <th>Delivery Area</th>
                    <th>Delivered At</th>
                    <th>Physical / Verification</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {deliveries.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <div className="fw-medium">Dispatch #{item.id}</div>
                        <div className="small text-muted">Alloc #{item.allocationId}</div>
                      </td>
                      <td>
                        <div>{item.resourceName}</div>
                        <div className="small text-muted">{item.category}</div>
                      </td>
                      <td>
                        {item.allocatedQty} / {item.reportedDeliveredQty ?? '—'} {item.unit}
                      </td>
                      <td>
                        <div>{item.volunteerName}</div>
                        <div className="small text-muted">{item.partnerName}</div>
                      </td>
                      <td>{item.deliveryArea}</td>
                      <td>{formatDateTime(item.deliveredAt)}</td>
                      <td>
                        <div className="d-flex flex-column gap-1">
                          <DispatchStatusBadge status={item.status} />
                          <VerificationStatusBadge
                            status={item.verificationStatus || 'PENDING'}
                            hasDiscrepancy={item.hasDiscrepancy}
                          />
                        </div>
                      </td>
                      <td>
                        <Link
                          className="btn btn-sm btn-outline-primary"
                          to={`/coordinator/deliveries/${item.id}`}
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
                  Page {pageData.page + 1} of {Math.max(1, pageData.totalPages)} ({pageData.totalElements} record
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
