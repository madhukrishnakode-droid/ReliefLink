import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { exportAuditCsv, getAuditEventById, getAuditEvents } from '../../api/auditApi';
import { ROLES } from '../../utils/constants';
import { resolveNotificationEntityPath } from '../../utils/notificationLinks';

const ENTITY_TYPES = [
  'User',
  'PartnerOrganization',
  'AidNeed',
  'ResourceOffer',
  'Allocation',
  'DispatchTask',
  'AuditHistory'
];

const INITIAL_FILTERS = {
  search: '',
  source: '',
  actorRole: '',
  actorId: '',
  action: '',
  entityType: '',
  entityId: '',
  fromDate: '',
  toDate: '',
  sort: 'createdAt,desc'
};

function formatTimestamp(ts) {
  if (!ts) return '-';
  const date = new Date(ts);
  if (Number.isNaN(date.getTime())) return String(ts);
  return date.toLocaleString();
}

export default function AdminAuditPage() {
  const [filters, setFilters] = useState(INITIAL_FILTERS);
  const [page, setPage] = useState(0);
  const [showMoreFilters, setShowMoreFilters] = useState(false);
  const [data, setData] = useState({
    content: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [exportMessage, setExportMessage] = useState('');
  const [exporting, setExporting] = useState(false);
  const [selectedEvent, setSelectedEvent] = useState(null);
  const [detailsLoading, setDetailsLoading] = useState(false);

  const loadAudit = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const response = await getAuditEvents({
        ...filters,
        page,
        size: 20
      });
      setData(response);
    } catch (err) {
      setError(
        err?.response?.data?.message || 'Unable to load audit history records. Please try again.'
      );
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  useEffect(() => {
    loadAudit();
  }, [loadAudit]);

  const handleFilterChange = (field, value) => {
    setFilters((prev) => ({ ...prev, [field]: value }));
    setPage(0);
  };

  const handleClear = () => {
    setFilters(INITIAL_FILTERS);
    setPage(0);
    setExportMessage('');
  };

  const handleExport = async () => {
    setExporting(true);
    setError('');
    setExportMessage('');
    try {
      const filename = await exportAuditCsv(filters);
      setExportMessage(`Exported filtered audit log as ${filename}.`);
      loadAudit();
    } catch (err) {
      setError(err?.response?.data?.message || 'Audit CSV export failed.');
    } finally {
      setExporting(false);
    }
  };

  const handleOpenDetails = async (eventRow) => {
    setSelectedEvent(eventRow);
    setDetailsLoading(true);
    try {
      const fullDetails = await getAuditEventById(eventRow.id);
      setSelectedEvent(fullDetails);
    } catch {
      // Fall back to row payload
    } finally {
      setDetailsLoading(false);
    }
  };

  return (
    <div data-testid="admin-audit-page">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h1 className="h4 mb-1">System Audit History</h1>
          <p className="text-muted small mb-0">
            Immutable operational audit trail for administrative governance and compliance oversight.
          </p>
        </div>
        <div className="d-flex flex-wrap gap-2">
          <Link className="btn btn-outline-secondary btn-sm" to="/admin/dashboard">
            Back to Overview
          </Link>
          <button
            type="button"
            className="btn btn-outline-primary btn-sm"
            onClick={loadAudit}
            disabled={loading}
          >
            Refresh
          </button>
          <button
            type="button"
            className="btn btn-success btn-sm"
            onClick={handleExport}
            disabled={exporting}
          >
            {exporting ? 'Exporting...' : 'Export Audit CSV'}
          </button>
        </div>
      </div>

      <div className="card shadow-sm border-0 mb-3">
        <div className="card-body">
          <div className="row g-2 align-items-end">
            <div className="col-md-5">
              <label htmlFor="audit-search" className="form-label small mb-1">
                Search
              </label>
              <input
                id="audit-search"
                type="text"
                className="form-control form-control-sm"
                placeholder="Description, actor name/email, action..."
                value={filters.search}
                onChange={(e) => handleFilterChange('search', e.target.value)}
              />
            </div>
            <div className="col-md-3">
              <label htmlFor="audit-actor-role" className="form-label small mb-1">
                Actor Role
              </label>
              <select
                id="audit-actor-role"
                className="form-select form-select-sm"
                value={filters.actorRole}
                onChange={(e) => handleFilterChange('actorRole', e.target.value)}
              >
                <option value="">All Roles</option>
                <option value="ADMIN">ADMIN</option>
                <option value="COORDINATOR">COORDINATOR</option>
                <option value="PARTNER">PARTNER</option>
                <option value="VOLUNTEER">VOLUNTEER</option>
                <option value="SYSTEM">SYSTEM</option>
              </select>
            </div>
            <div className="col-md-4 d-flex justify-content-md-end gap-2">
              <button
                type="button"
                className="btn btn-outline-secondary btn-sm"
                onClick={() => setShowMoreFilters((prev) => !prev)}
              >
                {showMoreFilters ? 'Hide Filters' : 'More Filters'}
              </button>
              <button type="button" className="btn btn-outline-secondary btn-sm" onClick={handleClear}>
                Clear
              </button>
            </div>
          </div>

          {showMoreFilters && (
            <div className="row g-2 mt-2 pt-2 border-top">
              <div className="col-md-2">
                <label htmlFor="audit-source" className="form-label small mb-1">
                  Source
                </label>
                <select
                  id="audit-source"
                  className="form-select form-select-sm"
                  value={filters.source}
                  onChange={(e) => handleFilterChange('source', e.target.value)}
                >
                  <option value="">All Sources</option>
                  <option value="USER">USER</option>
                  <option value="SYSTEM">SYSTEM</option>
                </select>
              </div>
              <div className="col-md-2">
                <label htmlFor="audit-entity-type" className="form-label small mb-1">
                  Entity Type
                </label>
                <select
                  id="audit-entity-type"
                  className="form-select form-select-sm"
                  value={filters.entityType}
                  onChange={(e) => handleFilterChange('entityType', e.target.value)}
                >
                  <option value="">All Entities</option>
                  {ENTITY_TYPES.map((et) => (
                    <option key={et} value={et}>
                      {et}
                    </option>
                  ))}
                </select>
              </div>
              <div className="col-md-2">
                <label htmlFor="audit-action" className="form-label small mb-1">
                  Action
                </label>
                <input
                  id="audit-action"
                  type="text"
                  className="form-control form-control-sm"
                  placeholder="e.g. PARTNER_VERIFIED"
                  value={filters.action}
                  onChange={(e) => handleFilterChange('action', e.target.value)}
                />
              </div>
              <div className="col-md-2">
                <label htmlFor="audit-from" className="form-label small mb-1">
                  From Date
                </label>
                <input
                  id="audit-from"
                  type="date"
                  className="form-control form-control-sm"
                  value={filters.fromDate}
                  onChange={(e) => handleFilterChange('fromDate', e.target.value)}
                />
              </div>
              <div className="col-md-2">
                <label htmlFor="audit-to" className="form-label small mb-1">
                  To Date
                </label>
                <input
                  id="audit-to"
                  type="date"
                  className="form-control form-control-sm"
                  value={filters.toDate}
                  onChange={(e) => handleFilterChange('toDate', e.target.value)}
                />
              </div>
              <div className="col-md-2">
                <label htmlFor="audit-sort" className="form-label small mb-1">
                  Sort
                </label>
                <select
                  id="audit-sort"
                  className="form-select form-select-sm"
                  value={filters.sort}
                  onChange={(e) => handleFilterChange('sort', e.target.value)}
                >
                  <option value="createdAt,desc">Newest First</option>
                  <option value="createdAt,asc">Oldest First</option>
                  <option value="action,asc">Action (A-Z)</option>
                </select>
              </div>
            </div>
          )}
        </div>
      </div>

      {exportMessage && <div className="alert alert-success py-2 small">{exportMessage}</div>}
      {error && <div className="alert alert-danger py-2 small">{error}</div>}

      {loading ? (
        <div className="text-center py-4 text-muted">Loading audit records...</div>
      ) : (data.content || []).length === 0 ? (
        <div className="alert alert-light border text-muted">No matching audit records found.</div>
      ) : (
        <div className="card shadow-sm border-0 mb-3">
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead className="table-light">
                <tr>
                  <th>Timestamp</th>
                  <th>Actor</th>
                  <th>Action</th>
                  <th>Entity</th>
                  <th>Description</th>
                  <th className="text-end">Details</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((row) => (
                  <tr key={row.id}>
                    <td className="small text-muted">{formatTimestamp(row.createdAt)}</td>
                    <td className="small">
                      <strong>{row.actorName}</strong>{' '}
                      <span className="badge bg-light text-dark border">{row.actorRole}</span>
                    </td>
                    <td className="small fw-semibold">{row.action}</td>
                    <td className="small text-muted">
                      {row.entityType} #{row.entityId}
                    </td>
                    <td className="small">{row.description}</td>
                    <td className="text-end">
                      <button
                        type="button"
                        className="btn btn-outline-primary btn-sm"
                        onClick={() => handleOpenDetails(row)}
                      >
                        Inspect
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {data.totalPages > 1 && (
        <div className="d-flex justify-content-between align-items-center">
          <small className="text-muted">
            Page {data.page + 1} of {data.totalPages} ({data.totalElements} events)
          </small>
          <div className="btn-group btn-group-sm">
            <button
              type="button"
              className="btn btn-outline-secondary"
              disabled={data.first}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
            >
              Previous
            </button>
            <button
              type="button"
              className="btn btn-outline-secondary"
              disabled={data.last}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </button>
          </div>
        </div>
      )}

      {selectedEvent && (
        <div
          className="modal d-block"
          tabIndex="-1"
          role="dialog"
          aria-modal="true"
          aria-label="Audit Event Details"
          style={{ backgroundColor: 'rgba(0, 0, 0, 0.5)' }}
        >
          <div className="modal-dialog modal-lg">
            <div className="modal-content">
              <div className="modal-header">
                <h5 className="modal-title">Audit Event #{selectedEvent.id}</h5>
                <button
                  type="button"
                  className="btn-close"
                  aria-label="Close"
                  onClick={() => setSelectedEvent(null)}
                />
              </div>
              <div className="modal-body small">
                {detailsLoading && <p className="text-muted">Loading full event details...</p>}
                <dl className="row mb-0">
                  <dt className="col-sm-3">Timestamp</dt>
                  <dd className="col-sm-9">{formatTimestamp(selectedEvent.createdAt)}</dd>
                  <dt className="col-sm-3">Source</dt>
                  <dd className="col-sm-9">{selectedEvent.source}</dd>
                  <dt className="col-sm-3">Actor</dt>
                  <dd className="col-sm-9">
                    {selectedEvent.actorName} ({selectedEvent.actorRole})
                    {selectedEvent.actorEmail ? ` • ${selectedEvent.actorEmail}` : ''}
                  </dd>
                  <dt className="col-sm-3">Action</dt>
                  <dd className="col-sm-9">{selectedEvent.action}</dd>
                  <dt className="col-sm-3">Target</dt>
                  <dd className="col-sm-9">
                    {selectedEvent.entityType} #{selectedEvent.entityId}{' '}
                    {resolveNotificationEntityPath(
                      selectedEvent.entityType,
                      selectedEvent.entityId,
                      ROLES.ADMIN,
                      selectedEvent.action
                    ) && (
                      <Link
                        className="ms-2"
                        to={resolveNotificationEntityPath(
                          selectedEvent.entityType,
                          selectedEvent.entityId,
                          ROLES.ADMIN,
                          selectedEvent.action
                        )}
                      >
                        Open Related Record
                      </Link>
                    )}
                  </dd>
                  <dt className="col-sm-3">Description</dt>
                  <dd className="col-sm-9">{selectedEvent.description}</dd>
                </dl>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
