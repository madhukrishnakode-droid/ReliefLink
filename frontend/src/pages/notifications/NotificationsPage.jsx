import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getNotifications } from '../../api/notificationApi';
import { useNotifications } from '../../context/NotificationContext';
import { useAuth } from '../../hooks/useAuth';
import { getDashboardPathForRole } from '../../utils/constants';
import {
  formatNotificationTypeLabel,
  getSeverityBadgeClass,
  resolveNotificationEntityPath
} from '../../utils/notificationLinks';

const NOTIFICATION_TYPES = [
  'PARTNER_REGISTERED',
  'PARTNER_VERIFIED',
  'PARTNER_REJECTED',
  'PARTNER_RESUBMITTED',
  'NEED_CREATED',
  'NEED_VERIFIED',
  'NEED_REJECTED',
  'NEED_EXPIRING',
  'NEED_EXPIRED',
  'NEED_PARTIALLY_FULFILLED',
  'NEED_FULFILLED',
  'OFFER_PUBLISHED',
  'OFFER_EXPIRING',
  'OFFER_EXPIRED',
  'OFFER_EXHAUSTED',
  'OFFER_WITHDRAWN',
  'ALLOCATION_CREATED',
  'ALLOCATION_CANCELLED',
  'ALLOCATION_RELEASED',
  'TASK_ASSIGNED',
  'TASK_REASSIGNED',
  'TASK_ACCEPTED',
  'TASK_DECLINED',
  'TASK_CANCELLED',
  'PICKUP_REMINDER',
  'DELIVERY_REMINDER',
  'TASK_OVERDUE',
  'RESOURCE_PICKED_UP',
  'DELIVERY_REPORTED',
  'DELIVERY_AWAITING_VERIFICATION',
  'DELIVERY_EVIDENCE_REJECTED',
  'DELIVERY_DISCREPANCY_REPORTED',
  'DELIVERY_VERIFIED',
  'VERIFICATION_OVERDUE'
];

const SEVERITIES = ['INFO', 'SUCCESS', 'WARNING', 'CRITICAL'];

const INITIAL_FILTERS = {
  read: 'ALL',
  type: '',
  severity: '',
  fromDate: '',
  toDate: ''
};

function formatDateTime(ts) {
  if (!ts) return '-';
  const date = new Date(ts);
  if (Number.isNaN(date.getTime())) return String(ts);
  return date.toLocaleString();
}

