import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getCoordinatorOffers } from '../../../api/offerApi';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import { ResourceMatchingTabs } from '../../../components/layout/WorkspaceTabs';
import {
  MEASUREMENT_UNITS,
  OFFER_STATUSES,
  RESOURCE_CATEGORIES
} from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function CoordinatorOffersList() {
  const [searchParams] = useSearchParams();
  const [offers, setOffers] = useState([]);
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
    unit: '',
    area: searchParams.get('area') || '',
    status: searchParams.get('status') || '',
    from: '',
    to: '',
    includeInactive: searchParams.get('includeInactive') === 'true',
    sort: 'availableUntil,asc',
    page: 0,
    size: 10
  }));
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadOffers = useCallback(async (query) => {
    setLoading(true);
    setApiError('');
    try {
      const params = {
        ...query,
        from: query.from ? `${query.from}T00:00:00` : '',
        to: query.to ? `${query.to}T23:59:59` : ''
      };
      const data = await getCoordinatorOffers(params);
      setOffers(data.content || []);
      setPageInfo({
        page: data.page ?? 0,
        size: data.size ?? 10,
        totalElements: data.totalElements ?? 0,
        totalPages: data.totalPages ?? 0,
        first: Boolean(data.first),
        last: Boolean(data.last)
      });
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load resource offers.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOffers(filters);
  }, [filters, loadOffers]);

  const handleFilterChange = (field) => (event) => {
    const val = event.target.type === 'checkbox' ? event.target.checked : event.target.value;
    setFilters((prev) => ({
      ...prev,
      [field]: val,
      page: 0
    }));
  };

  const handleReset = () => {
    setFilters({
      search: '',
      category: '',
      unit: '',
      area: '',
      status: '',
      from: '',
      to: '',
      includeInactive: false,
      sort: 'availableUntil,asc',
      page: 0,
      size: 10
    });
  };

  return (
    <>
      <ResourceMatchingTabs />
      <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Resource Offers</h1>
            <p className="text-muted small mb-0">
              Discover available verified partner offers or browse historical offers.
            </p>
          </div>
          <span className="badge bg-secondary">{pageInfo.totalElements} total</span>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="coord-offers-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="coord-offers-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Resource, partner, or ID"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>

          <div className="col-md-2">
            <label htmlFor="coord-offers-category" className="form-label small mb-1">
              Category
            </label>
            <select
              id="coord-offers-category"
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
            <label htmlFor="coord-offers-unit" className="form-label small mb-1">
              Unit
            </label>
            <select
              id="coord-offers-unit"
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
            <label htmlFor="coord-offers-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="coord-offers-status"
              className="form-select form-select-sm"
              value={filters.status}
              onChange={handleFilterChange('status')}
            >
              <option value="">Currently Available</option>
              {Object.values(OFFER_STATUSES).map((st) => (
                <option key={st} value={st}>
                  {st}
                </option>
              ))}
            </select>
          </div>

          <div className="col-md-3">
            <label htmlFor="coord-offers-area" className="form-label small mb-1">
              Area
            </label>
            <input
              id="coord-offers-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Filter by area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>

          <div className="col-md-3">
            <label htmlFor="coord-offers-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="coord-offers-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="availableUntil,asc">Availability Deadline (Soonest)</option>
              <option value="createdAt,desc">Newest First</option>
              <option value="quantity,desc">Offered Quantity (Highest)</option>
              <option value="resourceName,asc">Resource Name (A-Z)</option>
            </select>
          </div>

          <div className="col-md-4 d-flex align-items-end">
            <div className="form-check mb-1">
              <input
                id="coord-offers-history"
                type="checkbox"
                className="form-check-input"
                checked={filters.includeInactive}
                onChange={handleFilterChange('includeInactive')}
              />
              <label htmlFor="coord-offers-history" className="form-check-label small">
                Include Inactive History (Expired / Withdrawn / Exhausted)
              </label>
            </div>
          </div>

          <div className="col-md-2 d-flex align-items-end ms-auto">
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
              <span className="visually-hidden">Loading offers...</span>
            </div>
          </div>
        ) : offers.length === 0 ? (
          <div className="alert alert-light border text-center mb-0">
            No resource offers match your current filters.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Partner Organization</th>
                    <th>Resource Name</th>
                    <th>Category</th>
                    <th>Offered</th>
                    <th>Remaining</th>
                    <th>Unit</th>
                    <th>Area</th>
                    <th>Available Period</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {offers.map((offer) => (
                    <tr key={offer.id}>
                      <td>{offer.id}</td>
                      <td>{offer.partnerName}</td>
                      <td className="fw-medium">{offer.resourceName}</td>
                      <td>{offer.category}</td>
                      <td>{offer.quantity}</td>
                      <td>{offer.remainingQuantity ?? offer.quantity}</td>
                      <td>{offer.unit}</td>
                      <td>{offer.area}</td>
                      <td className="small">
                        {formatDateTime(offer.availableFrom)} &ndash;{' '}
                        {formatDateTime(offer.availableUntil)}
                      </td>
                      <td>
                        <OfferStatusBadge
                          status={offer.status}
                          availableFrom={offer.availableFrom}
                        />
                      </td>
                      <td>
                        <Link
                          to={`/coordinator/offers/${offer.id}`}
                          className="btn btn-outline-primary btn-sm"
                        >
                          View Details
                        </Link>
                      </td>
                    </tr>
                  ))}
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
    </>
  );
}
