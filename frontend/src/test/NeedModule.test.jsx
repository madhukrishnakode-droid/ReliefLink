import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as needApi from '../api/needApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/needApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Community Needs Management Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('validates and creates a community need as coordinator', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coord User',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    const createdNeed = {
      id: 101,
      category: 'FOOD',
      quantity: 25,
      unit: 'KG',
      urgency: 'HIGH',
      area: 'East Ward',
      householdSizeBand: '3-5',
      description: 'Rice bags',
      validUntil: '2027-01-15T12:00:00',
      status: 'PENDING',
      allocatedQuantity: 0,
      remainingQuantity: 25,
      creatorName: 'Coord User',
      creatorEmail: 'coord@relieflink.org',
      createdAt: '2026-12-18T10:00:00',
      updatedAt: '2026-12-18T10:00:00',
      auditHistory: []
    };
    needApi.createNeed.mockResolvedValue(createdNeed);
    needApi.getNeedById.mockResolvedValue(createdNeed);

    renderApp(['/coordinator/needs/create']);

    expect(await screen.findByText(/register community need/i)).toBeInTheDocument();

    // Validation check: empty quantity, area, deadline
    fireEvent.click(screen.getByRole('button', { name: /create community need/i }));
    expect(await screen.findByText(/required quantity is required/i)).toBeInTheDocument();
    expect(screen.getByText(/approximate area is required/i)).toBeInTheDocument();
    expect(screen.getByText(/validity deadline is required/i)).toBeInTheDocument();

    // Fractional quantity rejected for KIT
    fireEvent.change(screen.getByLabelText(/measurement unit/i), { target: { value: 'KIT' } });
    fireEvent.change(screen.getByLabelText(/required quantity/i), { target: { value: '2.5' } });
    fireEvent.click(screen.getByRole('button', { name: /create community need/i }));
    expect(await screen.findByText(/fractional quantities are not allowed for unit kit/i)).toBeInTheDocument();

    // Valid submission
    fireEvent.change(screen.getByLabelText(/measurement unit/i), { target: { value: 'KG' } });
    fireEvent.change(screen.getByLabelText(/required quantity/i), { target: { value: '25' } });
    fireEvent.change(screen.getByLabelText(/urgency level/i), { target: { value: 'HIGH' } });
    fireEvent.change(screen.getByLabelText(/approximate community area/i), {
      target: { value: 'East Ward' }
    });
    fireEvent.change(screen.getByLabelText(/validity deadline/i), {
      target: { value: '2027-01-15T12:00' }
    });
    fireEvent.change(screen.getByLabelText(/description/i), { target: { value: 'Rice bags' } });
    fireEvent.click(screen.getByRole('button', { name: /create community need/i }));

    await waitFor(() => {
      expect(needApi.createNeed).toHaveBeenCalledWith({
        category: 'FOOD',
        quantity: 25,
        unit: 'KG',
        urgency: 'HIGH',
        area: 'East Ward',
        householdSizeBand: 'NOT_SPECIFIED',
        description: 'Rice bags',
        validUntil: '2027-01-15T12:00:00'
      });
    });

    expect(await screen.findByText(/need #101: food/i)).toBeInTheDocument();
    expect(screen.getByTestId('need-status-badge')).toHaveTextContent('PENDING');
  });

  it('retrieves, filters, paginates, and displays needs list with status and urgency badges', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coord User',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });
    needApi.getNeeds.mockResolvedValue({
      content: [
        {
          id: 5,
          category: 'WATER',
          quantity: 100,
          unit: 'LITRE',
          urgency: 'CRITICAL',
          area: 'South Camp',
          status: 'OPEN',
          validUntil: '2027-01-10T10:00:00',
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

    renderApp(['/coordinator/needs']);

    expect(await screen.findByText('South Camp')).toBeInTheDocument();
    expect(screen.getByTestId('need-urgency-badge')).toHaveTextContent('CRITICAL');
    expect(screen.getByTestId('need-status-badge')).toHaveTextContent('OPEN');

    fireEvent.change(screen.getByLabelText(/^category$/i), { target: { value: 'WATER' } });
    await waitFor(() => {
      expect(needApi.getNeeds).toHaveBeenCalledWith(expect.objectContaining({ category: 'WATER' }));
    });
  });

  it('verifies, rejects, and cancels needs through confirmation dialogs and locks verified fields on edit', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coord User',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    const pendingNeed = {
      id: 77,
      category: 'SHELTER',
      quantity: 10,
      unit: 'KIT',
      urgency: 'HIGH',
      area: 'North Valley',
      householdSizeBand: '6-10',
      description: 'Tents',
      validUntil: '2027-01-20T10:00:00',
      status: 'PENDING',
      allocatedQuantity: 0,
      remainingQuantity: 10,
      creatorName: 'Coord User',
      creatorEmail: 'coord@relieflink.org',
      createdAt: '2026-12-18T10:00:00',
      updatedAt: '2026-12-18T10:00:00',
      auditHistory: []
    };

    const verifiedNeed = { ...pendingNeed, status: 'OPEN', verificationRemarks: 'Verified' };
    const cancelledNeed = { ...verifiedNeed, status: 'CANCELLED', verificationRemarks: 'Supplied' };

    needApi.getNeedById.mockResolvedValue(pendingNeed);
    needApi.verifyNeed.mockResolvedValue(verifiedNeed);
    needApi.cancelNeed.mockResolvedValue(cancelledNeed);

    const { unmount } = renderApp(['/coordinator/needs/77']);

    expect(await screen.findByText(/need #77: shelter/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /verify need/i }));
    fireEvent.click(await screen.findByRole('button', { name: /confirm verify/i }));

    await waitFor(() => {
      expect(needApi.verifyNeed).toHaveBeenCalledWith('77', '');
    });
    expect(await screen.findByTestId('need-status-badge')).toHaveTextContent('OPEN');

    // Cancel requires reason
    fireEvent.click(screen.getByRole('button', { name: /cancel need/i }));
    fireEvent.click(await screen.findByRole('button', { name: /confirm cancel/i }));
    expect(await screen.findByText(/cancellation reason is required/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/cancellation reason/i), {
      target: { value: 'Supplied' }
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm cancel/i }));

    await waitFor(() => {
      expect(needApi.cancelNeed).toHaveBeenCalledWith('77', 'Supplied');
    });
    expect(await screen.findByTestId('need-status-badge')).toHaveTextContent('CANCELLED');
    unmount();

    // Edit page locks material fields when status is OPEN
    needApi.getNeedById.mockResolvedValue(verifiedNeed);
    renderApp(['/coordinator/needs/77/edit']);
    expect(await screen.findByText(/edit need #77/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/resource category/i)).toBeDisabled();
    expect(screen.getByLabelText(/required quantity/i)).toBeDisabled();
    expect(screen.getByLabelText(/urgency level/i)).not.toBeDisabled();
  });

  it('rejects need with required reason on details page', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Coord User',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    const pendingNeed = {
      id: 88,
      category: 'FOOD',
      quantity: 12,
      unit: 'KG',
      urgency: 'MEDIUM',
      area: 'Central Ward',
      householdSizeBand: '1-2',
      validUntil: '2027-01-20T10:00:00',
      status: 'PENDING',
      creatorName: 'Coord User',
      creatorEmail: 'coord@relieflink.org',
      createdAt: '2026-12-18T10:00:00',
      updatedAt: '2026-12-18T10:00:00',
      auditHistory: []
    };
    needApi.getNeedById.mockResolvedValue(pendingNeed);
    needApi.rejectNeed.mockResolvedValue({
      ...pendingNeed,
      status: 'REJECTED',
      verificationRemarks: 'Duplicate submission'
    });

    renderApp(['/coordinator/needs/88']);
    expect(await screen.findByText(/need #88: food/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /reject need/i }));
    fireEvent.click(await screen.findByRole('button', { name: /confirm reject/i }));
    expect(await screen.findByText(/rejection reason is required/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/rejection reason/i), {
      target: { value: 'Duplicate submission' }
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm reject/i }));

    await waitFor(() => {
      expect(needApi.rejectNeed).toHaveBeenCalledWith('88', 'Duplicate submission');
    });
    expect(await screen.findByTestId('need-status-badge')).toHaveTextContent('REJECTED');
  });

  it('denies partner and volunteer access to coordinator community needs routes', async () => {
    for (const role of ['PARTNER', 'VOLUNTEER']) {
      localStorage.setItem(TOKEN_STORAGE_KEY, `${role}-jwt`);
      authApi.getCurrentUser.mockResolvedValue({
        id: 2,
        name: `${role} User`,
        email: `${role.toLowerCase()}@relieflink.org`,
        role
      });

      const { unmount } = renderApp(['/coordinator/needs']);
      expect(await screen.findByText(/access denied \(403\)/i)).toBeInTheDocument();
      unmount();
    }
  });
});
