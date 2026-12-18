import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as deliveryApi from '../api/deliveryApi';
import * as volunteerApi from '../api/volunteerApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/volunteerApi');
vi.mock('../api/deliveryApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Delivery and Verified Fulfilment Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('supports volunteer pickup confirmation and delivery reporting with verification reminder', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 5,
      name: 'Alice Volunteer',
      email: 'alice@relieflink.org',
      role: 'VOLUNTEER'
    });
    const acceptedTask = {
      id: 10,
      resourceName: 'Rice Bags',
      offerCategory: 'FOOD',
      allocatedQty: 60,
      unit: 'KG',
      partnerName: 'Alpha Care',
      partnerContactPerson: 'Meera',
      partnerContactNumber: '9876543210',
      pickupArea: 'Central Hub',
      deliveryArea: 'East Ward',
      status: 'ACCEPTED',
      overdue: false
    };
    const pickedUpTask = {
      ...acceptedTask,
      status: 'PICKED_UP',
      pickedUpAt: '2026-12-18T10:00:00'
    };
    const deliveredTask = {
      ...pickedUpTask,
      status: 'DELIVERED',
      deliveredAt: '2026-12-18T12:00:00',
      reportedDeliveredQty: 60,
      verificationStatus: 'PENDING'
    };

    volunteerApi.getMyTaskById.mockResolvedValue(acceptedTask);
    deliveryApi.confirmPickup.mockResolvedValue(pickedUpTask);
    deliveryApi.recordDelivery.mockResolvedValue(deliveredTask);

    renderApp(['/volunteer/tasks/10']);

    const pickupBtn = await screen.findByRole('button', { name: /confirm pickup/i });
    fireEvent.click(pickupBtn);
    const pickupDialog = await screen.findByRole('dialog');
    fireEvent.click(within(pickupDialog).getByRole('button', { name: /^confirm pickup$/i }));

    await waitFor(() => {
      expect(deliveryApi.confirmPickup).toHaveBeenCalledWith(10, '');
    });
    expect(await screen.findByRole('button', { name: /record delivery/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /record delivery/i }));
    fireEvent.change(await screen.findByLabelText(/delivered quantity/i), { target: { value: '60' } });
    fireEvent.click(screen.getByRole('button', { name: /confirm delivery/i }));

    await waitFor(() => {
      expect(deliveryApi.recordDelivery).toHaveBeenCalledWith(10, {
        deliveredQty: 60,
        remarks: null
      });
    });
    expect(await screen.findByText(/verification is required before fulfilment/i)).toBeInTheDocument();
  });

  it('supports volunteer acknowledgement code submission and clears code input', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 5,
      name: 'Alice Volunteer',
      email: 'alice@relieflink.org',
      role: 'VOLUNTEER'
    });
    const deliveredTask = {
      id: 11,
      resourceName: 'Drinking Water',
      offerCategory: 'WATER',
      allocatedQty: 40,
      unit: 'LITRE',
      partnerName: 'Alpha Care',
      pickupArea: 'Central Hub',
      deliveryArea: 'South Ward',
      status: 'DELIVERED',
      verificationStatus: 'PENDING',
      overdue: false
    };
    volunteerApi.getMyTaskById
      .mockResolvedValueOnce(deliveredTask)
      .mockResolvedValueOnce({
        ...deliveredTask,
        status: 'CONFIRMED',
        verificationStatus: 'VERIFIED',
        verificationMethod: 'ACKNOWLEDGEMENT_CODE',
        confirmedAt: '2026-12-18T13:00:00'
      });
    deliveryApi.submitAcknowledgement.mockResolvedValue({ dispatchStatus: 'CONFIRMED' });

    renderApp(['/volunteer/tasks/11']);

    const codeInput = await screen.findByLabelText(/6-digit acknowledgement code/i);
    fireEvent.change(codeInput, { target: { value: '482910' } });
    fireEvent.click(screen.getByRole('button', { name: /verify delivery/i }));

    await waitFor(() => {
      expect(deliveryApi.submitAcknowledgement).toHaveBeenCalledWith(11, '482910');
    });
    expect(await screen.findByText(/delivery verified & confirmed/i)).toBeInTheDocument();
    expect(localStorage.getItem('acknowledgementCode')).toBeNull();
  });

  it('supports coordinator acknowledgement code generation, queue, confirmation, and rejection', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    deliveryApi.getPendingDeliveries.mockResolvedValue({
      content: [
        {
          id: 21,
          allocationId: 8,
          resourceName: 'Blankets',
          category: 'SHELTER',
          allocatedQty: 30,
          reportedDeliveredQty: 30,
          unit: 'BOX',
          volunteerName: 'Alice Volunteer',
          partnerName: 'Alpha Care',
          deliveryArea: 'North Sector',
          deliveredAt: '2026-12-18T11:00:00',
          status: 'DELIVERED',
          verificationStatus: 'UNDER_REVIEW',
          hasDiscrepancy: false
        }
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });

    renderApp(['/coordinator/deliveries']);

    expect(await screen.findByRole('heading', { name: /delivery verification queue/i })).toBeInTheDocument();
    expect(await screen.findByText('Blankets')).toBeInTheDocument();
    expect(screen.getByTestId('verification-status-badge')).toHaveTextContent('UNDER REVIEW');
  });

  it('supports coordinator delivery confirmation on delivery details page', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    const underReview = {
      dispatchId: 21,
      dispatchStatus: 'DELIVERED',
      verificationStatus: 'UNDER_REVIEW',
      allocationId: 8,
      allocationStatus: 'DISPATCHED',
      allocatedQty: 30,
      reportedDeliveredQty: 30,
      unit: 'BOX',
      needId: 3,
      needStatus: 'OPEN',
      needFulfilment: {
        requiredQuantity: 60,
        activeReservedQuantity: 60,
        verifiedDeliveredQuantity: 0,
        remainingAllocatableQuantity: 0,
        fulfilmentStatus: 'OPEN'
      },
      resourceName: 'Blankets',
      volunteerName: 'Alice Volunteer',
      partnerName: 'Alpha Care',
      hasEvidence: true,
      proofRemarks: 'Logbook signed',
      acknowledgementGenerationCount: 0,
      dispatchAuditHistory: []
    };
    deliveryApi.getDeliveryDetails.mockResolvedValue(underReview);
    deliveryApi.generateAcknowledgementCode.mockResolvedValue({
      dispatchId: 21,
      acknowledgementCode: '731904',
      issuedAt: '2026-12-18T11:30:00',
      expiresAt: '2026-12-19T11:30:00',
      generationCount: 1,
      maxGenerationsPerTask: 5
    });
    deliveryApi.confirmDelivery.mockResolvedValue({
      ...underReview,
      dispatchStatus: 'CONFIRMED',
      verificationStatus: 'VERIFIED',
      allocationStatus: 'FULFILLED',
      verificationMethod: 'COORDINATOR_REVIEW',
      needStatus: 'PARTIALLY_FULFILLED',
      needFulfilment: {
        requiredQuantity: 60,
        activeReservedQuantity: 30,
        verifiedDeliveredQuantity: 30,
        remainingAllocatableQuantity: 0,
        fulfilmentStatus: 'PARTIALLY_FULFILLED'
      }
    });

    renderApp(['/coordinator/deliveries/21']);

    const genBtn = await screen.findByRole('button', { name: /generate acknowledgement code/i });
    fireEvent.click(genBtn);
    expect(await screen.findByText('731904')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /^confirm delivery$/i }));
    const confirmDialog = await screen.findByRole('dialog');
    fireEvent.change(within(confirmDialog).getByLabelText(/review remarks/i), {
      target: { value: 'Verified signed receipt' }
    });
    fireEvent.click(within(confirmDialog).getByRole('button', { name: /^confirm delivery$/i }));

    await waitFor(() => {
      expect(deliveryApi.confirmDelivery).toHaveBeenCalledWith('21', 'Verified signed receipt');
    });
    expect(await screen.findByText(/verified fulfilment: 50%/i)).toBeInTheDocument();
  });

  it('displays verified partner contribution history', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    deliveryApi.getPartnerContributions.mockResolvedValue({
      content: [
        {
          allocationId: 8,
          offerId: 4,
          needId: 3,
          dispatchId: 21,
          resourceName: 'Blankets',
          category: 'SHELTER',
          verifiedDeliveredQty: 30,
          unit: 'BOX',
          area: 'North Sector',
          deliveredAt: '2026-12-18T11:00:00',
          confirmedAt: '2026-12-18T12:00:00'
        }
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });

    renderApp(['/partner/contributions']);

    expect(await screen.findByRole('heading', { name: /my verified contributions/i })).toBeInTheDocument();
    expect(await screen.findByText('Blankets')).toBeInTheDocument();
    expect(screen.getByText(/30 box/i)).toBeInTheDocument();
  });
});
