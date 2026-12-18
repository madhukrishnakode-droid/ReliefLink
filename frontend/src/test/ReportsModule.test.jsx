import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as partnerApi from '../api/partnerApi';
import * as reportApi from '../api/reportApi';
import * as volunteerApi from '../api/volunteerApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/reportApi');
vi.mock('../api/partnerApi');
vi.mock('../api/volunteerApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Reports & Analytics Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    partnerApi.getOrganizations.mockResolvedValue({ content: [] });
    volunteerApi.getVolunteers.mockResolvedValue({ content: [] });
  });

  it('renders coordinator overview, validates date filters, navigates tabs, paginates, sorts, and exports CSV', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Field Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    reportApi.getReportOverview.mockResolvedValue({
      eligibleVerifiedNeeds: 5,
      activeOpenNeeds: 2,
      expiredNeeds: 1,
      averageVerifiedNeedFulfilmentPercentage: 75.0,
      fullyFulfilledNeedRate: 40.0,
      verifiedDeliveryCount: 4,
      reportedDeliveryCount: 5,
      pendingDeliveryVerificationCount: 1,
      onTimeDeliveryRate: 80.0,
      participatingPartnerCount: 2,
      participatingVolunteerCount: 3,
      resourceOfferCount: 4,
      generatedAt: '2026-12-18T14:00:00'
    });
    reportApi.getTrendReport.mockResolvedValue({
      grouping: 'DAILY',
      series: [{ label: 'Dec 18', needsRegistered: 2, offersPublished: 1, deliveriesCompleted: 2, deliveriesVerified: 2 }]
    });
    reportApi.getFulfilmentReport.mockResolvedValue({
      content: [
        {
          needId: 10,
          category: 'FOOD',
          area: 'East Ward',
          requiredQuantity: 100,
          unit: 'KG',
          activeReservedQuantity: 0,
          verifiedDeliveredQuantity: 100,
          remainingUnfulfilledQuantity: 0,
          verifiedFulfilmentPercentage: 100,
          status: 'FULFILLED'
        }
      ],
      page: 0,
      size: 20,
      totalElements: 25,
      totalPages: 2,
      summary: {
        mode: 'COHORT',
        eligibleVerifiedNeeds: 25,
        fullyFulfilledNeeds: 10,
        partiallyFulfilledNeeds: 5,
        averageVerifiedNeedFulfilmentPercentage: 75,
        fullyFulfilledNeedRate: 40,
        metricLabel: 'Current verified fulfilment of the selected need cohort'
      },
      unitSummaries: [{ category: 'FOOD', unit: 'KG', requiredQuantity: 100, verifiedDeliveredQuantity: 100 }],
      appliedFilters: { category: 'FOOD', dateBasis: 'Community need creation date' },
      generatedAt: '2026-12-18T14:01:00'
    });
    reportApi.exportReportCSV.mockResolvedValue('relieflink-fulfilment-report-2026-12-18.csv');

    renderApp(['/coordinator/reports']);

    expect(await screen.findByText('75%')).toBeInTheDocument();
    expect(screen.getByText('80%')).toBeInTheDocument();

    // Invalid date range caught client-side before sending API call
    fireEvent.change(screen.getByLabelText(/from date/i), { target: { value: '2026-12-20' } });
    fireEvent.change(screen.getByLabelText(/to date/i), { target: { value: '2026-12-10' } });
    fireEvent.click(screen.getByRole('button', { name: /apply filters/i }));
    expect(await screen.findByText(/from date cannot be later than to date/i)).toBeInTheDocument();

    // Navigate to Verified Fulfilment tab
    fireEvent.click(screen.getByRole('link', { name: /verified fulfilment/i }));
    expect(await screen.findByText('Verified Fulfilment Details')).toBeInTheDocument();
    expect(screen.getByText('East Ward')).toBeInTheDocument();

    // Trigger sort & next page
    fireEvent.click(screen.getByRole('button', { name: /verified %/i }));
    await waitFor(() => {
      expect(reportApi.getFulfilmentReport).toHaveBeenCalledWith(
        expect.objectContaining({ sort: 'verifiedFulfilmentPercentage,desc' })
      );
    });
    fireEvent.click(screen.getByRole('button', { name: /next/i }));
    await waitFor(() => {
      expect(reportApi.getFulfilmentReport).toHaveBeenCalledWith(expect.objectContaining({ page: 1 }));
    });

    // Export CSV succeeds cleanly
    fireEvent.click(screen.getByRole('button', { name: /export csv/i }));
    await waitFor(() => {
      expect(reportApi.exportReportCSV).toHaveBeenCalledWith('fulfilment', expect.any(Object));
    });
    expect(await screen.findByText(/downloaded relieflink-fulfilment-report-2026-12-18\.csv/i)).toBeInTheDocument();
  });

  it('displays CSV export errors cleanly and renders SDG impact disclaimer', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    reportApi.getImpactReport.mockResolvedValue({
      disclaimerLabel: 'ReliefLink operational indicators aligned with selected SDGs (not official UN SDG measurements).',
      sdgSections: [
        {
          sdgCode: 'SDG 2',
          sdgTitle: 'Zero Hunger',
          description: 'Food needs supported',
          needsSupportedCount: 2,
          fullyFulfilledCount: 1,
          verifiedDeliveriesCount: 3,
          fulfilmentRatePercentage: 75,
          compatibleQuantities: [{ category: 'FOOD', unit: 'KG', verifiedDeliveredQuantity: 100 }]
        }
      ],
      householdSizeBandDistribution: [{ status: '3-5', label: '3-5', count: 2 }],
      generatedAt: '2026-12-18T14:05:00'
    });
    reportApi.getTrendReport.mockResolvedValue({ grouping: 'WEEKLY', series: [] });
    reportApi.exportReportCSV.mockRejectedValue({
      response: { data: { message: 'Export exceeds maximum limit of 5000 rows.' } }
    });

    renderApp(['/coordinator/reports/impact']);

    expect(await screen.findByText(/not official UN SDG measurements/i)).toBeInTheDocument();
    expect(screen.getByText('Zero Hunger')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /export csv/i }));
    expect(await screen.findByText(/export exceeds maximum limit of 5000 rows/i)).toBeInTheDocument();
    expect(screen.queryByText(/downloaded/i)).not.toBeInTheDocument();
  });

  it('handles partner personal reports, missing org prompt, resource tab, and enforces volunteer route block', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Partner User',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });

    reportApi.getOwnPartnerContributionReport.mockResolvedValue({
      content: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
      summary: { organizationProfileExists: false, verifiedDeliveryCount: 0 },
      unitSummaries: [],
      generatedAt: '2026-12-18T14:10:00'
    });
    reportApi.getOwnPartnerResourceReport.mockResolvedValue({
      content: [
        {
          offerId: 5,
          resourceName: 'Fortified Rice',
          category: 'FOOD',
          originalOfferedQuantity: 150,
          activeReservedQuantity: 0,
          verifiedDeliveredQuantity: 100,
          remainingUncommittedQuantity: 50,
          currentlyAllocatableQuantity: 50,
          verifiedUtilizationPercentage: 66.67,
          unit: 'KG',
          status: 'PARTIALLY_ALLOCATED'
        }
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
      summary: { totalOffers: 1, availableOffers: 1, exhaustedOffers: 0, expiredOffers: 0, withdrawnOffers: 0 },
      unitSummaries: [{ category: 'FOOD', unit: 'KG', offeredQuantity: 150, verifiedDeliveredQuantity: 100, activeReservedQuantity: 0, remainingQuantity: 50 }],
      generatedAt: '2026-12-18T14:10:00'
    });

    const first = renderApp(['/partner/reports']);
    expect(await screen.findByText(/please register your partner organization profile first/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /resource utilization/i }));
    expect(await screen.findByText(/fortified rice/i)).toBeInTheDocument();
    first.unmount();

    // Volunteer blocked from coordinator reports -> 403 Unauthorized screen
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 3,
      name: 'Volunteer User',
      email: 'vol@relieflink.org',
      role: 'VOLUNTEER'
    });
    renderApp(['/coordinator/reports']);
    expect(await screen.findByText(/access denied \(403\)/i)).toBeInTheDocument();
  });
});
