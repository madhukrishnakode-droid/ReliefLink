import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as dashboardApi from '../api/dashboardApi';
import AppRoutes from '../routes/AppRoutes';
import { AuthProvider } from '../context/AuthContext';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/dashboardApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Role-Based Dashboards Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('renders coordinator dashboard KPIs, fulfilment charts, links, attention items, and manual refresh', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Field Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    const payload = {
      totalNeeds: 4,
      pendingNeeds: 1,
      openNeeds: 2,
      partiallyFulfilledNeeds: 1,
      fulfilledNeeds: 1,
      expiredNeeds: 0,
      rejectedNeeds: 0,
      cancelledNeeds: 0,
      totalOffers: 3,
      availableOffers: 2,
      scheduledOffers: 1,
      exhaustedOffers: 0,
      expiredOffers: 0,
      withdrawnOffers: 0,
      totalAllocations: 2,
      activeAllocations: 1,
      reservedAllocations: 1,
      dispatchedAllocations: 0,
      fulfilledAllocations: 1,
      cancelledAllocations: 0,
      totalPartners: 2,
      verifiedPartners: 1,
      pendingPartners: 1,
      rejectedPartners: 0,
      totalVolunteers: 5,
      activeVolunteers: 2,
      acceptedVolunteerCount: 1,
      inProgressVolunteerCount: 2,
      assignedTasks: 1,
      acceptedTasks: 1,
      pickedUpTasks: 1,
      deliveredUnverifiedTasks: 1,
      confirmedTasks: 1,
      overdueTasks: 1,
      declinedTasks: 0,
      cancelledTasks: 0,
      pendingDeliveryVerification: 1,
      awaitingAcknowledgementDeliveries: 0,
      underReviewDeliveries: 1,
      rejectedDeliveryEvidence: 0,
      unresolvedDeliveryDiscrepancies: 0,
      verifiedDeliveries: 1,
      totalEligibleVerifiedNeeds: 3,
      averageVerifiedFulfilmentPercentage: 60.0,
      fullyFulfilledNeedRate: 33.33,
      needStatusDistribution: [
        { status: 'PENDING', label: 'Pending', count: 1 },
        { status: 'OPEN', label: 'Open', count: 1 },
        { status: 'PARTIALLY_FULFILLED', label: 'Partially Fulfilled', count: 1 },
        { status: 'FULFILLED', label: 'Fulfilled', count: 1 }
      ],
      categoryFulfilment: [
        { category: 'FOOD', eligibleNeedCount: 2, fulfilledNeedCount: 1, partiallyFulfilledNeedCount: 1, averageVerifiedFulfilmentPercentage: 80.0 }
      ],
      areaFulfilment: [
        { area: 'East Ward', eligibleNeedCount: 2, fulfilledNeedCount: 1, partiallyFulfilledNeedCount: 1, averageVerifiedFulfilmentPercentage: 80.0 }
      ],
      urgentNeeds: [
        { id: 10, category: 'FOOD', quantity: 100, unit: 'KG', area: 'East Ward', urgency: 'CRITICAL', status: 'OPEN', validUntil: '2026-12-25T10:00:00' }
      ],
      recentOverdueTasks: [
        { id: 22, resourceName: 'Rice Sacks', volunteerName: 'Alice', plannedDeliveryAt: '2026-12-17T10:00:00', status: 'ACCEPTED', overdue: true }
      ],
      recentPendingDeliveries: [
        { id: 25, resourceName: 'Water Bottles', volunteerName: 'Bob', deliveredAt: '2026-12-18T09:00:00', verificationStatus: 'UNDER_REVIEW', hasDiscrepancy: false }
      ],
      attentionItems: [
        { type: 'PENDING_PARTNERS', title: 'Pending Partner Verification', description: '1 organization awaiting approval', count: 1, severity: 'HIGH', targetRoute: '/coordinator/partners?status=PENDING' }
      ],
      recentActivities: [
        { entityType: 'DispatchTask', entityId: 25, action: 'DELIVERY_PROOF_SUBMITTED', description: 'Volunteer submitted proof', authorizedActorName: 'Bob', createdAt: '2026-12-18T09:05:00' }
      ]
    };

    dashboardApi.getCoordinatorDashboard
      .mockResolvedValueOnce(payload)
      .mockResolvedValueOnce({ ...payload, openNeeds: 3 });

    const { unmount } = renderApp(['/coordinator/dashboard']);

    expect(await screen.findByText('Coordinator Operations Dashboard')).toBeInTheDocument();
    expect(await screen.findByText('60%')).toBeInTheDocument();
    expect(screen.getByText('33.33%')).toBeInTheDocument();
    expect(screen.getByText('Pending Partner Verification')).toBeInTheDocument();
    expect(screen.getByText(/volunteer submitted proof/i)).toBeInTheDocument();

    // Card filter deep links
    expect(screen.getByRole('link', { name: /open needs/i })).toHaveAttribute('href', '/coordinator/needs?activeOnly=true');
    expect(screen.getByRole('link', { name: /overdue tasks/i })).toHaveAttribute('href', '/coordinator/dispatch?overdue=true');
    expect(screen.getByRole('link', { name: /fulfilled needs/i })).toHaveAttribute('href', '/coordinator/needs?status=FULFILLED');

    // Manual refresh triggers updated fetch
    fireEvent.click(screen.getByRole('button', { name: /refresh dashboard/i }));
    await waitFor(() => {
      expect(dashboardApi.getCoordinatorDashboard).toHaveBeenCalledTimes(2);
    });
    await waitFor(() => {
      expect(screen.getAllByText('3').length).toBeGreaterThan(0);
    });
    unmount();
  });

  it('handles partner verification states, missing profile, and expired uncommitted quantities', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });

    dashboardApi.getPartnerDashboard.mockResolvedValueOnce({
      organizationProfileExists: false,
      verifiedOrganization: false,
      totalOffers: 0,
      availableOffers: 0,
      scheduledOffers: 0,
      exhaustedOffers: 0,
      expiredOffers: 0,
      withdrawnOffers: 0,
      totalAllocations: 0,
      activeAllocations: 0,
      upcomingPickups: 0,
      inTransitDeliveries: 0,
      pendingDeliveryVerification: 0,
      verifiedDeliveries: 0,
      offerStatusDistribution: [],
      resourceContributionSummaries: [],
      recentAllocations: [],
      recentContributions: [],
      attentionItems: []
    });

    const firstRender = renderApp(['/partner/dashboard']);
    expect(await screen.findByText('Organization Profile Required')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /publish resource offer/i })).toBeDisabled();
    firstRender.unmount();

    dashboardApi.getPartnerDashboard.mockResolvedValueOnce({
      organizationProfileExists: true,
      verifiedOrganization: false,
      organizationId: 7,
      organizationName: 'Relief Goods NGO',
      organizationType: 'NGO',
      serviceArea: 'Central Hub',
      verificationStatus: 'REJECTED',
      verificationRemarks: 'Missing phone verification',
      totalOffers: 1,
      availableOffers: 0,
      scheduledOffers: 0,
      exhaustedOffers: 0,
      expiredOffers: 1,
      withdrawnOffers: 0,
      totalAllocations: 0,
      activeAllocations: 0,
      upcomingPickups: 0,
      inTransitDeliveries: 0,
      pendingDeliveryVerification: 0,
      verifiedDeliveries: 0,
      offerStatusDistribution: [{ status: 'EXPIRED', label: 'Expired', count: 1 }],
      resourceContributionSummaries: [
        {
          offerId: 5,
          resourceName: 'Expired Cots',
          category: 'SHELTER',
          unit: 'PIECE',
          offeredQuantity: 25,
          activeReservedQuantity: 0,
          verifiedDeliveredQuantity: 0,
          remainingUncommittedQuantity: 25,
          currentlyAllocatableQuantity: 0,
          status: 'EXPIRED',
          allocatable: false,
          availabilityNote: 'Offer expired (uncommitted quantity is not currently allocatable)'
        }
      ],
      recentAllocations: [],
      recentContributions: [],
      attentionItems: []
    });

    renderApp(['/partner/dashboard']);
    expect(await screen.findByText('Relief Goods NGO')).toBeInTheDocument();
    expect(screen.getByText(/missing phone verification/i)).toBeInTheDocument();
    expect(screen.getByText('Expired Cots')).toBeInTheDocument();
    expect(screen.getAllByText(/25 PIECE/i).length).toBeGreaterThan(0);
    expect(screen.getAllByText(/0 PIECE/i).length).toBeGreaterThan(0);
    expect(screen.getByText(/offer expired \(uncommitted quantity is not currently allocatable\)/i)).toBeInTheDocument();
  });

  it('renders volunteer dashboard task actions, empty states, error retry, and preserves prior data on refresh error', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 3,
      name: 'Alice Volunteer',
      email: 'alice@relieflink.org',
      role: 'VOLUNTEER'
    });

    dashboardApi.getVolunteerDashboard
      .mockRejectedValueOnce({ response: { data: { message: 'Temporary service error' } } })
      .mockResolvedValueOnce({
        volunteerId: 3,
        volunteerName: 'Alice Volunteer',
        totalTasks: 2,
        assignedTasks: 1,
        acceptedTasks: 0,
        declinedTasks: 0,
        pickedUpTasks: 0,
        deliveredTasks: 0,
        confirmedTasks: 1,
        cancelledTasks: 0,
        overdueTasks: 0,
        todaysTasks: 1,
        upcomingTaskCount: 1,
        pendingDeliveryVerification: 0,
        rejectedDeliveryEvidence: 0,
        verifiedDeliveries: 1,
        taskStatusDistribution: [
          { status: 'ASSIGNED', label: 'Assigned', count: 1 },
          { status: 'CONFIRMED', label: 'Confirmed', count: 1 }
        ],
        upcomingTasks: [
          { id: 31, resourceName: 'Blankets', allocatedQty: 15, unit: 'PIECE', partnerName: 'Core', pickupArea: 'Hub', deliveryArea: 'Ward A', status: 'ASSIGNED', overdue: false }
        ],
        tasksRequiringAction: [
          { id: 31, resourceName: 'Blankets', allocatedQty: 15, unit: 'PIECE', pickupArea: 'Hub', deliveryArea: 'Ward A', status: 'ASSIGNED', overdue: false }
        ],
        recentCompletedDeliveries: [],
        weeklyVerifiedDeliveryActivity: [
          { periodStart: '2026-12-12', periodEnd: '2026-12-18', label: 'Dec 12–Dec 18', count: 1 }
        ],
        attentionItems: []
      })
      .mockRejectedValueOnce({ response: { data: { message: 'Background refresh timed out' } } });

    renderApp(['/volunteer/dashboard']);

    expect(await screen.findByText('Temporary service error')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /retry/i }));

    expect(await screen.findByText('Tasks Requiring Immediate Action')).toBeInTheDocument();
    expect(screen.getAllByText(/blankets/i).length).toBeGreaterThan(0);
    expect(screen.getByRole('link', { name: /new assignments/i })).toHaveAttribute('href', '/volunteer/tasks?status=ASSIGNED');
    expect(screen.getByText(/no verified deliveries completed yet/i)).toBeInTheDocument();

    // Background refresh fails -> preserves already loaded cards while surfacing error
    fireEvent.click(screen.getByRole('button', { name: /refresh dashboard/i }));
    expect(await screen.findByText('Background refresh timed out')).toBeInTheDocument();
    expect(screen.getByText('Tasks Requiring Immediate Action')).toBeInTheDocument();
  });
});
