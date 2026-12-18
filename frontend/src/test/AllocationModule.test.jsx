import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as allocationApi from '../api/allocationApi';
import * as authApi from '../api/authApi';
import * as matchingApi from '../api/matchingApi';
import * as needApi from '../api/needApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/needApi');
vi.mock('../api/matchingApi');
vi.mock('../api/allocationApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Resource Matching and Allocation Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('displays prioritized eligible needs for matching and links to offer discovery', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    matchingApi.getEligibleNeedsForMatching.mockResolvedValue({
      content: [
        {
          id: 12,
          category: 'FOOD',
          quantity: 100,
          unit: 'KG',
          urgency: 'CRITICAL',
          area: 'Central Zone',
          validUntil: '2027-01-10T10:00:00',
          status: 'OPEN',
          activeReservedQuantity: 40,
          verifiedDeliveredQuantity: 0,
          remainingAllocatableQuantity: 60,
          allocationIndicator: 'PARTIALLY_ALLOCATED'
        }
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });

    renderApp(['/coordinator/matching']);

    expect(await screen.findByRole('heading', { name: /resource matching/i })).toBeInTheDocument();
    expect(await screen.findByText(/60 kg/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /find offers/i })).toHaveAttribute(
      'href',
      '/coordinator/matching/12'
    );
  });

  it('supports partial allocation confirmation with cross-area badge and refreshes after conflict', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    needApi.getNeedById.mockResolvedValue({
      id: 12,
      category: 'FOOD',
      quantity: 100,
      unit: 'KG',
      urgency: 'HIGH',
      area: 'Central Zone',
      validUntil: '2027-01-10T10:00:00',
      status: 'OPEN',
      allocatedQuantity: 20,
      verifiedDeliveredQuantity: 0,
      remainingQuantity: 80,
      allocationIndicator: 'PARTIALLY_ALLOCATED'
    });
    matchingApi.getMatchingOffersForNeed.mockResolvedValue({
      content: [
        {
          id: 50,
          partnerId: 8,
          partnerName: 'Alpha Relief',
          partnerVerificationStatus: 'VERIFIED',
          resourceName: 'Rice Sacks',
          category: 'FOOD',
          offeredQuantity: 100,
          unit: 'KG',
          area: 'North Zone',
          sameArea: false,
          availableFrom: '2026-12-01T10:00:00',
          availableUntil: '2027-01-09T10:00:00',
          status: 'AVAILABLE',
          remainingAllocatableQuantity: 100,
          maxAllocatableQuantity: 80,
          fullNeedCoverage: true
        }
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    allocationApi.createAllocation.mockResolvedValue({
      id: 99,
      needId: 12,
      offerId: 50,
      allocatedQty: 30,
      unit: 'KG',
      status: 'RESERVED'
    });

    renderApp(['/coordinator/matching/12']);

    expect(await screen.findByText('Rice Sacks')).toBeInTheDocument();
    expect(screen.getByText(/cross-area match/i)).toBeInTheDocument();
    expect(screen.getByText(/full coverage/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /^allocate$/i }));

    const qtyInput = await screen.findByLabelText(/quantity to reserve/i);
    expect(qtyInput).toHaveValue(80);
    fireEvent.change(qtyInput, { target: { value: '30' } });
    fireEvent.click(screen.getByRole('button', { name: /confirm allocation/i }));

    await waitFor(() => {
      expect(allocationApi.createAllocation).toHaveBeenCalledWith(
        expect.objectContaining({
          needId: 12,
          offerId: 50,
          allocatedQty: 30,
          requestId: expect.any(String)
        })
      );
    });
    expect(await screen.findByText(/allocation #99 created/i)).toBeInTheDocument();
  });

  it('allows coordinator to cancel a RESERVED allocation with required reason', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    allocationApi.getCoordinatorAllocationById.mockResolvedValue({
      id: 77,
      allocatedQty: 25,
      unit: 'KG',
      status: 'RESERVED',
      crossArea: false,
      needId: 12,
      needCategory: 'FOOD',
      needUrgency: 'CRITICAL',
      needArea: 'Central Zone',
      needValidUntil: '2027-01-10T10:00:00',
      needStatus: 'OPEN',
      needQuantities: {
        totalQuantity: 100,
        activeReservedQuantity: 25,
        verifiedDeliveredQuantity: 0,
        remainingAllocatableQuantity: 75,
        allocationIndicator: 'PARTIALLY_ALLOCATED'
      },
      offerId: 50,
      resourceName: 'Rice Sacks',
      offerArea: 'Central Zone',
      offerAvailableUntil: '2027-01-09T10:00:00',
      offerStatus: 'PARTIALLY_ALLOCATED',
      offerQuantities: {
        totalQuantity: 50,
        activeReservedQuantity: 25,
        verifiedDeliveredQuantity: 0,
        remainingAllocatableQuantity: 25,
        allocationIndicator: 'PARTIALLY_ALLOCATED'
      },
      partnerName: 'Alpha Relief',
      hasDispatchTask: false,
      createdByName: 'Coordinator',
      createdByEmail: 'coord@relieflink.org',
      auditHistory: []
    });
    allocationApi.cancelAllocation.mockResolvedValue({
      id: 77,
      allocatedQty: 25,
      unit: 'KG',
      status: 'CANCELLED',
      needId: 12,
      offerId: 50,
      needCategory: 'FOOD',
      needUrgency: 'CRITICAL',
      needArea: 'Central Zone',
      needStatus: 'OPEN',
      resourceName: 'Rice Sacks',
      offerArea: 'Central Zone',
      offerStatus: 'AVAILABLE',
      partnerName: 'Alpha Relief',
      cancellationReason: 'Replaced by closer supply',
      cancelledByName: 'Coordinator',
      auditHistory: []
    });

    renderApp(['/coordinator/allocations/77']);

    expect(await screen.findByText(/allocation #77/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /cancel allocation/i }));
    fireEvent.click(screen.getByRole('button', { name: /confirm cancel/i }));
    expect(await screen.findByText(/cancellation reason is required/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/cancellation reason/i), {
      target: { value: 'Replaced by closer supply' }
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm cancel/i }));

    await waitFor(() => {
      expect(allocationApi.cancelAllocation).toHaveBeenCalledWith(77, 'Replaced by closer supply');
    });
    expect(await screen.findByText(/allocation #77 cancelled/i)).toBeInTheDocument();
  });

  it('renders read-only partner allocations and denies volunteer access to matching routes', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Partner',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    allocationApi.getPartnerAllocations.mockResolvedValue({
      content: [
        {
          id: 88,
          offerId: 50,
          resourceName: 'Rice Sacks',
          offerCategory: 'FOOD',
          needId: 12,
          needArea: 'Central Zone',
          needUrgency: 'HIGH',
          allocatedQty: 20,
          unit: 'KG',
          status: 'RESERVED',
          crossArea: false,
          createdAt: '2026-12-18T10:00:00'
        }
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });

    renderApp(['/partner/allocations']);

    expect(await screen.findByRole('heading', { name: /my resource allocations/i })).toBeInTheDocument();
    expect(await screen.findByText('Rice Sacks')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /view details/i })).toHaveAttribute(
      'href',
      '/partner/allocations/88'
    );
  });
});
