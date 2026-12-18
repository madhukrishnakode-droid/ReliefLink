import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  activateUser,
  approveCoordinator,
  createCoordinator,
  deactivateUser,
  getAdminCoordinators,
  rejectCoordinator,
  updateCoordinatorAreas
} from '../../api/adminApi';
import ConfirmModal from '../../components/ConfirmModal';
import { COORDINATOR_APPROVAL_STATUSES, formatDashboardDateTime } from '../../utils/constants';

function parseAreaInput(raw) {
  return String(raw || '')
    .split(/[\n,]+/)
    .map((s) => s.trim())
    .filter(Boolean);
}

const TABS = [
  { key: COORDINATOR_APPROVAL_STATUSES.PENDING, label: 'Pending' },
  { key: COORDINATOR_APPROVAL_STATUSES.APPROVED, label: 'Approved' },
  { key: COORDINATOR_APPROVAL_STATUSES.REJECTED, label: 'Rejected' }
];

function normalizeTab(raw) {
  const upper = String(raw || '').trim().toUpperCase();
  return TABS.some((t) => t.key === upper) ? upper : COORDINATOR_APPROVAL_STATUSES.APPROVED;
}

export default function AdminCoordinatorsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [activeTab, setActiveTab] = useState(() => normalizeTab(searchParams.get('tab')));
  const [search, setSearch] = useState('');
  const [activeFilter, setActiveFilter] = useState('');
  const [coordinators, setCoordinators] = useState([]);
  const [pendingCount, setPendingCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [createForm, setCreateForm] = useState({ name: '', email: '', password: '', areasText: '' });
  const [createError, setCreateError] = useState('');

  const [areasModal, setAreasModal] = useState({ open: false, coordinator: null, areasText: '' });
  const [reviewModal, setReviewModal] = useState({
    open: false,
    mode: null,
    coordinator: null,
    remarks: '',
    areasText: '',
    reason: '',
    reasonError: ''
  });
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const paramTab = searchParams.get('tab');
    if (paramTab) {
      setActiveTab(normalizeTab(paramTab));
    }
  }, [searchParams]);

  const loadCoordinators = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getAdminCoordinators({
        search,
        active: activeTab === COORDINATOR_APPROVAL_STATUSES.APPROVED ? activeFilter : '',
        approvalStatus: activeTab
      });
      setCoordinators(data?.content || []);
      if (activeTab === COORDINATOR_APPROVAL_STATUSES.PENDING) {
        setPendingCount(data?.totalElements ?? (data?.content || []).length);
      } else {
        try {
          const pendingRes = await getAdminCoordinators({
            approvalStatus: COORDINATOR_APPROVAL_STATUSES.PENDING,
            size: 1
          });
          setPendingCount(pendingRes?.totalElements ?? 0);
        } catch {
          // Ignore background badge count error when primary list succeeds
        }
      }
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to load Field Coordinators.');
    } finally {
      setLoading(false);
    }
  }, [search, activeFilter, activeTab]);

  useEffect(() => {
    loadCoordinators();
  }, [loadCoordinators]);

  const handleSelectTab = (tabKey) => {
    setActiveTab(tabKey);
    setActionMessage('');
    setApiError('');
    setSearchParams(tabKey === COORDINATOR_APPROVAL_STATUSES.APPROVED ? {} : { tab: tabKey });
  };

  const handleCreateSubmit = async () => {
    if (submitting) return;
    if (!createForm.name.trim() || !createForm.email.trim() || createForm.password.length < 8) {
      setCreateError('Name, valid email, and password (at least 8 characters) are required.');
      return;
    }
    setSubmitting(true);
    setCreateError('');
    setActionMessage('');
    try {
      const created = await createCoordinator({
        name: createForm.name.trim(),
        email: createForm.email.trim(),
        password: createForm.password,
        assignedAreas: parseAreaInput(createForm.areasText)
      });
      setActionMessage(`Field Coordinator "${created.name}" (${created.email}) created successfully.`);
      setShowCreateModal(false);
      setCreateForm({ name: '', email: '', password: '', areasText: '' });
      await loadCoordinators();
    } catch (err) {
      setCreateError(err?.response?.data?.message || 'Unable to create Field Coordinator.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveAreas = async () => {
    if (!areasModal.coordinator || submitting) return;
    setSubmitting(true);
    setApiError('');
    setActionMessage('');
    try {
      const updated = await updateCoordinatorAreas(
        areasModal.coordinator.id,
        parseAreaInput(areasModal.areasText)
      );
      setActionMessage(
        `Updated assigned service areas for ${updated.name}: ${
          (updated.assignedAreas || []).length > 0 ? updated.assignedAreas.join(', ') : 'None assigned'
        }.`
      );
      setAreasModal({ open: false, coordinator: null, areasText: '' });
      await loadCoordinators();
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to update coordinator service areas.');
      setAreasModal({ open: false, coordinator: null, areasText: '' });
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleStatus = async (coord) => {
    setApiError('');
    setActionMessage('');
    try {
      const updated = coord.active
        ? await deactivateUser(coord.id)
        : await activateUser(coord.id);
      setActionMessage(
        `Field Coordinator "${updated.name}" is now ${updated.active ? 'Active' : 'Inactive'}.`
      );
      await loadCoordinators();
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to update coordinator status.');
    }
  };

  const handleConfirmReview = async () => {
    if (!reviewModal.coordinator || submitting) return;
    if (reviewModal.mode === 'REJECT' && !reviewModal.reason.trim()) {
      setReviewModal((prev) => ({ ...prev, reasonError: 'Rejection reason is required.' }));
      return;
    }

    setSubmitting(true);
    setApiError('');
    setActionMessage('');
    try {
      if (reviewModal.mode === 'APPROVE') {
        const areas = parseAreaInput(reviewModal.areasText);
        const approved = await approveCoordinator(reviewModal.coordinator.id, {
          remarks: reviewModal.remarks,
          assignedAreas: areas.length > 0 ? areas : undefined
        });
        setActionMessage(
          `Approved Field Coordinator "${approved.name}" (${approved.email})${
            (approved.assignedAreas || []).length > 0
              ? ` with authorized areas: ${approved.assignedAreas.join(', ')}.`
              : '. Assign authorized service areas when ready.'
          }`
        );
      } else {
        const rejected = await rejectCoordinator(
          reviewModal.coordinator.id,
          reviewModal.reason.trim()
        );
        setActionMessage(
          `Rejected Field Coordinator registration for "${rejected.name}" (${rejected.email}).`
        );
      }
      setReviewModal({
        open: false,
        mode: null,
        coordinator: null,
        remarks: '',
        areasText: '',
        reason: '',
        reasonError: ''
      });
      await loadCoordinators();
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to process coordinator decision.');
      setReviewModal((prev) => ({ ...prev, open: false }));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Field Coordinator Management</h1>
            <p className="text-muted small mb-0">
              Review Field Coordinator registrations, approve or reject applicants, and assign authorized service areas.
            </p>
          </div>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={() => {
              setCreateError('');
              setShowCreateModal(true);
            }}
          >
            + Create Field Coordinator
          </button>
        </div>

        <ul className="nav nav-tabs mb-3" role="tablist">
          {TABS.map((tab) => (
            <li className="nav-item" key={tab.key} role="presentation">
              <button
                type="button"
                role="tab"
                aria-selected={activeTab === tab.key}
                className={`nav-link${activeTab === tab.key ? ' active fw-semibold' : ''}`}
                onClick={() => handleSelectTab(tab.key)}
              >
                {tab.label}
                {tab.key === COORDINATOR_APPROVAL_STATUSES.PENDING && pendingCount > 0 && (
                  <span className="badge bg-warning text-dark ms-2">{pendingCount}</span>
                )}
              </button>
            </li>
          ))}
        </ul>

        <div className="row g-2 mb-3">
          <div className="col-md-6">
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search coordinators by name, email, or requested/assigned area..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
          {activeTab === COORDINATOR_APPROVAL_STATUSES.APPROVED && (
            <div className="col-md-3">
              <select
                className="form-select form-select-sm"
                value={activeFilter}
                onChange={(e) => setActiveFilter(e.target.value)}
              >
                <option value="">All Statuses</option>
                <option value="true">Active</option>
                <option value="false">Inactive</option>
              </select>
            </div>
          )}
        </div>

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
          <div className="text-center py-4 text-muted">Loading Field Coordinators...</div>
        ) : coordinators.length === 0 ? (
          <div className="alert alert-light border text-muted mb-0">
            {activeTab === COORDINATOR_APPROVAL_STATUSES.PENDING
              ? 'No pending Field Coordinator registrations right now.'
              : activeTab === COORDINATOR_APPROVAL_STATUSES.REJECTED
                ? 'No rejected Field Coordinator registrations found.'
                : 'No approved Field Coordinators found. Create or approve one to start coordinating service areas.'}
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th>Coordinator</th>
                  {activeTab === COORDINATOR_APPROVAL_STATUSES.APPROVED ? (
                    <>
                      <th>Authorized Service Areas</th>
                      <th>Activity Summary</th>
                      <th>Status</th>
                    </>
                  ) : activeTab === COORDINATOR_APPROVAL_STATUSES.PENDING ? (
                    <>
                      <th>Preferred Service Area (Requested)</th>
                      <th>Submitted</th>
                      <th>Approval Status</th>
                    </>
                  ) : (
                    <>
                      <th>Preferred Service Area</th>
                      <th>Rejection Reason</th>
                      <th>Reviewed</th>
                    </>
                  )}
                  {activeTab !== COORDINATOR_APPROVAL_STATUSES.REJECTED && (
                    <th className="text-end">Actions</th>
                  )}
                </tr>
              </thead>
              <tbody>
                {coordinators.map((c) => (
                  <tr key={c.id}>
                    <td>
                      <div className="fw-semibold">{c.name}</div>
                      <div className="small text-muted">{c.email}</div>
                      {activeTab === COORDINATOR_APPROVAL_STATUSES.APPROVED && (
                        <div className="text-muted" style={{ fontSize: '0.75rem' }}>
                          Created {formatDashboardDateTime(c.createdAt)}
                        </div>
                      )}
                    </td>

                    {activeTab === COORDINATOR_APPROVAL_STATUSES.APPROVED && (
                      <>
                        <td>
                          {(c.assignedAreas || []).length > 0 ? (
                            <div className="d-flex flex-wrap gap-1">
                              {c.assignedAreas.map((area) => (
                                <span key={area} className="badge bg-info text-dark fw-normal">
                                  {area}
                                </span>
                              ))}
                            </div>
                          ) : (
                            <span className="badge bg-warning text-dark">Unassigned</span>
                          )}
                          {c.preferredServiceArea && (
                            <div className="text-muted small mt-1">
                              Requested: {c.preferredServiceArea}
                            </div>
                          )}
                        </td>
                        <td className="small text-muted">
                          Needs: {c.needsCreatedCount} ({c.activeNeedsCount} active)
                          <br />
                          Allocations: {c.activeAllocationsCount} • Dispatches: {c.dispatchesCreatedCount}
                        </td>
                        <td>
                          <span className={`badge ${c.active ? 'bg-success' : 'bg-danger'}`}>
                            {c.active ? 'Active' : 'Inactive'}
                          </span>
                        </td>
                        <td className="text-end">
                          <div className="d-inline-flex gap-1">
                            <button
                              type="button"
                              className="btn btn-outline-primary btn-sm"
                              onClick={() =>
                                setAreasModal({
                                  open: true,
                                  coordinator: c,
                                  areasText: (c.assignedAreas || []).join(', ')
                                })
                              }
                            >
                              Assign Areas
                            </button>
                            <button
                              type="button"
                              className={`btn btn-sm ${c.active ? 'btn-outline-danger' : 'btn-outline-success'}`}
                              onClick={() => handleToggleStatus(c)}
                            >
                              {c.active ? 'Deactivate' : 'Activate'}
                            </button>
                          </div>
                        </td>
                      </>
                    )}

                    {activeTab === COORDINATOR_APPROVAL_STATUSES.PENDING && (
                      <>
                        <td>
                          <span className="badge bg-light text-dark border fw-normal">
                            {c.preferredServiceArea || 'Not specified'}
                          </span>
                        </td>
                        <td className="small text-muted">{formatDashboardDateTime(c.createdAt)}</td>
                        <td>
                          <span className="badge bg-warning text-dark">PENDING</span>
                        </td>
                        <td className="text-end">
                          <div className="d-inline-flex gap-1">
                            <button
                              type="button"
                              className="btn btn-success btn-sm"
                              onClick={() =>
                                setReviewModal({
                                  open: true,
                                  mode: 'APPROVE',
                                  coordinator: c,
                                  remarks: '',
                                  areasText: '',
                                  reason: '',
                                  reasonError: ''
                                })
                              }
                            >
                              Approve
                            </button>
                            <button
                              type="button"
                              className="btn btn-outline-danger btn-sm"
                              onClick={() =>
                                setReviewModal({
                                  open: true,
                                  mode: 'REJECT',
                                  coordinator: c,
                                  remarks: '',
                                  areasText: '',
                                  reason: '',
                                  reasonError: ''
                                })
                              }
                            >
                              Reject
                            </button>
                          </div>
                        </td>
                      </>
                    )}

                    {activeTab === COORDINATOR_APPROVAL_STATUSES.REJECTED && (
                      <>
                        <td className="small">{c.preferredServiceArea || 'Not specified'}</td>
                        <td className="small text-danger">{c.approvalRemarks || 'No reason recorded.'}</td>
                        <td className="small text-muted">
                          {c.reviewedAt ? formatDashboardDateTime(c.reviewedAt) : '—'}
                          {c.reviewedByName ? ` by ${c.reviewedByName}` : ''}
                        </td>
                      </>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <ConfirmModal
        isOpen={showCreateModal}
        title="Create Field Coordinator Account"
        confirmLabel="Create Coordinator"
        confirmVariant="primary"
        submitting={submitting}
        onCancel={() => setShowCreateModal(false)}
        onConfirm={handleCreateSubmit}
      >
        {createError && (
          <div className="alert alert-danger py-2 small" role="alert">
            {createError}
          </div>
        )}
        <div className="mb-2">
          <label htmlFor="create-coord-name" className="form-label small fw-semibold">
            Full Name
          </label>
          <input
            id="create-coord-name"
            type="text"
            className="form-control form-control-sm"
            value={createForm.name}
            onChange={(e) => setCreateForm((prev) => ({ ...prev, name: e.target.value }))}
          />
        </div>
        <div className="mb-2">
          <label htmlFor="create-coord-email" className="form-label small fw-semibold">
            Email Address
          </label>
          <input
            id="create-coord-email"
            type="email"
            className="form-control form-control-sm"
            value={createForm.email}
            onChange={(e) => setCreateForm((prev) => ({ ...prev, email: e.target.value }))}
          />
        </div>
        <div className="mb-2">
          <label htmlFor="create-coord-password" className="form-label small fw-semibold">
            Initial Password
          </label>
          <input
            id="create-coord-password"
            type="password"
            className="form-control form-control-sm"
            placeholder="Minimum 8 characters"
            value={createForm.password}
            onChange={(e) => setCreateForm((prev) => ({ ...prev, password: e.target.value }))}
          />
        </div>
        <div className="mb-1">
          <label htmlFor="create-coord-areas" className="form-label small fw-semibold">
            Assigned Service Areas (comma or newline separated)
          </label>
          <textarea
            id="create-coord-areas"
            rows={2}
            className="form-control form-control-sm"
            placeholder="e.g. North District, Central Hub"
            value={createForm.areasText}
            onChange={(e) => setCreateForm((prev) => ({ ...prev, areasText: e.target.value }))}
          />
        </div>
      </ConfirmModal>

      <ConfirmModal
        isOpen={areasModal.open}
        title={`Assign Service Areas — ${areasModal.coordinator?.name || ''}`}
        confirmLabel="Save Areas"
        confirmVariant="primary"
        submitting={submitting}
        onCancel={() => setAreasModal({ open: false, coordinator: null, areasText: '' })}
        onConfirm={handleSaveAreas}
      >
        <p className="text-muted small mb-2">
          Field Coordinators can only manage community needs, matching, allocations, distributions, and
          delivery verifications inside these exact assigned areas.
        </p>
        <label htmlFor="edit-coord-areas" className="form-label small fw-semibold">
          Service Areas (comma or newline separated)
        </label>
        <textarea
          id="edit-coord-areas"
          rows={3}
          className="form-control"
          placeholder="e.g. North District, Central Hub, East Sector"
          value={areasModal.areasText}
          onChange={(e) => setAreasModal((prev) => ({ ...prev, areasText: e.target.value }))}
        />
      </ConfirmModal>

      <ConfirmModal
        isOpen={reviewModal.open}
        title={reviewModal.mode === 'APPROVE' ? 'Approve Field Coordinator' : 'Reject Field Coordinator'}
        confirmLabel={reviewModal.mode === 'APPROVE' ? 'Confirm Approval' : 'Confirm Rejection'}
        confirmVariant={reviewModal.mode === 'APPROVE' ? 'success' : 'danger'}
        submitting={submitting}
        onCancel={() =>
          setReviewModal({
            open: false,
            mode: null,
            coordinator: null,
            remarks: '',
            areasText: '',
            reason: '',
            reasonError: ''
          })
        }
        onConfirm={handleConfirmReview}
      >
        <p className="mb-2 small">
          Applicant: <strong>{reviewModal.coordinator?.name}</strong> ({reviewModal.coordinator?.email})
          <br />
          Requested Preferred Area:{' '}
          <strong>{reviewModal.coordinator?.preferredServiceArea || 'Not specified'}</strong>
        </p>

        {reviewModal.mode === 'APPROVE' ? (
          <>
            <div className="mb-2">
              <label htmlFor="approve-coord-areas" className="form-label small fw-semibold">
                Authorize Service Areas (optional — leave blank to assign separately)
              </label>
              <textarea
                id="approve-coord-areas"
                rows={2}
                className="form-control form-control-sm"
                placeholder="Explicitly enter authorized areas (comma-separated)..."
                value={reviewModal.areasText}
                onChange={(e) =>
                  setReviewModal((prev) => ({ ...prev, areasText: e.target.value }))
                }
              />
            </div>
            <div>
              <label htmlFor="approve-coord-remarks" className="form-label small fw-semibold">
                Approval Remarks (optional)
              </label>
              <textarea
                id="approve-coord-remarks"
                rows={2}
                className="form-control form-control-sm"
                value={reviewModal.remarks}
                onChange={(e) =>
                  setReviewModal((prev) => ({ ...prev, remarks: e.target.value }))
                }
              />
            </div>
          </>
        ) : (
          <div>
            <label htmlFor="reject-coord-reason" className="form-label small fw-semibold">
              Rejection Reason (required)
            </label>
            <textarea
              id="reject-coord-reason"
              rows={3}
              className={`form-control form-control-sm${reviewModal.reasonError ? ' is-invalid' : ''}`}
              value={reviewModal.reason}
              onChange={(e) =>
                setReviewModal((prev) => ({
                  ...prev,
                  reason: e.target.value,
                  reasonError: ''
                }))
              }
            />
            {reviewModal.reasonError && (
              <div className="invalid-feedback">{reviewModal.reasonError}</div>
            )}
          </div>
        )}
      </ConfirmModal>
    </div>
  );
}
