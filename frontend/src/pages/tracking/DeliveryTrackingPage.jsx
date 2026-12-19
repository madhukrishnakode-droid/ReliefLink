import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getTrackedDeliveries } from '../../api/trackingApi';
import DispatchStatusBadge from '../../components/DispatchStatusBadge';
import TrackingStatusBadge from '../../components/tracking/TrackingStatusBadge';
import { DISPATCH_STATUSES } from '../../utils/constants';

export default function DeliveryTrackingPage() {
  const [tab, setTab] = useState('active'); // active | completed | all
  const [filters, setFilters] = useState({
    search: '',
    status: '',
    area: '',
    page: 0,
    size: 10
  });
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadDeliveries = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const inProgress = tab === 'active' ? true : tab === 'completed' ? false : undefined;
      const data = await getTrackedDeliveries({
        ...filters,
        inProgress
      });
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load delivery tracking list.');
    } finally {
      setLoading(false);
    }
  }, [filters, tab]);

  useEffect(() => {
    loadDeliveries();
  }, [loadDeliveries]);

  const deliveries = pageData?.content || [];
  const interruptedCount = deliveries.filter(
    (d) =>
      d.authorizedForPreciseTracking &&
      (d.signalFreshness === 'SIGNAL_LOST' || d.trackingStatus === 'PAUSED')
  ).length;

  const handleFilterChange = (field) => (event) => {
    setFilters((prev) => ({
      ...prev,
      [field]: event.target.value,
      page: 0
    }));
  };

  return (
    <div className="card shadow-sm border-0" data-testid="delivery-tracking-page">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Delivery Tracking</h1>
            <p className="text-muted small mb-0">
              Monitor live GPS delivery availability, transit progress, and authorized route histories.
            </p>
          </div>
          <button
            type="button"
            className="btn btn-outline-secondary btn-sm"
            onClick={loadDeliveries}
            disabled={loading}
          >
            Refresh
          </button>
        </div>

        <ul className="nav nav-tabs mb-3" role="tablist">
          <li className="nav-item">
            <button
              type="button"
              className={`nav-link ${tab === 'active' ? 'active' : ''}`}
              onClick={() => {
                setTab('active');
                setFilters((prev) => ({ ...prev, page: 0 }));
              }}
            >
              Active Deliveries
            </button>
          </li>
          <li className="nav-item">
            <button
              type="button"
              className={`nav-link ${tab === 'completed' ? 'active' : ''}`}
              onClick={() => {
                setTab('completed');
                setFilters((prev) => ({ ...prev, page: 0 }));
              }}
            >
              Completed Deliveries
            </button>
          </li>
          <li className="nav-item">
            <button
              type="button"
              className={`nav-link ${tab === 'all' ? 'active' : ''}`}
              onClick={() => {
                setTab('all');
                setFilters((prev) => ({ ...prev, page: 0 }));
              }}
            >
              All Deliveries
            </button>
          </li>
        </ul>

        {interruptedCount > 0 && (
          <div className="alert alert-warning py-2 px-3 small mb-3" role="alert">
            <strong>Attention:</strong> {interruptedCount} authorized active delivery
            {interruptedCount === 1 ? ' has' : 's have'} interrupted or paused GPS tracking.
          </div>
        )}

        <div className="row g-2 mb-3">
          <div className="col-md-4">
            <label htmlFor="tracking-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="tracking-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Reference (DLV-...), category, area"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-3">
            <label htmlFor="tracking-status-filter" className="form-label small mb-1">
              Delivery Status
            </label>
            <select
              id="tracking-status-filter"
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
          <div className="col-md-3">
            <label htmlFor="tracking-area-filter" className="form-label small mb-1">
              Area
            </label>
            <input
              id="tracking-area-filter"
              type="text"
              className="form-control form-control-sm"
              placeholder="Filter by area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>
          <div className="col-md-2 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={() =>
                setFilters({ search: '', status: '', area: '', page: 0, size: 10 })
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
          <div className="d-flex justify-content-center py-5">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading deliveries...</span>
            </div>
          </div>
        ) : deliveries.length === 0 ? (
          <div className="alert alert-secondary mb-0">
            No deliveries matched the selected tracking filters.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>Reference</th>
                    <th>Resource / Category</th>
                    <th>Area</th>
                    <th>Delivery Status</th>
                    <th>Tracking Availability</th>
                    <th>Last Update</th>
                    <th className="text-end">Action</th>
                  </tr>
                </thead>
                <tbody>
                  {deliveries.map((item) => (
                    <tr key={item.dispatchTaskId}>
                      <td className="fw-semibold">
                        <div>{item.deliveryReference}</div>
                        {!item.authorizedForPreciseTracking && (
                          <span className="badge bg-light text-dark border mt-1">
                            Overview Only
                          </span>
                        )}
                      </td>
                      <td>
                        {item.authorizedForPreciseTracking ? (
                          <>
                            <div className="fw-semibold">{item.resourceName}</div>
                            <div className="small text-muted">
                              {item.category} · {item.allocatedQty} {item.unit}
                            </div>
                          </>
                        ) : (
                          <div>{item.category}</div>
                        )}
                      </td>
                      <td>
                        <div>{item.deliveryArea}</div>
                        {item.authorizedForPreciseTracking && item.pickupArea && (
                          <div className="small text-muted">From: {item.pickupArea}</div>
                        )}
                      </td>
                      <td>
                        <DispatchStatusBadge status={item.deliveryStatus} />
                      </td>
                      <td>
                        <TrackingStatusBadge
                          status={item.trackingStatus}
                          freshness={item.signalFreshness}
                        />
                      </td>
                      <td className="small">
                        {item.lastUpdatedAt
                          ? new Date(item.lastUpdatedAt).toLocaleString()
                          : '—'}
                      </td>
                      <td className="text-end">
                        <Link
                          className="btn btn-primary btn-sm"
                          to={`/tracking/${item.dispatchTaskId}`}
                        >
                          Track Delivery
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {pageData && pageData.totalPages > 1 && (
              <div className="d-flex justify-content-between align-items-center mt-3">
                <div className="small text-muted">
                  Page {pageData.page + 1} of {pageData.totalPages} ({pageData.totalElements} total)
                </div>
                <div className="d-flex gap-2">
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    disabled={pageData.first}
                    onClick={() =>
                      setFilters((prev) => ({ ...prev, page: Math.max(0, prev.page - 1) }))
                    }
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    disabled={pageData.last}
                    onClick={() =>
                      setFilters((prev) => ({ ...prev, page: prev.page + 1 }))
                    }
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
