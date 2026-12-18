import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as offerApi from '../api/offerApi';
import * as partnerApi from '../api/partnerApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/partnerApi');
vi.mock('../api/offerApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Resource Offer Management Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('blocks offer publication when partner organization is PENDING', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    partnerApi.getMyOrganization.mockResolvedValue({
      id: 10,
      name: 'Pending Org',
      verificationStatus: 'PENDING'
    });

    renderApp(['/partner/offers/create']);

    expect(await screen.findByText(/organization verification required/i)).toBeInTheDocument();
    expect(screen.getByText(/currently has status pending/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /go to my organization/i })).toHaveAttribute(
      'href',
      '/partner/organization'
    );
  });

  it('validates and publishes resource offer for VERIFIED partner', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    partnerApi.getMyOrganization.mockResolvedValue({
      id: 10,
      name: 'Verified Org',
      verificationStatus: 'VERIFIED'
    });

    const createdOffer = {
      id: 55,
      resourceName: 'Bottled Water',
      category: 'WATER',
      quantity: 120,
      reservedQuantity: 0,
      deliveredQuantity: 0,
      remainingQuantity: 120,
      unit: 'LITRE',
      area: 'Harbor Depot',
      description: 'Sealed water bottles',
      availableFrom: '2026-12-18T10:00:00',
      availableUntil: '2027-01-20T10:00:00',
      status: 'AVAILABLE',
      createdAt: '2026-12-18T10:00:00',
      updatedAt: '2026-12-18T10:00:00',
      auditHistory: []
    };
    offerApi.createOffer.mockResolvedValue(createdOffer);
    offerApi.getMyOfferById.mockResolvedValue(createdOffer);

    renderApp(['/partner/offers/create']);
    expect(await screen.findByLabelText(/resource name/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /publish resource offer/i }));
    expect(await screen.findByText(/resource name is required/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/resource name/i), {
      target: { value: 'Bottled Water' }
    });
    fireEvent.change(screen.getByLabelText(/resource category/i), { target: { value: 'WATER' } });
    fireEvent.change(screen.getByLabelText(/offered quantity/i), { target: { value: '120' } });
    fireEvent.change(screen.getByLabelText(/measurement unit/i), { target: { value: 'LITRE' } });
    fireEvent.change(screen.getByLabelText(/available from/i), {
      target: { value: '2026-12-18T10:00' }
    });
    fireEvent.change(screen.getByLabelText(/available until/i), {
      target: { value: '2027-01-20T10:00' }
    });
    fireEvent.change(screen.getByLabelText(/approximate pickup \/ service area/i), {
      target: { value: 'Harbor Depot' }
    });
    fireEvent.change(screen.getByLabelText(/description/i), {
      target: { value: 'Sealed water bottles' }
    });
    fireEvent.click(screen.getByRole('button', { name: /publish resource offer/i }));

    await waitFor(() => {
      expect(offerApi.createOffer).toHaveBeenCalledWith({
        resourceName: 'Bottled Water',
        category: 'WATER',
        quantity: 120,
        unit: 'LITRE',
        area: 'Harbor Depot',
        description: 'Sealed water bottles',
        availableFrom: '2026-12-18T10:00:00',
        availableUntil: '2027-01-20T10:00:00'
      });
    });

    expect(await screen.findByText('Bottled Water')).toBeInTheDocument();
    expect(screen.getByTestId('offer-status-badge')).toHaveTextContent('AVAILABLE');
  });

  it('supports partner offer details withdrawal and edit commitment locking', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });

    const committedOffer = {
      id: 66,
      resourceName: 'Food Packs',
      category: 'FOOD',
      quantity: 30,
      reservedQuantity: 10,
      deliveredQuantity: 5,
      remainingQuantity: 15,
      unit: 'PACKET',
      area: 'North Hub',
      availableFrom: '2026-12-18T10:00:00',
      availableUntil: '2027-01-20T10:00:00',
      status: 'AVAILABLE',
      createdAt: '2026-12-18T10:00:00',
      updatedAt: '2026-12-18T10:00:00',
      auditHistory: []
    };
    offerApi.getMyOfferById.mockResolvedValue(committedOffer);
    offerApi.withdrawOffer.mockResolvedValue({
      ...committedOffer,
      status: 'WITHDRAWN',
      withdrawalReason: 'Repurposed locally'
    });

    const { unmount } = renderApp(['/partner/offers/66/edit']);
    expect(await screen.findByText(/edit offer #66/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/resource category/i)).toBeDisabled();
    expect(screen.getByLabelText(/measurement unit/i)).toBeDisabled();
    expect(screen.getByLabelText(/approximate pickup \/ service area/i)).toBeDisabled();
    unmount();

    renderApp(['/partner/offers/66']);
    expect(await screen.findByText('Food Packs')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /withdraw resource offer/i }));
    fireEvent.click(await screen.findByRole('button', { name: /confirm withdraw/i }));
    expect(await screen.findByText(/withdrawal reason is required/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/withdrawal reason/i), {
      target: { value: 'Repurposed locally' }
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm withdraw/i }));

    await waitFor(() => {
      expect(offerApi.withdrawOffer).toHaveBeenCalledWith('66', 'Repurposed locally');
    });
    expect(await screen.findByTestId('offer-status-badge')).toHaveTextContent('WITHDRAWN');
  });

  it('displays coordinator resource offers with UPCOMING badge and read-only details', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 99,
      name: 'Coord User',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    const upcomingOffer = {
      id: 77,
      partnerId: 10,
      partnerName: 'Verified Relief Org',
      partnerVerificationStatus: 'VERIFIED',
      partnerContactPerson: 'Asha',
      partnerContactNumber: '9876543210',
      resourceName: 'Medical Kits',
      category: 'MEDICAL_SUPPLIES',
      quantity: 40,
      reservedQuantity: 0,
      deliveredQuantity: 0,
      remainingQuantity: 40,
      unit: 'KIT',
      area: 'Central Depot',
      availableFrom: '2027-01-10T10:00:00',
      availableUntil: '2027-02-10T10:00:00',
      status: 'AVAILABLE',
      createdAt: '2026-12-18T10:00:00',
      updatedAt: '2026-12-18T10:00:00',
      auditHistory: []
    };

    offerApi.getCoordinatorOffers.mockResolvedValue({
      content: [upcomingOffer],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    offerApi.getCoordinatorOfferById.mockResolvedValue(upcomingOffer);

    const { unmount } = renderApp(['/coordinator/offers']);
    expect(await screen.findByText('Medical Kits')).toBeInTheDocument();
    expect(screen.getByText('Verified Relief Org')).toBeInTheDocument();
    expect(screen.getByTestId('offer-status-badge')).toHaveTextContent('UPCOMING');
    unmount();

    renderApp(['/coordinator/offers/77']);
    expect(await screen.findByText(/read-only coordination view/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /withdraw/i })).not.toBeInTheDocument();
  });

  it('enforces role-based protection for partner and coordinator offer routes', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 5,
      name: 'Volunteer',
      email: 'vol@relieflink.org',
      role: 'VOLUNTEER'
    });

    const { unmount } = renderApp(['/partner/offers']);
    expect(await screen.findByText(/access denied \(403\)/i)).toBeInTheDocument();
    unmount();

    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 99,
      name: 'Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR'
    });

    renderApp(['/partner/offers']);
    expect(await screen.findByText(/access denied \(403\)/i)).toBeInTheDocument();
  });
});
