import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { exportAuditCsv, getAuditEventById, getAuditEvents } from '../../../api/auditApi';
import { ROLES } from '../../../utils/constants';
import { resolveNotificationEntityPath } from '../../../utils/notificationLinks';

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

export default function CoordinatorAuditPage() {
  const [filters, setFilters] = useState(INITIAL_FILTERS);
  const [page, setPage] = useState(0);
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
      // Fall back to row payload already in view
    } finally {
      setDetailsLoading(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h2 className="mb-1">Audit History</h2>
          <p className="text-muted small mb-0">
            Immutable operational audit trail for coordinator oversight and compliance review.
          </p>
        </div>
        <div className="d-flex flex-wrap gap-2">
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/dashboard">
            Back to Dashboard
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

      <div className="card shadow-sm mb-3">
        <div className="card-body">
          <div className="row g-2 align-items-end">
            <div className="col-md-4">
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
                <option value="COORDINATOR">COORDINATOR</option>
                <option value="PARTNER">PARTNER</option>
                <option value="VOLUNTEER">VOLUNTEER</option>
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
                placeholder="e.g. NEED_VERIFIED"
                value={filters.action}
                onChange={(e) => handleFilterChange('action', e.target.value)}
              />
            </div>

            <div className="col-md-2">
              <label htmlFor="audit-actor-id" className="form-label small mb-1">
                Actor ID
              </label>
              <input
                id="audit-actor-id"
                type="number"
                className="form-control form-control-sm"
                placeholder="User ID"
                value={filters.actorId}
                onChange={(e) => handleFilterChange('actorId', e.target.value)}
              />
            </div>
            <div className="col-md-2">
              <label htmlFor="audit-entity-id" className="form-label small mb-1">
                Entity ID
              </label>
              <input
                id="audit-entity-id"
                type="number"
                className="form-control form-control-sm"
                placeholder="Entity ID"
                value={filters.entityId}
                onChange={(e) => handleFilterChange('entityId', e.target.value)}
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
                <option value="entityType,asc">Entity Type (A-Z)</option>
              </select>
            </div>
            <div className="col-md-2 d-flex justify-content-md-end">
              <button
                type="button"
                className="btn btn-outline-secondary btn-sm w-100"
                onClick={handleClear}
              >
                Clear Filters
              </button>
            </div>
          </div>
        </div>
      </div>

      {exportMessage && (
        <div className="alert alert-success py-2 small" role="status">
          {exportMessage}
        </div>
      )}
      {error && (
        <div className="alert alert-danger" role="alert">
          {error}
        </div>
      )}

      {loading ? (
        <div className="text-center py-5 text-muted">Loading audit history...</div>
      ) : data.content.length === 0 ? (
        <div className="card shadow-sm">
          <div className="card-body text-center py-5 text-muted">
            No audit events match the selected filters.
          </div>
        </div>
      ) : (
        <div className="card shadow-sm mb-3">
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0 small">
              <thead className="table-light">
                <tr>
                  <th>ID</th>
                  <th>Timestamp</th>
                  <th>Source</th>
                  <th>Actor</th>
                  <th>Action</th>
                  <th>Entity</th>
                  <th>Description</th>
                  <th className="text-end">Details</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((ev) => (
                  <tr key={ev.id}>
                    <td>#{ev.id}</td>
                    <td className="text-nowrap">{formatTimestamp(ev.createdAt)}</td>
                    <td>
                      <span
                        className={`badge ${
                          ev.source === 'SYSTEM' ? 'bg-dark' : 'bg-info text-dark'
                        }`}
                      >
                        {ev.source || 'USER'}
                      </span>
                    </td>
                    <td>
                      <div className="fw-semibold">{ev.actorName || 'System'}</div>
                      <div className="text-muted">
                        {ev.actorRole || 'SYSTEM'}
                        {ev.actorEmail && ev.actorEmail !== 'System' ? ` • ${ev.actorEmail}` : ''}
                      </div>
                    </td>
                    <td>
                      <span className="badge bg-secondary">{ev.action}</span>
                    </td>
                    <td className="text-nowrap">
                      {ev.entityType} #{ev.entityId}
                    </td>
                    <td style={{ maxWidth: '22rem' }}>{ev.description}</td>
                    <td className="text-end">
                      <button
                        type="button"
                        className="btn btn-outline-primary btn-sm"
                        onClick={() => handleOpenDetails(ev)}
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
            Page {data.page + 1} of {data.totalPages} ({data.totalElements} audit events)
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
                  aria-label="Dismiss modal"
                  onClick={() => setSelectedEvent(null)}
                />
              </div>
              <div className="modal-body small">
                {detailsLoading && <p className="text-muted">Refreshing audit details...</p>}
                <dl className="row mb-0">
                  <dt className="col-sm-3">Timestamp</dt>
                  <dd className="col-sm-9">{formatTimestamp(selectedEvent.createdAt)}</dd>
                  <dt className="col-sm-3">Source</dt>
                  <dd className="col-sm-9">{selectedEvent.source}</dd>
                  <dt className="col-sm-3">Actor</dt>
                  <dd className="col-sm-9">
                    {selectedEvent.actorName} ({selectedEvent.actorRole})
                    {selectedEvent.actorId ? ` • User #${selectedEvent.actorId}` : ''}
                    {selectedEvent.actorEmail ? ` • ${selectedEvent.actorEmail}` : ''}
                  </dd>
                  <dt className="col-sm-3">Action</dt>
                  <dd className="col-sm-9">{selectedEvent.action}</dd>
                  <dt className="col-sm-3">Target Entity</dt>
                  <dd className="col-sm-9">
                    {selectedEvent.entityType} #{selectedEvent.entityId}
                  </dd>
                  <dt className="col-sm-3">Description</dt>
                  <dd className="col-sm-9">{selectedEvent.description}</dd>
                </dl>
              </div>
              <div className="modal-footer">
                {(() => {
                  const link = resolveNotificationEntityPath(
                    selectedEvent.entityType,
                    selectedEvent.entityId,
                    ROLES.COORDINATOR,
                    selectedEvent.action
                  );
                  return link && link !== '/coordinator/audit' ? (
                    <Link
                      to={link}
                      className="btn btn-outline-primary btn-sm"
                      onClick={() => setSelectedEvent(null)}
                    >
                      Open Linked Record
                    </Link>
                  ) : null;
                })()}
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => setSelectedEvent(null)}
                >
                  Close
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
