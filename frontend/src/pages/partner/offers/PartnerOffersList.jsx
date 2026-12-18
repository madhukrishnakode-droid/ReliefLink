import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getMyOffers, withdrawOffer } from '../../../api/offerApi';
import { getMyOrganization } from '../../../api/partnerApi';
import ConfirmModal from '../../../components/ConfirmModal';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import {
  OFFER_STATUSES,
  RESOURCE_CATEGORIES,
  VERIFICATION_STATUSES
} from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

export default function PartnerOffersList() {
  const [searchParams] = useSearchParams();
  const [org, setOrg] = useState(null);
  const [orgMissing, setOrgMissing] = useState(false);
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
    status: searchParams.get('status') || '',
    area: searchParams.get('area') || '',
    from: '',
    to: '',
    sort: 'createdAt,desc',
    page: 0,
    size: 10
  }));
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [withdrawTarget, setWithdrawTarget] = useState(null);
  const [withdrawReason, setWithdrawReason] = useState('');
  const [withdrawError, setWithdrawError] = useState('');
  const [withdrawing, setWithdrawing] = useState(false);

  const loadOrganization = useCallback(async () => {
    try {
      const orgData = await getMyOrganization();
      setOrg(orgData);
      setOrgMissing(false);
      return orgData;
    } catch (error) {
      if (error?.response?.status === 404) {
        setOrg(null);
        setOrgMissing(true);
      }
      return null;
    }
  }, []);

  const loadOffers = useCallback(async (query) => {
    setLoading(true);
    setApiError('');
    try {
      const params = {
        ...query,
        from: query.from ? `${query.from}T00:00:00` : '',
        to: query.to ? `${query.to}T23:59:59` : ''
      };
      const data = await getMyOffers(params);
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
      if (error?.response?.status === 404) {
        setOrgMissing(true);
        setOffers([]);
      } else {
        setApiError(error?.response?.data?.message || 'Unable to load resource offers.');
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOrganization().then((loadedOrg) => {
      if (loadedOrg) {
        loadOffers(filters);
      } else {
        setLoading(false);
      }
    });
  }, [filters, loadOffers, loadOrganization]);

  const handleFilterChange = (field) => (event) => {
    const val = event.target.value;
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
      status: '',
      area: '',
      from: '',
      to: '',
      sort: 'createdAt,desc',
      page: 0,
      size: 10
    });
  };

  const openWithdrawModal = (offer) => {
    setWithdrawTarget(offer);
    setWithdrawReason('');
    setWithdrawError('');
    setApiError('');
    setActionMessage('');
  };

  const handleConfirmWithdraw = async () => {
    if (!withdrawTarget || withdrawing) {
      return;
    }
    if (!withdrawReason.trim()) {
      setWithdrawError('Withdrawal reason is required.');
      return;
    }

    setWithdrawing(true);
    setApiError('');
    try {
      await withdrawOffer(withdrawTarget.id, withdrawReason.trim());
      setActionMessage(`Resource offer "${withdrawTarget.resourceName}" has been withdrawn.`);
      setWithdrawTarget(null);
      await loadOffers(filters);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to withdraw resource offer.');
      setWithdrawTarget(null);
    } finally {
      setWithdrawing(false);
    }
  };

  const isVerified = org?.verificationStatus === VERIFICATION_STATUSES.VERIFIED;

  return (
    <div className="card shadow-sm">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">My Resource Offers</h1>
            <p className="text-muted small mb-0">
              Publish, update, and manage humanitarian resource offers from your organization.
            </p>
          </div>
          <div className="d-flex align-items-center gap-2">
            <span className="badge bg-secondary">{pageInfo.totalElements} total</span>
            {isVerified ? (
              <Link to="/partner/offers/create" className="btn btn-primary btn-sm">
                Add Resource Offer
              </Link>
            ) : (
              <button type="button" className="btn btn-primary btn-sm" disabled>
                Add Resource Offer
              </button>
            )}
          </div>
        </div>

        {orgMissing && (
          <div className="alert alert-warning" role="alert">
            <strong>Organization Registration Required:</strong> You must register your partner
            organization and obtain coordinator verification before publishing resource offers.{' '}
            <Link to="/partner/organization" className="alert-link">
              Go to My Organization
            </Link>
          </div>
        )}

        {!orgMissing && org && !isVerified && (
          <div className="alert alert-warning" role="alert">
            <strong>Verification Status: {org.verificationStatus}.</strong> Only{' '}
            <strong>VERIFIED</strong> organizations can publish or modify resource offers.{' '}
            <Link to="/partner/organization" className="alert-link">
              View My Organization
            </Link>
          </div>
        )}

        {actionMessage && (
          <div className="alert alert-success" role="status">
            {actionMessage}
          </div>
        )}

        {apiError && (
          <div className="alert alert-danger" role="alert">
            {apiError}
          </div>
        )}

        {!orgMissing && (
          <>
            <div className="row g-2 mb-3">
              <div className="col-md-3">
                <label htmlFor="partner-offers-search" className="form-label small mb-1">
                  Search
                </label>
                <input
                  id="partner-offers-search"
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Resource name or Offer ID"
                  value={filters.search}
                  onChange={handleFilterChange('search')}
                />
              </div>

              <div className="col-md-2">
                <label htmlFor="partner-offers-category" className="form-label small mb-1">
                  Category
                </label>
                <select
                  id="partner-offers-category"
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
                <label htmlFor="partner-offers-status" className="form-label small mb-1">
                  Status
                </label>
                <select
                  id="partner-offers-status"
                  className="form-select form-select-sm"
                  value={filters.status}
                  onChange={handleFilterChange('status')}
                >
                  <option value="">All Statuses</option>
                  {Object.values(OFFER_STATUSES).map((st) => (
                    <option key={st} value={st}>
                      {st}
                    </option>
                  ))}
                </select>
              </div>

              <div className="col-md-2">
                <label htmlFor="partner-offers-area" className="form-label small mb-1">
                  Area
                </label>
                <input
                  id="partner-offers-area"
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Filter by area"
                  value={filters.area}
                  onChange={handleFilterChange('area')}
                />
              </div>

              <div className="col-md-2">
                <label htmlFor="partner-offers-sort" className="form-label small mb-1">
                  Sort By
                </label>
                <select
                  id="partner-offers-sort"
                  className="form-select form-select-sm"
                  value={filters.sort}
                  onChange={handleFilterChange('sort')}
                >
                  <option value="createdAt,desc">Newest First</option>
                  <option value="availableUntil,asc">Deadline (Soonest)</option>
                  <option value="resourceName,asc">Resource Name (A-Z)</option>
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

              <div className="col-md-3">
                <label htmlFor="partner-offers-from" className="form-label small mb-1">
                  Available On/After
                </label>
                <input
                  id="partner-offers-from"
                  type="date"
                  className="form-control form-control-sm"
                  value={filters.from}
                  onChange={handleFilterChange('from')}
                />
              </div>

              <div className="col-md-3">
                <label htmlFor="partner-offers-to" className="form-label small mb-1">
                  Available On/Before
                </label>
                <input
                  id="partner-offers-to"
                  type="date"
                  className="form-control form-control-sm"
                  value={filters.to}
                  onChange={handleFilterChange('to')}
                />
              </div>
            </div>

            {loading ? (
              <div className="d-flex justify-content-center py-4">
                <div className="spinner-border text-primary" role="status">
                  <span className="visually-hidden">Loading offers...</span>
                </div>
              </div>
            ) : offers.length === 0 ? (
              <div className="alert alert-light border text-center mb-0">
                No resource offers found.
              </div>
            ) : (
              <>
                <div className="table-responsive">
                  <table className="table table-hover align-middle">
                    <thead className="table-light">
                      <tr>
                        <th>ID</th>
                        <th>Resource Name</th>
                        <th>Category</th>
                        <th>Offered</th>
                        <th>Remaining</th>
                        <th>Unit</th>
                        <th>Area</th>
                        <th>Available From</th>
                        <th>Available Until</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {offers.map((offer) => {
                        const isActive = offer.status === OFFER_STATUSES.AVAILABLE;
                        return (
                          <tr key={offer.id}>
                            <td>{offer.id}</td>
                            <td className="fw-medium">{offer.resourceName}</td>
                            <td>{offer.category}</td>
                            <td>{offer.quantity}</td>
                            <td>{offer.remainingQuantity ?? offer.quantity}</td>
                            <td>{offer.unit}</td>
                            <td>{offer.area}</td>
                            <td>{formatDateTime(offer.availableFrom)}</td>
                            <td>{formatDateTime(offer.availableUntil)}</td>
                            <td>
                              <OfferStatusBadge
                                status={offer.status}
                                availableFrom={offer.availableFrom}
                              />
                            </td>
                            <td>
                              <div className="d-flex flex-wrap gap-1">
                                <Link
                                  to={`/partner/offers/${offer.id}`}
                                  className="btn btn-outline-primary btn-sm"
                                >
                                  View Details
                                </Link>
                                {isActive && isVerified && (
                                  <Link
                                    to={`/partner/offers/${offer.id}/edit`}
                                    className="btn btn-outline-secondary btn-sm"
                                  >
                                    Edit
                                  </Link>
                                )}
                                {isActive && (
                                  <button
                                    type="button"
                                    className="btn btn-outline-danger btn-sm"
                                    onClick={() => openWithdrawModal(offer)}
                                  >
                                    Withdraw
                                  </button>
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
          </>
        )}
      </div>

      <ConfirmModal
        isOpen={Boolean(withdrawTarget)}
        title="Withdraw Resource Offer"
        message={
          withdrawTarget
            ? `Withdraw Offer #${withdrawTarget.id} ("${withdrawTarget.resourceName}", status: ${withdrawTarget.status})? Withdrawing prevents this offer from being allocated to community needs.`
            : ''
        }
        confirmLabel="Confirm Withdraw"
        confirmVariant="danger"
        submitting={withdrawing}
        onConfirm={handleConfirmWithdraw}
        onCancel={() => !withdrawing && setWithdrawTarget(null)}
      >
        <div>
          <label htmlFor="list-withdraw-reason" className="form-label small">
            Withdrawal Reason
          </label>
          <textarea
            id="list-withdraw-reason"
            className={`form-control ${withdrawError ? 'is-invalid' : ''}`}
            rows="3"
            maxLength={1000}
            value={withdrawReason}
            onChange={(e) => {
              setWithdrawReason(e.target.value);
              if (e.target.value.trim()) {
                setWithdrawError('');
              }
            }}
            placeholder="Explain why this offer is being withdrawn"
            disabled={withdrawing}
          />
          {withdrawError && <div className="invalid-feedback">{withdrawError}</div>}
        </div>
      </ConfirmModal>
    </div>
  );
}
