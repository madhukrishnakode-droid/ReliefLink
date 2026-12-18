import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { createAllocation } from '../../../api/allocationApi';
import { getMatchingOffersForNeed } from '../../../api/matchingApi';
import { getNeedById } from '../../../api/needApi';
import ConfirmModal from '../../../components/ConfirmModal';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import QuantityProgressBar from '../../../components/QuantityProgressBar';
import { FRACTIONAL_UNITS } from '../../../utils/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

function generateRequestId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `alloc-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export default function CoordinatorMatchingOffers() {
  const { needId } = useParams();
  const [need, setNeed] = useState(null);
  const [offersPage, setOffersPage] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [successInfo, setSuccessInfo] = useState(null);

  const [filters, setFilters] = useState({
    search: '',
    area: '',
    sameAreaOnly: false,
    page: 0,
    size: 10
  });

  const [selectedOffer, setSelectedOffer] = useState(null);
  const [allocatedQty, setAllocatedQty] = useState('');
  const [requestId, setRequestId] = useState('');
  const [qtyError, setQtyError] = useState('');
  const [modalError, setModalError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const needData = await getNeedById(needId);
      setNeed(needData);
      const offersData = await getMatchingOffersForNeed(needId, filters);
      setOffersPage(offersData);
    } catch (error) {
      setOffersPage(null);
      setApiError(
        error?.response?.data?.message || 'Unable to load compatible resource offers for this community need.'
      );
    } finally {
      setLoading(false);
    }
  }, [needId, filters]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openAllocationModal = (offer) => {
    setSelectedOffer(offer);
    setAllocatedQty(String(offer.maxAllocatableQuantity ?? ''));
    setRequestId(generateRequestId());
    setQtyError('');
    setModalError('');
  };

  const closeModal = () => {
    if (submitting) {
      return;
    }
    setSelectedOffer(null);
    setAllocatedQty('');
    setQtyError('');
    setModalError('');
  };

  const validateQuantityInput = () => {
    const num = Number(allocatedQty);
    if (!allocatedQty || !Number.isFinite(num) || num <= 0) {
      setQtyError('Allocated quantity must be greater than zero.');
      return false;
    }
    if (!FRACTIONAL_UNITS.includes(need.unit) && !Number.isInteger(num)) {
      setQtyError(`Unit ${need.unit} requires a whole-number quantity.`);
      return false;
    }
    const maxAllowed = Number(selectedOffer.maxAllocatableQuantity ?? 0);
    if (num > maxAllowed) {
      setQtyError(`Allocated quantity cannot exceed ${maxAllowed} ${need.unit}.`);
      return false;
    }
    setQtyError('');
    return true;
  };

  const handleConfirmAllocation = async () => {
    if (!selectedOffer || !need || !validateQuantityInput()) {
      return;
    }
    setSubmitting(true);
    setModalError('');
    try {
      const created = await createAllocation({
        needId: need.id,
        offerId: selectedOffer.id,
        allocatedQty: Number(allocatedQty),
        requestId
      });
      setSelectedOffer(null);
      setSuccessInfo(created);
      await loadData();
    } catch (error) {
      setModalError(
        error?.response?.data?.message || 'Allocation could not be reserved. Latest quantities have been refreshed.'
      );
      await loadData();
    } finally {
      setSubmitting(false);
    }
  };

  const offers = offersPage?.content || [];

  return (
    <div className="row justify-content-center">
      <div className="col-lg-11">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div className="d-flex gap-2">
            <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/matching">
              &larr; Back to Eligible Needs
            </Link>
            <Link className="btn btn-outline-primary btn-sm" to="/coordinator/allocations">
              View Allocations
            </Link>
          </div>
          {need && (
            <Link className="btn btn-outline-dark btn-sm" to={`/coordinator/needs/${need.id}`}>
              View Need Details
            </Link>
          )}
        </div>

        <div className="alert alert-info small">
          <strong>Resource Coordination Notice:</strong> Allocations reserve compatible partner offers manually confirmed
          by the field coordinator. ReliefLink does not perform emergency dispatch.
        </div>

        {successInfo && (
          <div className="alert alert-success d-flex flex-wrap justify-content-between align-items-center gap-2" role="status">
            <span>
              Allocation #{successInfo.id} created ({successInfo.allocatedQty} {successInfo.unit} reserved from Offer #
              {successInfo.offerId}).
            </span>
            <Link className="btn btn-sm btn-success" to={`/coordinator/allocations/${successInfo.id}`}>
              View Allocation #{successInfo.id}
            </Link>
          </div>
        )}

        {apiError && (
          <div className="alert alert-danger" role="alert">
            {apiError}
          </div>
        )}

        {need && (
          <div className="card shadow-sm mb-4">
            <div className="card-body p-4">
              <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                  <h1 className="h4 mb-1">
                    Matching Offers for Need #{need.id}: {need.category}
                  </h1>
                  <div className="text-muted small">
                    Area: {need.area} &middot; Unit: {need.unit} &middot; Valid Until: {formatDateTime(need.validUntil)}
                  </div>
                </div>
                <div className="d-flex gap-2">
                  <UrgencyBadge urgency={need.urgency} />
                  <NeedStatusBadge status={need.status} />
                </div>
              </div>

              <QuantityProgressBar
                label="Need Allocation Status"
                total={need.quantity}
                reserved={need.allocatedQuantity ?? 0}
                delivered={need.verifiedDeliveredQuantity ?? 0}
                remaining={need.remainingQuantity}
                unit={need.unit}
                indicator={need.allocationIndicator}
              />
            </div>
          </div>
        )}

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h2 className="h5 mb-3">Compatible Verified Resource Offers</h2>

            <div className="row g-2 mb-3">
              <div className="col-md-4">
                <label htmlFor="match-offer-search" className="form-label small mb-1">
                  Search Offers
                </label>
                <input
                  id="match-offer-search"
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Offer ID, resource name, or partner"
                  value={filters.search}
                  onChange={(e) => setFilters((prev) => ({ ...prev, search: e.target.value, page: 0 }))}
                />
              </div>
              <div className="col-md-3">
                <label htmlFor="match-offer-area" className="form-label small mb-1">
                  Filter by Area
                </label>
                <input
                  id="match-offer-area"
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="Area"
                  value={filters.area}
                  onChange={(e) => setFilters((prev) => ({ ...prev, area: e.target.value, page: 0 }))}
                />
              </div>
              <div className="col-md-3 d-flex align-items-end">
                <div className="form-check mb-1">
                  <input
                    id="match-same-area"
                    type="checkbox"
                    className="form-check-input"
                    checked={filters.sameAreaOnly}
                    onChange={(e) => setFilters((prev) => ({ ...prev, sameAreaOnly: e.target.checked, page: 0 }))}
                  />
                  <label htmlFor="match-same-area" className="form-check-label small">
                    Same Area Only
                  </label>
                </div>
              </div>
              <div className="col-md-2 d-flex align-items-end">
                <button
                  type="button"
                  className="btn btn-outline-secondary btn-sm w-100"
                  onClick={() =>
                    setFilters({ search: '', area: '', sameAreaOnly: false, page: 0, size: 10 })
                  }
                >
                  Reset
                </button>
              </div>
            </div>

            {loading ? (
              <div className="d-flex justify-content-center py-4">
                <div className="spinner-border text-primary" role="status">
                  <span className="visually-hidden">Loading compatible offers...</span>
                </div>
              </div>
            ) : offers.length === 0 ? (
              <div className="alert alert-warning mb-0">
                No compatible verified resource offers are currently available for this need.
              </div>
            ) : (
              <>
                <div className="table-responsive">
                  <table className="table table-hover align-middle">
                    <thead className="table-light">
                      <tr>
                        <th>Offer</th>
                        <th>Partner Organization</th>
                        <th>Area Match</th>
                        <th>Offered / Remaining</th>
                        <th>Max Allocatable</th>
                        <th>Available Until</th>
                        <th>Status</th>
                        <th>Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {offers.map((offer) => (
                        <tr key={offer.id}>
                          <td>
                            <div className="fw-medium">{offer.resourceName}</div>
                            <div className="small text-muted">
                              #{offer.id} &middot; {offer.category}
                            </div>
                          </td>
                          <td>
                            <div>{offer.partnerName}</div>
                            <span className="badge bg-success-subtle text-success border">VERIFIED</span>
                          </td>
                          <td>
                            <div>{offer.area}</div>
                            {offer.sameArea ? (
                              <span className="badge bg-success">Same Area</span>
                            ) : (
                              <span className="badge bg-warning text-dark">Cross-Area Match</span>
                            )}
                          </td>
                          <td>
                            <div>
                              {offer.offeredQuantity} {offer.unit}
                            </div>
                            <div className="small text-muted">
                              Remaining: {offer.remainingAllocatableQuantity} {offer.unit}
                            </div>
                          </td>
                          <td className="fw-semibold">
                            {offer.maxAllocatableQuantity} {offer.unit}
                            {offer.fullNeedCoverage && (
                              <div>
                                <span className="badge bg-info text-dark">Full Coverage</span>
                              </div>
                            )}
                          </td>
                          <td>{formatDateTime(offer.availableUntil)}</td>
                          <td>
                            <OfferStatusBadge status={offer.status} availableFrom={offer.availableFrom} />
                          </td>
                          <td>
                            <button
                              type="button"
                              className="btn btn-sm btn-primary"
                              onClick={() => openAllocationModal(offer)}
                            >
                              Allocate
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {offersPage && (
                  <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
                    <span className="small text-muted">
                      Page {offersPage.page + 1} of {Math.max(1, offersPage.totalPages)} ({offersPage.totalElements} compatible offer
                      {offersPage.totalElements === 1 ? '' : 's'})
                    </span>
                    <div className="d-flex gap-2">
                      <button
                        type="button"
                        className="btn btn-outline-secondary btn-sm"
                        disabled={offersPage.first}
                        onClick={() => setFilters((prev) => ({ ...prev, page: Math.max(0, prev.page - 1) }))}
                      >
                        Previous
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline-secondary btn-sm"
                        disabled={offersPage.last}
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

        <ConfirmModal
          isOpen={Boolean(selectedOffer)}
          title={selectedOffer ? `Allocate Offer #${selectedOffer.id} to Need #${need?.id}` : 'Confirm Allocation'}
          message={
            selectedOffer && need
              ? `Reserve resources from "${selectedOffer.resourceName}" (${selectedOffer.partnerName}) in ${selectedOffer.area}.`
              : ''
          }
          confirmLabel="Confirm Allocation"
          confirmVariant="primary"
          submitting={submitting}
          onConfirm={handleConfirmAllocation}
          onCancel={closeModal}
        >
          {selectedOffer && need && (
            <div>
              {modalError && (
                <div className="alert alert-danger py-2 small" role="alert">
                  {modalError}
                </div>
              )}
              {!selectedOffer.sameArea && (
                <div className="alert alert-warning py-2 small">
                  Cross-Area Allocation: Need area ({need.area}) differs from Offer area ({selectedOffer.area}).
                </div>
              )}
              <div className="small text-muted mb-2">
                <div>Need Remaining: {need.remainingQuantity} {need.unit}</div>
                <div>Offer Remaining: {selectedOffer.remainingAllocatableQuantity} {selectedOffer.unit}</div>
                <div>
                  <strong>Maximum Allocatable:</strong> {selectedOffer.maxAllocatableQuantity} {need.unit}
                </div>
              </div>
              <label htmlFor="allocation-qty-input" className="form-label small fw-medium">
                Quantity to Reserve ({need.unit})
              </label>
              <input
                id="allocation-qty-input"
                type="number"
                step={FRACTIONAL_UNITS.includes(need.unit) ? '0.01' : '1'}
                min={FRACTIONAL_UNITS.includes(need.unit) ? '0.01' : '1'}
                max={selectedOffer.maxAllocatableQuantity}
                className={`form-control ${qtyError ? 'is-invalid' : ''}`}
                value={allocatedQty}
                onChange={(e) => {
                  setAllocatedQty(e.target.value);
                  setQtyError('');
                }}
                disabled={submitting}
              />
              {qtyError && <div className="invalid-feedback">{qtyError}</div>}
            </div>
          )}
        </ConfirmModal>
      </div>
    </div>
  );
}