export default function NotificationsPage() {
  const { role } = useAuth();
  const { unreadCount, totalCount, markAsRead, markAllAsRead, refreshSummary } =
    useNotifications();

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
  const [busyId, setBusyId] = useState(null);
  const [markingAll, setMarkingAll] = useState(false);

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const response = await getNotifications({
        ...filters,
        page,
        size: 20
      });
      setData(response);
    } catch (err) {
      setError(
        err?.response?.data?.message || 'Unable to load notifications right now. Please retry.'
      );
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  useEffect(() => {
    loadNotifications();
  }, [loadNotifications]);

  const handleFilterChange = (field, value) => {
    setFilters((prev) => ({ ...prev, [field]: value }));
    setPage(0);
  };

  const handleClearFilters = () => {
    setFilters(INITIAL_FILTERS);
    setPage(0);
  };

  const handleMarkOneRead = async (id) => {
    setBusyId(id);
    setError('');
    try {
      const result = await markAsRead(id);
      setData((prev) => {
        const updatedContent = prev.content
          .map((item) =>
            item.id === id
              ? { ...item, read: true, readAt: result?.readAt || new Date().toISOString() }
              : item
          )
          .filter((item) => (filters.read === 'UNREAD' ? !item.read : true));
        return { ...prev, content: updatedContent };
      });
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to mark notification as read.');
    } finally {
      setBusyId(null);
    }
  };

  const handleMarkAllRead = async () => {
    setMarkingAll(true);
    setError('');
    try {
      await markAllAsRead();
      await loadNotifications();
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to mark all notifications as read.');
    } finally {
      setMarkingAll(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h2 className="mb-1">Notifications</h2>
          <p className="text-muted small mb-0">
            Operational updates, verification alerts, and task reminders for non-emergency
            humanitarian coordination.
          </p>
        </div>
        <div className="d-flex flex-wrap gap-2">
          <Link className="btn btn-outline-secondary btn-sm" to={getDashboardPathForRole(role)}>
            Back to Dashboard
          </Link>
          <button
            type="button"
            className="btn btn-outline-primary btn-sm"
            onClick={() => {
              loadNotifications();
              refreshSummary();
            }}
            disabled={loading}
          >
            Refresh
          </button>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={handleMarkAllRead}
            disabled={unreadCount === 0 || markingAll}
          >
            {markingAll ? 'Marking...' : 'Mark All as Read'}
          </button>
        </div>
      </div>

      <div className="row g-3 mb-3">
        <div className="col-sm-6 col-md-3">
          <div className="card shadow-sm">
            <div className="card-body py-2 px-3">
              <div className="text-muted small">Unread Notifications</div>
              <div className="fs-4 fw-bold text-primary" data-testid="page-unread-count">
                {unreadCount}
              </div>
            </div>
          </div>
        </div>
        <div className="col-sm-6 col-md-3">
          <div className="card shadow-sm">
            <div className="card-body py-2 px-3">
              <div className="text-muted small">Total Notifications</div>
              <div className="fs-4 fw-bold">{totalCount}</div>
            </div>
          </div>
        </div>
      </div>

      <div className="card shadow-sm mb-3">
        <div className="card-body">
          <div className="btn-group btn-group-sm mb-3" role="group" aria-label="Read status tabs">
            {['ALL', 'UNREAD', 'READ'].map((tab) => (
              <button
                key={tab}
                type="button"
                className={`btn ${
                  filters.read === tab ? 'btn-primary' : 'btn-outline-secondary'
                }`}
                onClick={() => handleFilterChange('read', tab)}
              >
                {tab === 'ALL' ? 'All' : tab === 'UNREAD' ? 'Unread' : 'Read'}
              </button>
            ))}
          </div>

          <div className="row g-2 align-items-end">
            <div className="col-md-3">
              <label htmlFor="notif-filter-type" className="form-label small mb-1">
                Notification Type
              </label>
              <select
                id="notif-filter-type"
                className="form-select form-select-sm"
                value={filters.type}
                onChange={(e) => handleFilterChange('type', e.target.value)}
              >
                <option value="">All Types</option>
                {NOTIFICATION_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {formatNotificationTypeLabel(t)}
                  </option>
                ))}
              </select>
            </div>
            <div className="col-md-2">
              <label htmlFor="notif-filter-severity" className="form-label small mb-1">
                Severity
              </label>
              <select
                id="notif-filter-severity"
                className="form-select form-select-sm"
                value={filters.severity}
                onChange={(e) => handleFilterChange('severity', e.target.value)}
              >
                <option value="">All Severities</option>
                {SEVERITIES.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>
            <div className="col-md-2">
              <label htmlFor="notif-filter-from" className="form-label small mb-1">
                From Date
              </label>
              <input
                id="notif-filter-from"
                type="date"
                className="form-control form-control-sm"
                value={filters.fromDate}
                onChange={(e) => handleFilterChange('fromDate', e.target.value)}
              />
            </div>
            <div className="col-md-2">
              <label htmlFor="notif-filter-to" className="form-label small mb-1">
                To Date
              </label>
              <input
                id="notif-filter-to"
                type="date"
                className="form-control form-control-sm"
                value={filters.toDate}
                onChange={(e) => handleFilterChange('toDate', e.target.value)}
              />
            </div>
            <div className="col-md-3 d-flex justify-content-md-end">
              <button
                type="button"
                className="btn btn-outline-secondary btn-sm"
                onClick={handleClearFilters}
              >
                Clear Filters
              </button>
            </div>
          </div>
        </div>
      </div>

      {error && (
        <div className="alert alert-danger" role="alert">
          {error}
        </div>
      )}

      {loading ? (
        <div className="text-center py-5 text-muted">Loading notifications...</div>
      ) : data.content.length === 0 ? (
        <div className="card shadow-sm">
          <div className="card-body text-center py-5 text-muted">
            No notifications match the selected filters.
          </div>
        </div>
      ) : (
        <div className="list-group shadow-sm mb-3">
          {data.content.map((item) => {
            const targetPath = resolveNotificationEntityPath(
              item.entityType,
              item.entityId,
              role,
              item.type
            );
            return (
              <div
                key={item.id}
                className={`list-group-item ${
                  item.read ? 'bg-white' : 'bg-light border-start border-4 border-primary'
                }`}
              >
                <div className="d-flex flex-wrap justify-content-between align-items-start gap-2">
                  <div className="flex-grow-1">
                    <div className="d-flex flex-wrap align-items-center gap-2 mb-1">
                      <span className={`badge ${getSeverityBadgeClass(item.severity)}`}>
                        {item.severity}
                      </span>
                      <span className="badge bg-secondary">
                        {formatNotificationTypeLabel(item.type)}
                      </span>
                      {!item.read && <span className="badge bg-primary">Unread</span>}
                      <small className="text-muted">{formatDateTime(item.createdAt)}</small>
                    </div>
                    <h6 className={`mb-1 ${item.read ? 'fw-normal' : 'fw-bold'}`}>{item.title}</h6>
                    <p className="mb-1 text-secondary small">{item.message}</p>
                    <small className="text-muted">
                      Record: {item.entityType} #{item.entityId}
                      {item.readAt ? ` • Read at ${formatDateTime(item.readAt)}` : ''}
                    </small>
                  </div>
                  <div className="d-flex flex-wrap gap-2">
                    {!item.read && (
                      <button
                        type="button"
                        className="btn btn-outline-primary btn-sm"
                        disabled={busyId === item.id}
                        onClick={() => handleMarkOneRead(item.id)}
                      >
                        {busyId === item.id ? 'Saving...' : 'Mark as Read'}
                      </button>
                    )}
                    {targetPath && (
                      <Link
                        className="btn btn-outline-dark btn-sm"
                        to={targetPath}
                        onClick={() => {
                          if (!item.read) {
                            markAsRead(item.id).catch(() => {});
                          }
                        }}
                      >
                        Open Record
                      </Link>
                    )}
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {data.totalPages > 1 && (
        <div className="d-flex justify-content-between align-items-center">
          <small className="text-muted">
            Page {data.page + 1} of {data.totalPages} ({data.totalElements} notifications)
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
    </div>
  );
}
