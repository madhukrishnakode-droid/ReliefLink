import { useCallback, useEffect, useState } from 'react';
import {
  activateUser,
  deactivateUser,
  getAdminUserById,
  getAdminUsers
} from '../../api/adminApi';
import ConfirmModal from '../../components/ConfirmModal';
import { ROLES, formatDashboardDateTime, getRoleLabel } from '../../utils/constants';

export default function AdminUsersPage() {
  const [filters, setFilters] = useState({
    search: '',
    role: '',
    active: '',
    sort: 'createdAt,desc',
    page: 0,
    size: 12
  });
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionMessage, setActionMessage] = useState('');
  const [selectedUser, setSelectedUser] = useState(null);
  const [confirmState, setConfirmState] = useState({ open: false, mode: null, target: null });
  const [submitting, setSubmitting] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getAdminUsers(filters);
      setPageData(data);
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to load users.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const handleFilterChange = (field) => (event) => {
    setFilters((prev) => ({ ...prev, [field]: event.target.value, page: 0 }));
  };

  const handleViewDetails = async (userId) => {
    setApiError('');
    try {
      const details = await getAdminUserById(userId);
      setSelectedUser(details);
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to load user details.');
    }
  };

  const handleConfirmToggle = async () => {
    if (!confirmState.target || submitting) return;
    setSubmitting(true);
    setApiError('');
    setActionMessage('');
    try {
      const updated =
        confirmState.mode === 'ACTIVATE'
          ? await activateUser(confirmState.target.id)
          : await deactivateUser(confirmState.target.id);
      setActionMessage(
        `${updated.name} (${updated.email}) is now ${updated.active ? 'Active' : 'Inactive'}.`
      );
      setConfirmState({ open: false, mode: null, target: null });
      if (selectedUser && selectedUser.id === updated.id) {
        setSelectedUser(updated);
      }
      await loadUsers();
    } catch (err) {
      setApiError(err?.response?.data?.message || 'Unable to update account status.');
      setConfirmState({ open: false, mode: null, target: null });
    } finally {
      setSubmitting(false);
    }
  };

  const users = pageData?.content || [];

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="mb-3">
          <h1 className="h4 mb-1">User Directory &amp; Account Governance</h1>
          <p className="text-muted small mb-0">
            Search users, inspect operational roles, and safely activate or deactivate eligible accounts.
          </p>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-12 col-md-5">
            <label htmlFor="admin-users-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="admin-users-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Name or email..."
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-6 col-md-3">
            <label htmlFor="admin-users-role" className="form-label small mb-1">
              Role
            </label>
            <select
              id="admin-users-role"
              className="form-select form-select-sm"
              value={filters.role}
              onChange={handleFilterChange('role')}
            >
              <option value="">All Roles</option>
              {Object.values(ROLES).map((r) => (
                <option key={r} value={r}>
                  {getRoleLabel(r)}
                </option>
              ))}
            </select>
          </div>
          <div className="col-6 col-md-2">
            <label htmlFor="admin-users-status" className="form-label small mb-1">
              Status
            </label>
            <select
              id="admin-users-status"
              className="form-select form-select-sm"
              value={filters.active}
              onChange={handleFilterChange('active')}
            >
              <option value="">All</option>
              <option value="true">Active</option>
              <option value="false">Inactive</option>
            </select>
          </div>
          <div className="col-12 col-md-2 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={() =>
                setFilters({ search: '', role: '', active: '', sort: 'createdAt,desc', page: 0, size: 12 })
              }
            >
              Clear
            </button>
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
          <div className="text-center py-4 text-muted">Loading users...</div>
        ) : users.length === 0 ? (
          <div className="alert alert-light border text-muted mb-0">No users match your filters.</div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th className="text-end">Actions</th>
                </tr>
              </thead>
              <tbody>
                {users.map((u) => (
                  <tr key={u.id}>
                    <td className="fw-semibold">{u.name}</td>
                    <td className="small text-muted">{u.email}</td>
                    <td>
                      <span className="badge bg-secondary">{getRoleLabel(u.role)}</span>
                    </td>
                    <td>
                      <span className={`badge ${u.active ? 'bg-success' : 'bg-danger'}`}>
                        {u.active ? 'Active' : 'Inactive'}
                      </span>
                    </td>
                    <td className="small text-muted">{formatDashboardDateTime(u.createdAt)}</td>
                    <td className="text-end">
                      <div className="d-inline-flex gap-1">
                        <button
                          type="button"
                          className="btn btn-outline-primary btn-sm"
                          onClick={() => handleViewDetails(u.id)}
                        >
                          Details
                        </button>
                        {u.active ? (
                          <button
                            type="button"
                            className="btn btn-outline-danger btn-sm"
                            onClick={() => setConfirmState({ open: true, mode: 'DEACTIVATE', target: u })}
                          >
                            Deactivate
                          </button>
                        ) : (
                          <button
                            type="button"
                            className="btn btn-outline-success btn-sm"
                            onClick={() => setConfirmState({ open: true, mode: 'ACTIVATE', target: u })}
                          >
                            Activate
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {pageData && pageData.totalPages > 1 && (
          <div className="d-flex justify-content-between align-items-center mt-3">
            <span className="small text-muted">
              Page {pageData.page + 1} of {pageData.totalPages} ({pageData.totalElements} users)
            </span>
            <div className="btn-group btn-group-sm">
              <button
                type="button"
                className="btn btn-outline-secondary"
                disabled={pageData.first}
                onClick={() => setFilters((prev) => ({ ...prev, page: prev.page - 1 }))}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-outline-secondary"
                disabled={pageData.last}
                onClick={() => setFilters((prev) => ({ ...prev, page: prev.page + 1 }))}
              >
                Next
              </button>
            </div>
          </div>
        )}

        {selectedUser && (
          <div className="card mt-4 border bg-light">
            <div className="card-body">
              <div className="d-flex justify-content-between align-items-start mb-2">
                <h2 className="h6 mb-0">Account Details — {selectedUser.name}</h2>
                <button
                  type="button"
                  className="btn-close"
                  aria-label="Close user details"
                  onClick={() => setSelectedUser(null)}
                />
              </div>
              <div className="row g-2 small">
                <div className="col-md-4"><strong>Email:</strong> {selectedUser.email}</div>
                <div className="col-md-4"><strong>Role:</strong> {getRoleLabel(selectedUser.role)}</div>
                <div className="col-md-4"><strong>Status:</strong> {selectedUser.active ? 'Active' : 'Inactive'}</div>
                {selectedUser.organizationName && (
                  <div className="col-md-6">
                    <strong>Organization:</strong> {selectedUser.organizationName} ({selectedUser.organizationVerificationStatus || selectedUser.organizationStatus})
                  </div>
                )}
                {selectedUser.role === ROLES.COORDINATOR && (
                  <div className="col-md-6">
                    <strong>Service Areas:</strong>{' '}
                    {(selectedUser.assignedAreas || []).length > 0
                      ? selectedUser.assignedAreas.join(', ')
                      : 'None assigned'}
                  </div>
                )}
                <div className="col-md-6">
                  <strong>Active Volunteer Dispatches:</strong>{' '}
                  {selectedUser.activeAssignedTasksCount ?? selectedUser.activeVolunteerTaskCount ?? 0}
                </div>
              </div>
            </div>
          </div>
        )}
      </div>

      <ConfirmModal
        isOpen={confirmState.open}
        title={confirmState.mode === 'ACTIVATE' ? 'Activate User Account' : 'Deactivate User Account'}
        confirmLabel={confirmState.mode === 'ACTIVATE' ? 'Activate Account' : 'Deactivate Account'}
        confirmVariant={confirmState.mode === 'ACTIVATE' ? 'success' : 'danger'}
        submitting={submitting}
        onCancel={() => setConfirmState({ open: false, mode: null, target: null })}
        onConfirm={handleConfirmToggle}
      >
        <p className="mb-0">
          {confirmState.mode === 'ACTIVATE'
            ? `Allow ${confirmState.target?.name} (${confirmState.target?.email}) to sign in and resume operations?`
            : `Deactivate ${confirmState.target?.name} (${confirmState.target?.email})? Active JWT sessions will stop working immediately.`}
        </p>
      </ConfirmModal>
    </div>
  );
}
