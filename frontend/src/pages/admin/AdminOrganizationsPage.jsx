import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  approveAdminOrganization,
  getAdminOrganizations,
  rejectAdminOrganization
} from '../../api/adminApi';
import ConfirmModal from '../../components/ConfirmModal';
import StatusBadge from '../../components/StatusBadge';
import { ORGANIZATION_TYPES, VERIFICATION_STATUSES } from '../../utils/constants';

const ORG_TABS = [
  { key: VERIFICATION_STATUSES.PENDING, label: 'Pending Review' },
  { key: VERIFICATION_STATUSES.VERIFIED, label: 'Verified' },
  { key: VERIFICATION_STATUSES.REJECTED, label: 'Rejected' },
  { key: '', label: 'All Organizations' }
];

function formatDate(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleDateString();
}

export default function AdminOrganizationsPage() {
  const [searchParams] = useSearchParams();
  const [filters, setFilters] = useState(() => ({
    search: searchParams.get('search') || '',
    type: searchParams.get('type') || '',
    area: searchParams.get('area') || '',
    status: searchParams.get('status') ?? VERIFICATION_STATUSES.PENDING,
    sort: 'createdAt,desc',
    page: 0,
    size: 10
  }));
  const [showMoreFilters, setShowMoreFilters] = useState(false);
  const [organizations, setOrganizations] = useState([]);
  const [pageInfo, setPageInfo] = useState({
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true
  });
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [modalState, setModalState] = useState({ open: false, mode: null, target: null });
  const [remarks, setRemarks] = useState('');
  const [reason, setReason] = useState('');
  const [reasonError, setReasonError] = useState('');
  const [submittingDecision, setSubmittingDecision] = useState(false);

  const loadOrganizations = useCallback(async (queryParams) => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getAdminOrganizations(queryParams);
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

  const handleConfirmDecision = async () => {
    if (!modalState.target || !modalState.mode || submittingDecision) return;
    if (modalState.mode === 'REJECT' && !reason.trim()) {
      setReasonError('Rejection reason is required.');
      return;
    }

    setSubmittingDecision(true);
    setApiError('');
    setActionMessage('');
    try {
      if (modalState.mode === 'APPROVE') {
        await approveAdminOrganization(modalState.target.id, remarks);
        setActionMessage(`Organization "${modalState.target.name}" verified successfully.`);
      } else {
        await rejectAdminOrganization(modalState.target.id, reason.trim());
        setActionMessage(`Organization "${modalState.target.name}" rejected.`);
      }
      setModalState({ open: false, mode: null, target: null });
      await loadOrganizations(filters);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to complete verification decision.');
      setModalState({ open: false, mode: null, target: null });
    } finally {
      setSubmittingDecision(false);
    }
  };

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="mb-3">
          <h1 className="h4 mb-1">Partner Organization Verification</h1>
          <p className="text-muted small mb-0">
            Review partner applications, verify eligible organizations, and record clear rejection feedback.
          </p>
        </div>

        <div className="rl-workspace-tabs" role="tablist" aria-label="Organization verification status tabs">
          {ORG_TABS.map((tab) => (
            <button
              key={tab.key || 'ALL'}
              type="button"
              role="tab"
              aria-selected={filters.status === tab.key}
              className={`btn btn-sm border-0 rl-workspace-tab${filters.status === tab.key ? ' active' : ''}`}
              onClick={() => setFilters((prev) => ({ ...prev, status: tab.key, page: 0 }))}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="row g-2 mb-3 align-items-end">
          <div className="col-12 col-md-5">
            <label htmlFor="admin-org-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="admin-org-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Organization name or contact person..."
              value={filters.search}
              onChange={(e) => setFilters((prev) => ({ ...prev, search: e.target.value, page: 0 }))}
            />
          </div>
          <div className="col-12 col-md-7 d-flex justify-content-md-end gap-2">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              onClick={() => setShowMoreFilters((prev) => !prev)}
            >
              {showMoreFilters ? 'Hide Filters' : 'More Filters'}
            </button>
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              onClick={() =>
                setFilters((prev) => ({ ...prev, search: '', type: '', area: '', page: 0 }))
              }
            >
              Clear
            </button>
          </div>
        </div>

        {showMoreFilters && (
          <div className="row g-2 mb-3 p-3 bg-light rounded border">
            <div className="col-md-6">
              <label htmlFor="admin-org-type" className="form-label small mb-1">
                Organization Type
              </label>
              <select
                id="admin-org-type"
                className="form-select form-select-sm"
                value={filters.type}
                onChange={(e) => setFilters((prev) => ({ ...prev, type: e.target.value, page: 0 }))}
              >
                <option value="">All Types</option>
                {ORGANIZATION_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </select>
            </div>
            <div className="col-md-6">
              <label htmlFor="admin-org-area" className="form-label small mb-1">
                Service Area
              </label>
              <input
                id="admin-org-area"
                type="text"
                className="form-control form-control-sm"
                placeholder="Filter by area..."
                value={filters.area}
                onChange={(e) => setFilters((prev) => ({ ...prev, area: e.target.value, page: 0 }))}
              />
            </div>
          </div>
        )}

        {actionMessage && (
          <div className="alert alert-success py-2 small" role="status">
            {actionMessage}
          </div>
        )}
        {apiError && (
          <div className="alert alert-danger py-2 small" role="alert">
            {apiError}
          </div>
        )}

        {loading ? (
          <div className="text-center py-4 text-muted">Loading partner organizations...</div>
        ) : organizations.length === 0 ? (
          <div className="alert alert-light border text-muted mb-0">
            No partner organizations match the selected tab and filters.
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th>Organization</th>
                  <th>Type</th>
                  <th>Service Area</th>
                  <th>Contact</th>
                  <th>Status</th>
                  <th>Submitted</th>
                  <th className="text-end">Actions</th>
                </tr>
              </thead>
              <tbody>
                {organizations.map((org) => (
                  <tr key={org.id}>
                    <td>
                      <div className="fw-semibold">{org.name}</div>
                      {org.certificateNumber && (
                        <div className="small text-muted">
                          Cert #{org.certificateNumber}
                          {org.hasCertificate ? ' • File attached' : ''}
                        </div>
                      )}
                    </td>
                    <td className="small">{org.type}</td>
                    <td className="small">{org.serviceArea}</td>
                    <td className="small text-muted">
                      {org.contactPerson}
                      <br />
                      {org.contactNumber}
                    </td>
                    <td>
                      <StatusBadge status={org.verificationStatus} />
                    </td>
                    <td className="small text-muted">{formatDate(org.createdAt)}</td>
                    <td className="text-end">
                      <div className="d-inline-flex gap-1">
                        <Link
                          className="btn btn-outline-primary btn-sm"
                          to={`/admin/organizations/${org.id}`}
                        >
                          Review
                        </Link>
                        {org.verificationStatus === VERIFICATION_STATUSES.PENDING && (
                          <>
                            <button
                              type="button"
                              className="btn btn-success btn-sm"
                              onClick={() => {
                                setRemarks('');
                                setModalState({ open: true, mode: 'APPROVE', target: org });
                              }}
                            >
                              Approve
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline-danger btn-sm"
                              onClick={() => {
                                setReason('');
                                setReasonError('');
                                setModalState({ open: true, mode: 'REJECT', target: org });
                              }}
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
        )}

        {pageInfo.totalPages > 1 && (
          <div className="d-flex justify-content-between align-items-center mt-3">
            <span className="small text-muted">
              Page {pageInfo.page + 1} of {pageInfo.totalPages} ({pageInfo.totalElements} organizations)
            </span>
            <div className="btn-group btn-group-sm">
              <button
                type="button"
                className="btn btn-outline-secondary"
                disabled={pageInfo.first}
                onClick={() => setFilters((prev) => ({ ...prev, page: prev.page - 1 }))}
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
        )}
      </div>

      <ConfirmModal
        isOpen={modalState.open}
        title={modalState.mode === 'APPROVE' ? 'Approve Partner Organization' : 'Reject Partner Organization'}
        confirmLabel={modalState.mode === 'APPROVE' ? 'Confirm Approval' : 'Confirm Rejection'}
        confirmVariant={modalState.mode === 'APPROVE' ? 'success' : 'danger'}
        submitting={submittingDecision}
        onCancel={() => setModalState({ open: false, mode: null, target: null })}
        onConfirm={handleConfirmDecision}
      >
        <p className="mb-2">
          Organization: <strong>{modalState.target?.name}</strong>
        </p>
        {modalState.mode === 'APPROVE' ? (
          <div>
            <label htmlFor="admin-approve-remarks" className="form-label small fw-semibold">
              Verification Remarks (optional)
            </label>
            <textarea
              id="admin-approve-remarks"
              rows={2}
              className="form-control"
              value={remarks}
              onChange={(e) => setRemarks(e.target.value)}
            />
          </div>
        ) : (
          <div>
            <label htmlFor="admin-reject-reason" className="form-label small fw-semibold">
              Rejection Reason (required)
            </label>
            <textarea
              id="admin-reject-reason"
              rows={3}
              className={`form-control${reasonError ? ' is-invalid' : ''}`}
              value={reason}
              onChange={(e) => {
                setReason(e.target.value);
                if (reasonError) setReasonError('');
              }}
            />
            {reasonError && <div className="invalid-feedback">{reasonError}</div>}
          </div>
        )}
      </ConfirmModal>
    </div>
  );
}
