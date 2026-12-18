import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getEligibleNeedsForMatching } from '../../../api/matchingApi';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';
import { ResourceMatchingTabs } from '../../../components/layout/WorkspaceTabs';
import {
  MEASUREMENT_UNITS,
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

export default function CoordinatorMatchingNeeds() {
  const [filters, setFilters] = useState({
    search: '',
    category: '',
    urgency: '',
    unit: '',
    area: '',
    sort: 'priority',
    page: 0,
    size: 10
  });
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadNeeds = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getEligibleNeedsForMatching(filters);
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load eligible community needs.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadNeeds();
  }, [loadNeeds]);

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
      category: '',
      urgency: '',
      unit: '',
      area: '',
      sort: 'priority',
      page: 0,
      size: 10
    });
  };

  const needs = pageData?.content || [];

  return (
    <>
      <ResourceMatchingTabs />
      <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Resource Matching — Eligible Needs</h1>
            <p className="text-muted small mb-0">
              Verified community needs with remaining allocatable quantities, prioritized by urgency and validity deadline.
            </p>
          </div>
          <Link className="btn btn-outline-primary btn-sm" to="/coordinator/allocations">
            View Allocations
          </Link>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="match-need-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="match-need-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Need ID, area, or description"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-2">
            <label htmlFor="match-need-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="match-need-category"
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
            <label htmlFor="match-need-urgency" className="form-label small mb-1">
              Urgency
            </label>
            <select
              id="match-need-urgency"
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
            <label htmlFor="match-need-unit" className="form-label small mb-1">
              Unit
            </label>
            <select
              id="match-need-unit"
              className="form-select form-select-sm"
              value={filters.unit}
              onChange={handleFilterChange('unit')}
            >
              <option value="">All Units</option>
              {MEASUREMENT_UNITS.map((unit) => (
                <option key={unit} value={unit}>
                  {unit}
                </option>
              ))}
            </select>
          </div>
          <div className="col-md-2">
            <label htmlFor="match-need-area" className="form-label small mb-1">
              Area
            </label>
            <input
              id="match-need-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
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
          <div className="col-md-4">
            <label htmlFor="match-need-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="match-need-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="priority">Priority (CRITICAL &rarr; LOW, Earliest Deadline)</option>
              <option value="validUntil,asc">Validity Deadline (Soonest)</option>
              <option value="createdAt,asc">Oldest First</option>
              <option value="quantity,desc">Required Quantity (Highest)</option>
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
              <span className="visually-hidden">Loading eligible needs...</span>
            </div>
          </div>
        ) : needs.length === 0 ? (
          <div className="alert alert-info mb-0">
            No verified community needs with remaining allocatable quantities matched your filters.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Category</th>
                    <th>Area</th>
                    <th>Urgency</th>
                    <th>Required</th>
                    <th>Reserved / Delivered</th>
                    <th>Remaining Allocatable</th>
                    <th>Valid Until</th>
                    <th>Status</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {needs.map((need) => (
                    <tr key={need.id}>
                      <td>#{need.id}</td>
                      <td>{need.category}</td>
                      <td>{need.area}</td>
                      <td>
                        <UrgencyBadge urgency={need.urgency} />
                      </td>
                      <td>
                        {need.quantity} {need.unit}
                      </td>
                      <td>
                        {need.activeReservedQuantity ?? 0} / {need.verifiedDeliveredQuantity ?? 0} {need.unit}
                      </td>
                      <td className="fw-semibold">
                        {need.remainingAllocatableQuantity} {need.unit}
                        <div className="small text-muted">{need.allocationIndicator}</div>
                      </td>
                      <td>{formatDateTime(need.validUntil)}</td>
                      <td>
                        <NeedStatusBadge status={need.status} />
                      </td>
                      <td>
                        <Link
                          className="btn btn-sm btn-primary"
                          to={`/coordinator/matching/${need.id}`}
                        >
                          Find Offers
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
                  Page {pageData.page + 1} of {Math.max(1, pageData.totalPages)} ({pageData.totalElements} eligible need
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
