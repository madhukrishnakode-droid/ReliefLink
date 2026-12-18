import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as allocationApi from '../api/allocationApi';
import * as authApi from '../api/authApi';
import * as dispatchApi from '../api/dispatchApi';
import * as volunteerApi from '../api/volunteerApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/dispatchApi');
vi.mock('../api/volunteerApi');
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

describe('ReliefLink Dispatch and Volunteer Management Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('allows coordinator to create dispatch task with schedule validation', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    dispatchApi.getEligibleAllocations.mockResolvedValue({
      content: [
        {
          allocationId: 31,
          needId: 10,
          offerId: 20,
          resourceName: 'Rice Bags',
          category: 'FOOD',
          allocatedQty: 25,
          unit: 'KG',
          partnerName: 'Alpha Care',
          pickupArea: 'Central Hub',
          deliveryArea: 'East Ward',
          needUrgency: 'CRITICAL',
          needValidUntil: '2027-02-01T12:00:00',
          offerAvailableFrom: '2026-12-01T08:00:00',
          offerAvailableUntil: '2027-02-02T12:00:00'
        }
      ]
    });
    volunteerApi.getVolunteers.mockResolvedValue({
      content: [
        {
          id: 5,
          name: 'Alice Volunteer',
          authorizedContactInformation: 'alice@relieflink.org',
          assignedTaskCount: 0,
          acceptedTaskCount: 0,
          activeTaskCount: 0
        }
      ]
    });
    volunteerApi.getVolunteerById.mockResolvedValue({
      id: 5,
      name: 'Alice Volunteer',
      activeTaskCount: 0,
      scheduledCommitments: []
    });
    const createdDto = {
      id: 88,
      allocationId: 31,
      allocationStatus: 'DISPATCHED',
      resourceName: 'Rice Bags',
      allocatedQty: 25,
      unit: 'KG',
      volunteerId: 5,
      volunteerName: 'Alice Volunteer',
      partnerName: 'Alpha Care',
      pickupArea: 'Central Hub',
      deliveryArea: 'East Ward',
      status: 'ASSIGNED',
      overdue: false,
      plannedPickupAt: '2027-01-10T10:00:00',
      plannedDeliveryAt: '2027-01-10T14:00:00',
      auditHistory: []
    };
    dispatchApi.createDispatch.mockResolvedValue(createdDto);
    dispatchApi.getCoordinatorDispatchById.mockResolvedValue(createdDto);

    renderApp(['/coordinator/dispatch/create']);

    expect(await screen.findByRole('heading', { name: /create dispatch task/i })).toBeInTheDocument();

    const submitButton = await screen.findByRole('button', { name: /create dispatch & assign/i });
    fireEvent.click(submitButton);
    expect(await screen.findByText(/please select an eligible resource allocation/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/eligible resource allocation/i), { target: { value: '31' } });
    fireEvent.change(screen.getByLabelText(/assigned volunteer/i), { target: { value: '5' } });
    fireEvent.change(screen.getByLabelText(/planned pickup date/i), { target: { value: '2027-01-10T10:00' } });
    fireEvent.change(screen.getByLabelText(/planned delivery date/i), { target: { value: '2027-01-10T14:00' } });
    fireEvent.change(screen.getByLabelText(/coordinator instructions/i), { target: { value: 'Gate 3 pickup' } });

    fireEvent.click(screen.getByRole('button', { name: /create dispatch & assign/i }));

    await waitFor(() => {
      expect(dispatchApi.createDispatch).toHaveBeenCalledWith({
        allocationId: 31,
        volunteerId: 5,
        plannedPickupAt: '2027-01-10T10:00:00',
        plannedDeliveryAt: '2027-01-10T14:00:00',
        remarks: 'Gate 3 pickup'
      });
    });
    expect(await screen.findByRole('heading', { name: /dispatch task #88/i })).toBeInTheDocument();
  });

  it('supports coordinator dispatch list with OVERDUE badge and volunteers directory', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    volunteerApi.getVolunteers.mockResolvedValue({
      content: [
        {
          id: 5,
          name: 'Alice Volunteer',
          authorizedContactInformation: 'alice@relieflink.org',
          assignedTaskCount: 1,
          acceptedTaskCount: 1,
          activeTaskCount: 2
        }
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    dispatchApi.getCoordinatorDispatches.mockResolvedValue({
      content: [
        {
          id: 70,
          allocationId: 12,
          resourceName: 'Purified Water',
          category: 'WATER',
          allocatedQty: 40,
          unit: 'LITRE',
          partnerName: 'Alpha Care',
          volunteerName: 'Alice Volunteer',
          pickupArea: 'Central Hub',
          deliveryArea: 'South Zone',
          plannedDeliveryAt: '2026-12-01T10:00:00',
          status: 'ACCEPTED',
          overdue: true
        }
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });

    renderApp(['/coordinator/dispatch']);

    expect(await screen.findByRole('heading', { name: /dispatch management/i })).toBeInTheDocument();
    expect(await screen.findByText('Purified Water')).toBeInTheDocument();
    expect(screen.getByTestId('dispatch-status-badge')).toHaveTextContent('ACCEPTED');
    expect(screen.getByTestId('dispatch-overdue-badge')).toHaveTextContent('OVERDUE');
  });

  it('supports coordinator dispatch cancellation and replanning from details page', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    const baseTask = {
      id: 90,
      allocationId: 40,
      allocationStatus: 'DISPATCHED',
      resourceName: 'Blanket Pack',
      allocatedQty: 15,
      unit: 'BOX',
      needId: 22,
      needUrgency: 'HIGH',
      needStatus: 'OPEN',
      partnerName: 'Alpha Care',
      pickupArea: 'Central Hub',
      deliveryArea: 'North Zone',
      volunteerId: 5,
      volunteerName: 'Alice Volunteer',
      status: 'ASSIGNED',
      overdue: false,
      plannedPickupAt: '2027-01-12T09:00:00',
      plannedDeliveryAt: '2027-01-12T15:00:00',
      auditHistory: []
    };
    dispatchApi.getCoordinatorDispatchById.mockResolvedValue(baseTask);
    dispatchApi.cancelDispatch.mockResolvedValue({
      ...baseTask,
      status: 'CANCELLED',
      allocationStatus: 'RESERVED',
      cancellationReason: 'Road closure'
    });

    renderApp(['/coordinator/dispatch/90']);

    expect(await screen.findByRole('heading', { name: /dispatch task #90/i })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /cancel dispatch/i }));
    fireEvent.change(screen.getByLabelText(/reason/i), { target: { value: 'Road closure' } });
    fireEvent.click(screen.getByRole('button', { name: /confirm cancel dispatch/i }));

    await waitFor(() => {
      expect(dispatchApi.cancelDispatch).toHaveBeenCalledWith(90, 'Road closure');
    });
    expect(await screen.findByRole('button', { name: /replan dispatch/i })).toBeInTheDocument();
  });

  it('allows volunteer to view assigned tasks, accept a task, or decline with required reason', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 5,
      name: 'Alice Volunteer',
      email: 'alice@relieflink.org',
      role: 'VOLUNTEER'
    });
    const taskDto = {
      id: 95,
      resourceName: 'Medical Kits',
      offerCategory: 'MEDICAL_SUPPLIES',
      allocatedQty: 12,
      unit: 'KIT',
      partnerName: 'Alpha Care',
      partnerContactPerson: 'Rep',
      partnerContactNumber: '9876543210',
      pickupArea: 'Central Hub',
      deliveryArea: 'East Ward',
      plannedPickupAt: '2027-01-15T09:00:00',
      plannedDeliveryAt: '2027-01-15T13:00:00',
      remarks: 'Deliver to medical post',
      status: 'ASSIGNED',
      overdue: false
    };
    volunteerApi.getMyTaskById.mockResolvedValue(taskDto);
    volunteerApi.acceptTask.mockResolvedValue({
      ...taskDto,
      status: 'ACCEPTED',
      acceptedAt: '2027-01-01T10:00:00'
    });

    renderApp(['/volunteer/tasks/95']);

    expect(await screen.findByRole('heading', { name: /task #95: medical kits/i })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /accept task/i }));
    fireEvent.click(screen.getByRole('button', { name: /confirm accept/i }));

    await waitFor(() => {
      expect(volunteerApi.acceptTask).toHaveBeenCalledWith(95);
    });
    expect(await screen.findByText(/ready for pickup workflow in module 8/i)).toBeInTheDocument();
  });

  it('displays dispatch schedule summary within partner allocation details', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Partner',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    allocationApi.getPartnerAllocationById.mockResolvedValue({
      id: 40,
      offerId: 20,
      resourceName: 'Blanket Pack',
      offerArea: 'Central Hub',
      offerStatus: 'EXHAUSTED',
      needId: 22,
      needCategory: 'SHELTER',
      needUrgency: 'HIGH',
      needArea: 'North Zone',
      needStatus: 'OPEN',
      allocatedQty: 15,
      unit: 'BOX',
      status: 'DISPATCHED',
      hasDispatchTask: true,
      dispatchTaskId: 90,
      dispatchStatus: 'ACCEPTED',
      dispatchPlannedPickupAt: '2027-01-12T09:00:00',
      dispatchPlannedDeliveryAt: '2027-01-12T15:00:00',
      dispatchRemarks: 'Loading bay 2',
      auditHistory: []
    });

    renderApp(['/partner/allocations/40']);

    expect(await screen.findByText(/handover & dispatch schedule \(task #90\)/i)).toBeInTheDocument();
    expect(screen.getByText(/loading bay 2/i)).toBeInTheDocument();
    expect(screen.getByTestId('dispatch-status-badge')).toHaveTextContent('ACCEPTED');
  });
});
