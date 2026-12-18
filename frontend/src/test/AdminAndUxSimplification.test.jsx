import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as adminApi from '../api/adminApi';
import * as authApi from '../api/authApi';
import * as dashboardApi from '../api/dashboardApi';
import * as notificationApi from '../api/notificationApi';
import * as reportApi from '../api/reportApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/adminApi');
vi.mock('../api/authApi');
vi.mock('../api/dashboardApi');
vi.mock('../api/notificationApi');
vi.mock('../api/reportApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('Admin Role Separation & UX Simplification Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    authApi.getCurrentUser.mockReset();
    localStorage.clear();
    notificationApi.getNotificationSummary.mockResolvedValue({
      unreadCount: 0,
      totalCount: 0,
      latestNotifications: []
    });
  });

  it('renders Admin sidebar and dashboard, and blocks coordinator from /admin/users', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'admin-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'System Admin',
      email: 'admin@relieflink.org',
      role: 'ADMIN'
    });
    adminApi.getAdminDashboard.mockResolvedValue({
      totalUsers: 12,
      activeUsers: 11,
      inactiveUsers: 1,
      totalOrganizations: 4,
      pendingOrganizations: 2,
      verifiedOrganizations: 2,
      rejectedOrganizations: 0,
      totalCoordinators: 3,
      pendingCoordinators: 0,
      activeCoordinators: 3,
      unassignedCoordinators: 1,
      totalPartners: 4,
      totalVolunteers: 4,
      totalNeeds: 8,
      openNeeds: 5,
      fulfilledNeeds: 3,
      totalOffers: 6,
      availableOffers: 4,
      activeAllocations: 3,
      verifiedDeliveries: 5,
      pendingDeliveries: 1,
      overdueTasks: 0,
      pendingOrganizationPreviews: [],
      unassignedCoordinatorPreviews: [
        { id: 7, name: 'New Coord', email: 'newcoord@relieflink.org', createdAt: '2026-12-18T10:00:00' }
      ],
      attentionItems: [],
      recentActivity: [],
      generatedAt: '2026-12-18T12:00:00'
    });

    const first = renderApp(['/admin/dashboard']);
    expect(await screen.findByText('System Administration Overview')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Field Coordinators' })).toHaveAttribute('href', '/admin/coordinators');
    expect(screen.getByRole('link', { name: 'Audit History' })).toHaveAttribute('href', '/admin/audit');
    expect(await screen.findByText('newcoord@relieflink.org')).toBeInTheDocument();
    first.unmount();

    // Coordinator cannot access admin pages -> Access Denied (403)
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Maya Field Coord',
      email: 'maya@relieflink.org',
      role: 'COORDINATOR',
      assignedAreas: ['North Zone']
    });

    renderApp(['/admin/users']);
    expect(await screen.findByText(/access denied \(403\)/i)).toBeInTheDocument();
  });

  it('supports Admin User Management activation/deactivation and Coordinator area assignment', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'admin-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'System Admin',
      email: 'admin@relieflink.org',
      role: 'ADMIN'
    });

    adminApi.getAdminUsers.mockResolvedValue({
      content: [
        {
          id: 5,
          name: 'Volunteer One',
          email: 'vol1@relieflink.org',
          role: 'VOLUNTEER',
          active: true,
          createdAt: '2026-12-18T08:00:00'
        }
      ],
      page: 0,
      size: 12,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    adminApi.deactivateUser.mockResolvedValue({
      id: 5,
      name: 'Volunteer One',
      email: 'vol1@relieflink.org',
      role: 'VOLUNTEER',
      active: false
    });

    const usersRender = renderApp(['/admin/users']);
    expect(await screen.findByText('Volunteer One')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Deactivate' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Deactivate Account' }));

    await waitFor(() => {
      expect(adminApi.deactivateUser).toHaveBeenCalledWith(5);
    });
    expect(await screen.findByText(/is now Inactive/i)).toBeInTheDocument();
    usersRender.unmount();

    adminApi.getAdminCoordinators.mockResolvedValue({
      content: [
        {
          id: 9,
          name: 'Area Coord',
          email: 'coord@relieflink.org',
          active: true,
          assignedAreas: ['North Zone'],
          needsCreatedCount: 2,
          activeNeedsCount: 1,
          activeAllocationsCount: 1,
          dispatchesCreatedCount: 1,
          createdAt: '2026-12-18T08:00:00'
        }
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1
    });
    adminApi.updateCoordinatorAreas.mockResolvedValue({
      id: 9,
      name: 'Area Coord',
      assignedAreas: ['North Zone', 'Central Hub']
    });

    renderApp(['/admin/coordinators']);
    expect(await screen.findByText('Area Coord')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Assign Areas' }));
    fireEvent.change(screen.getByLabelText(/service areas/i), {
      target: { value: 'North Zone, Central Hub' }
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save Areas' }));

    await waitFor(() => {
      expect(adminApi.updateCoordinatorAreas).toHaveBeenCalledWith(9, ['North Zone', 'Central Hub']);
    });
  });

  it('displays Field Coordinator label, assigned areas on Profile, and unassigned onboarding banner', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Unassigned Coordinator',
      email: 'coord.empty@relieflink.org',
      role: 'COORDINATOR',
      assignedAreas: [],
      active: true
    });
    dashboardApi.getCoordinatorDashboard.mockResolvedValue({
      areasAssigned: false,
      assignedAreas: [],
      totalNeeds: 0,
      openNeeds: 0,
      pendingNeeds: 0,
      partiallyFulfilledNeeds: 0,
      fulfilledNeeds: 0,
      expiredNeeds: 0,
      overdueTasks: 0,
      assignedTasks: 0,
      pickedUpTasks: 0,
      pendingDeliveryVerification: 0,
      underReviewDeliveries: 0,
      unresolvedDeliveryDiscrepancies: 0,
      verifiedDeliveries: 0,
      availableOffers: 0,
      scheduledOffers: 0,
      exhaustedOffers: 0,
      activeAllocations: 0,
      reservedAllocations: 0,
      dispatchedAllocations: 0,
      verifiedPartners: 0,
      totalVolunteers: 0,
      activeVolunteers: 0,
      acceptedVolunteerCount: 0,
      inProgressVolunteerCount: 0,
      totalEligibleVerifiedNeeds: 0,
      averageVerifiedFulfilmentPercentage: null,
      fullyFulfilledNeedRate: null,
      needStatusDistribution: [],
      categoryFulfilment: [],
      areaFulfilment: [],
      urgentNeeds: [],
      recentOverdueTasks: [],
      recentPendingDeliveries: [],
      attentionItems: [],
      recentActivities: []
    });

    const dashRender = renderApp(['/coordinator/dashboard']);
    expect(await screen.findByText('No Service Areas Assigned Yet')).toBeInTheDocument();
    expect(screen.getAllByText('Field Coordinator').length).toBeGreaterThan(0);
    // Simplified coordinator sidebar has 6 clean links, no Audit History link
    expect(screen.queryByRole('link', { name: 'Audit History' })).not.toBeInTheDocument();
    dashRender.unmount();

    renderApp(['/profile']);
    expect(await screen.findByText('My Profile')).toBeInTheDocument();
    expect(screen.getAllByText('Field Coordinator').length).toBeGreaterThan(0);
    expect(screen.getByText(/no service areas are assigned to your field coordinator account yet/i)).toBeInTheDocument();
  });

  it('calls /api/admin/reports scope when Admin opens AdminReportsPage', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'admin-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'System Admin',
      email: 'admin@relieflink.org',
      role: 'ADMIN'
    });
    reportApi.getReportOverview.mockResolvedValue({
      eligibleVerifiedNeeds: 0,
      activeOpenNeeds: 0,
      expiredNeeds: 0,
      averageVerifiedNeedFulfilmentPercentage: null,
      fullyFulfilledNeedRate: null,
      verifiedDeliveryCount: 0,
      reportedDeliveryCount: 0,
      pendingDeliveryVerificationCount: 0,
      onTimeDeliveryRate: null,
      participatingPartnerCount: 0,
      participatingVolunteerCount: 0,
      resourceOfferCount: 0,
      appliedFilters: {}
    });
    reportApi.getTrendReport.mockResolvedValue({ grouping: 'DAILY', series: [] });

    renderApp(['/admin/reports']);
    await waitFor(() => {
      expect(reportApi.getReportOverview).toHaveBeenCalledWith(expect.any(Object), { reportScope: 'ADMIN' });
    });
  });

  it('redirects pending and rejected coordinators to account status page and handles resubmission', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'pending-coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 40,
      name: 'Maya Pending',
      email: 'maya.pending@relieflink.org',
      role: 'COORDINATOR',
      approvalStatus: 'PENDING',
      preferredServiceArea: 'East Harbor',
      assignedAreas: [],
      active: true
    });

    const pendingView = renderApp(['/coordinator/dashboard']);
    expect(await screen.findByText('Pending Administrator Approval')).toBeInTheDocument();
    expect(screen.getByText('East Harbor')).toBeInTheDocument();
    expect(dashboardApi.getCoordinatorDashboard).not.toHaveBeenCalled();
    expect(screen.queryByRole('link', { name: 'Community Needs' })).not.toBeInTheDocument();
    pendingView.unmount();

    localStorage.setItem(TOKEN_STORAGE_KEY, 'rejected-coord-jwt');
    authApi.getCurrentUser
      .mockResolvedValueOnce({
        id: 41,
        name: 'Maya Rejected',
        email: 'maya.rejected@relieflink.org',
        role: 'COORDINATOR',
        approvalStatus: 'REJECTED',
        preferredServiceArea: 'East Harbor',
        approvalRemarks: 'Incorrect district name',
        assignedAreas: [],
        active: true
      })
      .mockResolvedValueOnce({
        id: 41,
        name: 'Maya Rejected',
        email: 'maya.rejected@relieflink.org',
        role: 'COORDINATOR',
        approvalStatus: 'PENDING',
        preferredServiceArea: 'Harbor Zone',
        assignedAreas: [],
        active: true
      });
    authApi.resubmitCoordinatorRegistration.mockResolvedValue({
      id: 41,
      approvalStatus: 'PENDING',
      preferredServiceArea: 'Harbor Zone'
    });

    renderApp(['/coordinator/needs']);
    expect(await screen.findByText('Field Coordinator Account Status')).toBeInTheDocument();
    expect(await screen.findByText(/Incorrect district name/)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/preferred service area/i), {
      target: { value: 'Harbor Zone' }
    });
    fireEvent.click(screen.getByRole('button', { name: /resubmit for approval/i }));

    await waitFor(() => {
      expect(authApi.resubmitCoordinatorRegistration).toHaveBeenCalledWith({
        name: 'Maya Rejected',
        preferredServiceArea: 'Harbor Zone'
      });
    });
  });

  it('supports Pending, Approved, and Rejected tabs with Admin coordinator approval and rejection', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'admin-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'System Admin',
      email: 'admin@relieflink.org',
      role: 'ADMIN'
    });

    adminApi.getAdminCoordinators.mockImplementation(async (params = {}) => {
      if (params.approvalStatus === 'PENDING') {
        return {
          content: [
            {
              id: 77,
              name: 'Applicant Sara',
              email: 'sara@relieflink.org',
              active: true,
              approvalStatus: 'PENDING',
              preferredServiceArea: 'South Bay',
              assignedAreas: [],
              needsCreatedCount: 0,
              activeNeedsCount: 0,
              activeAllocationsCount: 0,
              dispatchesCreatedCount: 0,
              createdAt: '2026-12-18T11:00:00'
            }
          ],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1
        };
      }
      return { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    });
    adminApi.approveCoordinator.mockResolvedValue({
      id: 77,
      name: 'Applicant Sara',
      email: 'sara@relieflink.org',
      approvalStatus: 'APPROVED',
      assignedAreas: []
    });

    renderApp(['/admin/coordinators']);
    expect(await screen.findByRole('tab', { name: /pending/i })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: /approved/i })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: /rejected/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: /pending/i }));
    expect(await screen.findByText('Applicant Sara')).toBeInTheDocument();
    expect(screen.getByText('South Bay')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /^approve$/i }));
    fireEvent.click(await screen.findByRole('button', { name: /confirm approval/i }));

    await waitFor(() => {
      expect(adminApi.approveCoordinator).toHaveBeenCalledWith(77, {
        remarks: '',
        assignedAreas: undefined
      });
    });
  });
});
