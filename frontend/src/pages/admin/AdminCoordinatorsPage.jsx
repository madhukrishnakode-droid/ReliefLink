import { useCallback, useEffect, useState } from 'react';
import {
  activateUser,
  createCoordinator,
  deactivateUser,
  getAdminCoordinators,
  updateCoordinatorAreas
} from '../../api/adminApi';
import ConfirmModal from '../../components/ConfirmModal';
import { formatDashboardDateTime } from '../../utils/constants';

function parseAreaInput(raw) {
  return String(raw || '')
    .split(/[\n,]+/)
    .map((s) => s.trim())
    .filter(Boolean);
}

export default function AdminCoordinatorsPage() {
  const [search, setSearch] = useState('');
  const [activeFilter, setActiveFilter] = useState('');
  const [coordinators, setCoordinators] = useState([]);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [createForm, setCreateForm] = useState({ name: '', email: '', password: '', areasText: '' });
  const [createError, setCreateError] = useState('');

  const [areasModal, setAreasModal] = useState({ open: false, coordinator: null, areasText: '' });
  const [submitting, setSubmitting] = useState(false);

  const loadCoordinators = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getAdminCoordinators({ search, active: activeFilter });
      setCoordinators(data?.content || []);
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to load Field Coordinators.');
    } finally {
      setLoading(false);
    }
  }, [search, activeFilter]);

  useEffect(() => {
    loadCoordinators();
  }, [loadCoordinators]);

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

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Field Coordinator Management</h1>
            <p className="text-muted small mb-0">
              Create Field Coordinator accounts, assign authorized service areas, and review regional capacity.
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

        <div className="row g-2 mb-3">
          <div className="col-md-6">
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search coordinators by name or email..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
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
            No Field Coordinators found. Create one to start coordinating service areas.
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th>Coordinator</th>
                  <th>Assigned Service Areas</th>
                  <th>Activity Summary</th>
                  <th>Status</th>
                  <th className="text-end">Actions</th>
                </tr>
              </thead>
              <tbody>
                {coordinators.map((c) => (
                  <tr key={c.id}>
                    <td>
                      <div className="fw-semibold">{c.name}</div>
                      <div className="small text-muted">{c.email}</div>
                      <div className="text-muted" style={{ fontSize: '0.75rem' }}>
                        Created {formatDashboardDateTime(c.createdAt)}
                      </div>
                    </td>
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
    </div>
  );
}
