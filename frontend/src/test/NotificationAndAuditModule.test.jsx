import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as auditApi from '../api/auditApi';
import * as authApi from '../api/authApi';
import * as dashboardApi from '../api/dashboardApi';
import * as notificationApi from '../api/notificationApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/dashboardApi');
vi.mock('../api/notificationApi');
vi.mock('../api/auditApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Notifications and Audit History Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    dashboardApi.getCoordinatorDashboard.mockResolvedValue({
      lastRefreshedAt: '2026-12-18T14:00:00',
      summary: {}
    });
    dashboardApi.getVolunteerDashboard.mockResolvedValue({
      lastRefreshedAt: '2026-12-18T14:00:00',
      summary: {}
    });
  });

  it('renders NotificationBell badge, opens dropdown, marks read, and resets on logout', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 9,
      name: 'Volunteer One',
      email: 'vol@relieflink.org',
      role: 'VOLUNTEER'
    });
    notificationApi.getNotificationSummary.mockResolvedValue({
      unreadCount: 120,
      totalCount: 130,
      latestNotifications: [
        {
          id: 51,
          type: 'TASK_ASSIGNED',
          title: 'New dispatch task assigned',
          message: 'Pickup water bottles at North Hub',
          severity: 'INFO',
          entityType: 'DispatchTask',
          entityId: 15,
          read: false,
          createdAt: '2026-12-18T10:00:00',
          readAt: null
        }
      ]
    });
    notificationApi.markNotificationAsRead.mockResolvedValue({
      notificationId: 51,
      read: true,
      readAt: '2026-12-18T10:05:00',
      unreadCount: 119
    });
    notificationApi.markAllNotificationsAsRead.mockResolvedValue({
      notificationId: null,
      read: true,
      readAt: '2026-12-18T10:06:00',
      unreadCount: 0
    });

    renderApp(['/volunteer/dashboard']);

    const badge = await screen.findByTestId('notification-unread-badge');
    expect(badge).toHaveTextContent('99+');

    fireEvent.click(screen.getByTestId('notification-bell-btn'));
    expect(await screen.findByTestId('notification-dropdown')).toBeInTheDocument();
    expect(screen.getByText('New dispatch task assigned')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Mark All as Read' }));
    await waitFor(() => {
      expect(notificationApi.markAllNotificationsAsRead).toHaveBeenCalledTimes(1);
      expect(screen.queryByTestId('notification-unread-badge')).not.toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Logout' }));
    await waitFor(() => {
      expect(screen.queryByTestId('notification-bell-btn')).not.toBeInTheDocument();
    });
  });

  it('filters NotificationsPage by status/type and marks individual notification as read', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 4,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    notificationApi.getNotificationSummary.mockResolvedValue({
      unreadCount: 1,
      totalCount: 1,
      latestNotifications: []
    });
    notificationApi.getNotifications.mockResolvedValue({
      content: [
        {
          id: 71,
          type: 'ALLOCATION_CREATED',
          title: 'New resource allocation created',
          message: '25 KG reserved for East Ward',
          severity: 'INFO',
          entityType: 'Allocation',
          entityId: 8,
          read: false,
          createdAt: '2026-12-18T11:00:00',
          readAt: null
        }
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    notificationApi.markNotificationAsRead.mockResolvedValue({
      notificationId: 71,
      read: true,
      readAt: '2026-12-18T11:10:00',
      unreadCount: 0
    });

    renderApp(['/notifications']);

    expect(await screen.findByText('New resource allocation created')).toBeInTheDocument();
    expect(screen.getByTestId('page-unread-count')).toHaveTextContent('1');

    fireEvent.click(screen.getByRole('button', { name: 'Unread' }));
    await waitFor(() => {
      expect(notificationApi.getNotifications).toHaveBeenLastCalledWith(
        expect.objectContaining({ read: 'UNREAD', page: 0, size: 20 })
      );
    });

    fireEvent.change(screen.getByLabelText('Severity'), { target: { value: 'INFO' } });
    await waitFor(() => {
      expect(notificationApi.getNotifications).toHaveBeenLastCalledWith(
        expect.objectContaining({ read: 'UNREAD', severity: 'INFO', page: 0 })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'Mark as Read' }));
    await waitFor(() => {
      expect(notificationApi.markNotificationAsRead).toHaveBeenCalledWith(71);
      expect(screen.getByTestId('page-unread-count')).toHaveTextContent('0');
    });
  });

  it('blocks non-admins from /admin/audit and supports admin audit filtering, inspection, and CSV export', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 4,
      name: 'Coordinator Rep',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR',
      assignedAreas: ['Central Hub']
    });
    notificationApi.getNotificationSummary.mockResolvedValue({
      unreadCount: 0,
      totalCount: 0,
      latestNotifications: []
    });

    const firstRender = renderApp(['/admin/audit']);
    await waitFor(() => {
      expect(screen.getByText(/access denied/i)).toBeInTheDocument();
    });
    expect(auditApi.getAuditEvents).not.toHaveBeenCalled();
    firstRender.unmount();

    localStorage.setItem(TOKEN_STORAGE_KEY, 'admin-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Platform Admin',
      email: 'admin@relieflink.org',
      role: 'ADMIN'
    });
    auditApi.getAuditEvents.mockResolvedValue({
      content: [
        {
          id: 901,
          actorId: null,
          actorName: 'System Scheduler',
          actorEmail: 'System',
          actorRole: 'SYSTEM',
          source: 'SYSTEM',
          entityType: 'AidNeed',
          entityId: 42,
          action: 'NEED_EXPIRED',
          description: 'SYSTEM_AUTO_EXPIRY: Need #42 expired.',
          createdAt: '2026-12-18T12:00:00'
        }
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    auditApi.getAuditEventById.mockResolvedValue({
      id: 901,
      actorId: null,
      actorName: 'System Scheduler',
      actorEmail: 'System',
      actorRole: 'SYSTEM',
      source: 'SYSTEM',
      entityType: 'AidNeed',
      entityId: 42,
      action: 'NEED_EXPIRED',
      description: 'SYSTEM_AUTO_EXPIRY: Need #42 expired.',
      createdAt: '2026-12-18T12:00:00'
    });
    auditApi.exportAuditCsv.mockResolvedValue('relieflink-audit-history-2026-12-18.csv');

    renderApp(['/admin/audit']);

    expect(await screen.findByText('SYSTEM_AUTO_EXPIRY: Need #42 expired.')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /more filters/i }));
    fireEvent.change(screen.getByLabelText('Source'), { target: { value: 'SYSTEM' } });
    await waitFor(() => {
      expect(auditApi.getAuditEvents).toHaveBeenLastCalledWith(
        expect.objectContaining({ source: 'SYSTEM', page: 0, size: 20 })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'Inspect' }));
    expect(await screen.findByRole('dialog', { name: 'Audit Event Details' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Close' }));

    fireEvent.click(screen.getByRole('button', { name: 'Export Audit CSV' }));
    await waitFor(() => {
      expect(auditApi.exportAuditCsv).toHaveBeenCalledTimes(1);
      expect(
        screen.getByText(/Exported filtered audit log as relieflink-audit-history-2026-12-18.csv/i)
      ).toBeInTheDocument();
    });
  });
});
