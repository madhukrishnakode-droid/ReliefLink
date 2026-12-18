import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  approveOrganization,
  getOrganizations,
  rejectOrganization
} from '../../api/partnerApi';
import ConfirmModal from '../../components/ConfirmModal';
import StatusBadge from '../../components/StatusBadge';
import { ORGANIZATION_TYPES, VERIFICATION_STATUSES } from '../../utils/constants';

function formatDate(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleDateString();
}

export default function CoordinatorPartnersList() {
  const [searchParams] = useSearchParams();
  const [organizations, setOrganizations] = useState([]);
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
    type: searchParams.get('type') || '',
    area: searchParams.get('area') || '',
    status: searchParams.get('status') || '',
    sort: 'createdAt,desc',
    page: 0,
    size: 10
  }));
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [modalState, setModalState] = useState({
    open: false,
    mode: null,
    target: null
  });
  const [remarks, setRemarks] = useState('');
  const [reason, setReason] = useState('');
  const [reasonError, setReasonError] = useState('');
  const [submittingDecision, setSubmittingDecision] = useState(false);

  const loadOrganizations = useCallback(async (queryParams) => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getOrganizations(queryParams);
      setOrganizations(data.content || []);
      setPageInfo({
        page: data.page ?? 0,
        size: data.size ?? 10,
        totalElements: data.totalElements ?? 0,
        totalPages: data.totalPages ?? 0,
        first: Boolean(data.first),
        last: Boolean(data.last)
      });
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load partner organizations.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOrganizations(filters);
  }, [filters, loadOrganizations]);

  const handleFilterChange = (field) => (event) => {
    const value = event.target.value;
    setFilters((prev) => ({
      ...prev,
      [field]: value,
      page: 0
    }));
  };

  const handleResetFilters = () => {
    setFilters({
      search: '',
      type: '',
      area: '',
      status: '',
      sort: 'createdAt,desc',
      page: 0,
      size: 10
    });
  };

  const openApproveModal = (org) => {
    setRemarks('');
    setReason('');
    setReasonError('');
    setApiError('');
    setModalState({ open: true, mode: 'APPROVE', target: org });
  };

  const openRejectModal = (org) => {
    setRemarks('');
    setReason('');
    setReasonError('');
    setApiError('');
    setModalState({ open: true, mode: 'REJECT', target: org });
  };

  const closeModal = () => {
    if (submittingDecision) {
      return;
    }
    setModalState({ open: false, mode: null, target: null });
    setReasonError('');
  };

  const handleConfirmDecision = async () => {
    if (!modalState.target || submittingDecision) {
      return;
    }

    if (modalState.mode === 'REJECT' && !reason.trim()) {
      setReasonError('Rejection reason is required.');
      return;
    }

    setSubmittingDecision(true);
    setApiError('');
    setActionMessage('');

    try {
      if (modalState.mode === 'APPROVE') {
        await approveOrganization(modalState.target.id, remarks);
        setActionMessage(`Organization "${modalState.target.name}" has been approved.`);
      } else {
        await rejectOrganization(modalState.target.id, reason.trim());
        setActionMessage(`Organization "${modalState.target.name}" has been rejected.`);
      }
      setModalState({ open: false, mode: null, target: null });
      await loadOrganizations(filters);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to process verification decision.');
      setModalState({ open: false, mode: null, target: null });
      await loadOrganizations(filters);
    } finally {
      setSubmittingDecision(false);
    }
  };

  return (
    <div className="card shadow-sm">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Partner Organizations</h1>
            <p className="text-muted small mb-0">
              Search, filter, and review partner organization verification applications.
            </p>
          </div>
          <span className="badge bg-secondary">{pageInfo.totalElements} total</span>
        </div>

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

        <div className="row g-2 mb-3">
          <div className="col-md-3">
            <label htmlFor="filter-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="filter-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Organization or contact name"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>

          <div className="col-md-2">
            <label htmlFor="filter-type" className="form-label small mb-1">
              Type
            </label>
            <select
              id="filter-type"
              className="form-select form-select-sm"
              value={filters.type}
              onChange={handleFilterChange('type')}
            >
              <option value="">All Types</option>
              {ORGANIZATION_TYPES.map((orgType) => (
                <option key={orgType} value={orgType}>
                  {orgType}
                </option>
              ))}
            </select>
          </div>

          <div className="col-md-2">
            <label htmlFor="filter-area" className="form-label small mb-1">
              Service Area
            </label>
            <input
              id="filter-area"
              type="text"
              className="form-control form-control-sm"
              placeholder="Filter by area"
              value={filters.area}
              onChange={handleFilterChange('area')}
            />
          </div>

          <div className="col-md-2">
            <label htmlFor="filter-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="filter-status"
              className="form-select form-select-sm"
              value={filters.status}
              onChange={handleFilterChange('status')}
            >
              <option value="">All Statuses</option>
              <option value={VERIFICATION_STATUSES.PENDING}>PENDING</option>
              <option value={VERIFICATION_STATUSES.VERIFIED}>VERIFIED</option>
              <option value={VERIFICATION_STATUSES.REJECTED}>REJECTED</option>
            </select>
          </div>

          <div className="col-md-2">
            <label htmlFor="filter-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="filter-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="createdAt,desc">Newest First</option>
              <option value="createdAt,asc">Oldest First</option>
              <option value="name,asc">Name (A-Z)</option>
              <option value="name,desc">Name (Z-A)</option>
            </select>
          </div>

          <div className="col-md-1 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={handleResetFilters}
            >
              Reset
            </button>
          </div>
        </div>

        {loading ? (
          <div className="d-flex justify-content-center py-4">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading organizations...</span>
            </div>
          </div>
        ) : organizations.length === 0 ? (
          <div className="alert alert-light border text-center mb-0">
            No partner organizations match your current filters.
          </div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Organization Name</th>
                    <th>Type</th>
                    <th>Contact Person</th>
                    <th>Service Area</th>
                    <th>Registered</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {organizations.map((org) => (
                    <tr key={org.id}>
                      <td>{org.id}</td>
                      <td className="fw-medium">{org.name}</td>
                      <td>{org.type}</td>
                      <td>{org.contactPerson}</td>
                      <td>{org.serviceArea}</td>
                      <td>{formatDate(org.createdAt)}</td>
                      <td>
                        <StatusBadge status={org.verificationStatus} />
                      </td>
                      <td>
                        <div className="d-flex flex-wrap gap-1">
                          <Link
                            to={`/coordinator/partners/${org.id}`}
                            className="btn btn-outline-primary btn-sm"
                          >
                            View Details
                          </Link>
                          {org.verificationStatus === VERIFICATION_STATUSES.PENDING && (
                            <>
                              <button
                                type="button"
                                className="btn btn-success btn-sm"
                                onClick={() => openApproveModal(org)}
                              >
                                Approve
                              </button>
                              <button
                                type="button"
                                className="btn btn-danger btn-sm"
                                onClick={() => openRejectModal(org)}
                              >
                                Reject
                              </button>
                            </>
                          )}
                        </div>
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

      <ConfirmModal
        isOpen={modalState.open && modalState.mode === 'APPROVE'}
        title="Approve Partner Organization"
        message={`Confirm approval for "${modalState.target?.name}".`}
        confirmLabel="Confirm Approve"
        confirmVariant="success"
        submitting={submittingDecision}
        onConfirm={handleConfirmDecision}
        onCancel={closeModal}
      >
        <div>
          <label htmlFor="list-approve-remarks" className="form-label small">
            Approval Remarks (Optional)
          </label>
          <textarea
            id="list-approve-remarks"
            className="form-control"
            rows="2"
            maxLength={1000}
            value={remarks}
            onChange={(e) => setRemarks(e.target.value)}
            placeholder="Optional verification notes"
            disabled={submittingDecision}
          />
        </div>
      </ConfirmModal>

      <ConfirmModal
        isOpen={modalState.open && modalState.mode === 'REJECT'}
        title="Reject Partner Organization"
        message={`Provide a clear rejection reason for "${modalState.target?.name}".`}
        confirmLabel="Confirm Reject"
        confirmVariant="danger"
        submitting={submittingDecision}
        onConfirm={handleConfirmDecision}
        onCancel={closeModal}
      >
        <div>
          <label htmlFor="list-reject-reason" className="form-label small">
            Rejection Reason
          </label>
          <textarea
            id="list-reject-reason"
            className={`form-control ${reasonError ? 'is-invalid' : ''}`}
            rows="3"
            maxLength={1000}
            value={reason}
            onChange={(e) => {
              setReason(e.target.value);
              if (e.target.value.trim()) {
                setReasonError('');
              }
            }}
            placeholder="Explain why the application is rejected"
            disabled={submittingDecision}
          />
          {reasonError && <div className="invalid-feedback">{reasonError}</div>}
        </div>
      </ConfirmModal>
    </div>
  );
}
