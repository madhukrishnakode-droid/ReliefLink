import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as adminApi from '../api/adminApi';
import * as authApi from '../api/authApi';
import * as partnerApi from '../api/partnerApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/adminApi');
vi.mock('../api/authApi');
vi.mock('../api/partnerApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Partner Organization Management Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
  });

  it('shows registration prompt when partner has no organization (404)', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    partnerApi.getMyOrganization.mockRejectedValue({ response: { status: 404 } });

    renderApp(['/partner/organization']);

    expect(await screen.findByText(/organization registration required/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /register organization/i })).toHaveAttribute(
      'href',
      '/partner/organization/register'
    );
  });

  it('validates and registers partner organization then displays PENDING profile', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    const certFile = new File(['%PDF-1.4\n%EOF'], 'hope-ngo-cert.pdf', {
      type: 'application/pdf'
    });
    const createdOrg = {
      id: 11,
      name: 'Hope Relief NGO',
      type: 'NGO',
      contactPerson: 'Asha Rao',
      contactNumber: '+91 9876543210',
      serviceArea: 'Coastal Zone',
      certificateNumber: 'NGO-2026-101',
      certificateFileName: 'hope-ngo-cert.pdf',
      hasCertificate: true,
      verificationStatus: 'PENDING',
      createdAt: '2026-12-18T09:30:00'
    };
    partnerApi.registerOrganization.mockResolvedValue(createdOrg);
    partnerApi.getMyOrganization.mockResolvedValue(createdOrg);

    renderApp(['/partner/organization/register']);

    expect(await screen.findByText(/register partner organization/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /register organization/i }));
    expect(await screen.findByText(/organization name is required/i)).toBeInTheDocument();
    expect(screen.getByText(/ngo registration \/ certificate number is required/i)).toBeInTheDocument();
    expect(screen.getByText(/issued ngo certificate file .* is required/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/organization name/i), {
      target: { value: 'Hope Relief NGO' }
    });
    fireEvent.change(screen.getByLabelText(/contact person/i), {
      target: { value: 'Asha Rao' }
    });
    fireEvent.change(screen.getByLabelText(/contact number/i), {
      target: { value: '+91 9876543210' }
    });
    fireEvent.change(screen.getByLabelText(/service area/i), {
      target: { value: 'Coastal Zone' }
    });
    fireEvent.change(screen.getByLabelText(/ngo certificate number/i), {
      target: { value: 'NGO-2026-101' }
    });
    fireEvent.change(screen.getByLabelText(/issued ngo certificate/i), {
      target: { files: [certFile] }
    });
    fireEvent.click(screen.getByRole('button', { name: /register organization/i }));

    await waitFor(() => {
      expect(partnerApi.registerOrganization).toHaveBeenCalledWith(
        {
          name: 'Hope Relief NGO',
          type: 'NGO',
          contactPerson: 'Asha Rao',
          contactNumber: '+91 9876543210',
          serviceArea: 'Coastal Zone',
          certificateNumber: 'NGO-2026-101'
        },
        certFile
      );
    });

    expect(await screen.findByText(/awaiting administrator review/i)).toBeInTheDocument();
    expect(screen.getByTestId('verification-status-badge')).toHaveTextContent('PENDING');
    expect(screen.getByText('NGO-2026-101')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /view certificate/i })).toBeInTheDocument();
  });

  it('displays REJECTED organization reason, allows edit, and resubmits to PENDING', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    partnerApi.getMyOrganization.mockResolvedValue({
      id: 12,
      name: 'Metro Aid',
      type: 'Healthcare Organization',
      contactPerson: 'Dr. Nair',
      contactNumber: '9876543210',
      serviceArea: 'Ward 9',
      verificationStatus: 'REJECTED',
      verificationRemarks: 'Specify exact ward boundaries'
    });
    partnerApi.updateMyOrganization.mockResolvedValue({
      id: 12,
      name: 'Metro Aid',
      type: 'Healthcare Organization',
      contactPerson: 'Dr. Nair',
      contactNumber: '9876543210',
      serviceArea: 'Ward 9 East',
      verificationStatus: 'REJECTED',
      verificationRemarks: 'Specify exact ward boundaries'
    });
    partnerApi.resubmitOrganization.mockResolvedValue({
      id: 12,
      name: 'Metro Aid',
      type: 'Healthcare Organization',
      contactPerson: 'Dr. Nair',
      contactNumber: '9876543210',
      serviceArea: 'Ward 9 East',
      verificationStatus: 'PENDING',
      verificationRemarks: null
    });

    renderApp(['/partner/organization']);

    expect(await screen.findByText(/specify exact ward boundaries/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /edit organization/i }));
    fireEvent.change(screen.getByLabelText(/service area/i), {
      target: { value: 'Ward 9 East' }
    });
    fireEvent.click(screen.getByRole('button', { name: /save changes/i }));

    expect(await screen.findByText(/ward 9 east/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /resubmit for verification/i }));

    expect(await screen.findByText(/status has returned to pending/i)).toBeInTheDocument();
    expect(screen.getByTestId('verification-status-badge')).toHaveTextContent('PENDING');
  });

  it('displays VERIFIED organization with locked identity fields when editing contact details', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });
    partnerApi.getMyOrganization.mockResolvedValue({
      id: 15,
      name: 'Verified Relief',
      type: 'NGO',
      contactPerson: 'Maya',
      contactNumber: '9876543210',
      serviceArea: 'Central District',
      verificationStatus: 'VERIFIED',
      verifiedAt: '2026-12-18T09:35:00'
    });

    renderApp(['/partner/organization']);

    expect(await screen.findByText(/eligible to publish resource offers/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /edit contact details/i }));

    expect(screen.getByLabelText(/organization name/i)).toBeDisabled();
    expect(screen.getByLabelText(/organization type/i)).toBeDisabled();
    expect(screen.getByLabelText(/service area/i)).toBeDisabled();
    expect(screen.getByLabelText(/contact person/i)).not.toBeDisabled();
  });

  it('allows admin to list, approve, and reject partner organizations while coordinator is read-only verified', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'admin-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 99,
      name: 'Platform Admin',
      email: 'admin@relieflink.org',
      role: 'ADMIN'
    });

    const pendingOrg = {
      id: 21,
      name: 'Sunrise Aid',
      type: 'NGO',
      contactPerson: 'Kiran',
      contactNumber: '9876543210',
      serviceArea: 'North Zone',
      verificationStatus: 'PENDING',
      createdAt: '2026-12-18T09:20:00'
    };

    adminApi.getAdminOrganizations.mockResolvedValue({
      content: [pendingOrg],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    adminApi.approveAdminOrganization.mockResolvedValue({
      ...pendingOrg,
      verificationStatus: 'VERIFIED'
    });

    const { unmount } = renderApp(['/admin/organizations']);

    expect(await screen.findByText('Sunrise Aid')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^approve$/i }));
    fireEvent.click(await screen.findByRole('button', { name: /confirm approval/i }));

    await waitFor(() => {
      expect(adminApi.approveAdminOrganization).toHaveBeenCalledWith(21, '');
    });
    expect(await screen.findByText(/verified successfully/i)).toBeInTheDocument();
    unmount();

    // Coordinator sees verified partner organizations read-only with no approve/reject actions
    localStorage.setItem(TOKEN_STORAGE_KEY, 'coord-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 50,
      name: 'Field Coordinator',
      email: 'coord@relieflink.org',
      role: 'COORDINATOR',
      assignedAreas: ['North Zone']
    });
    partnerApi.getOrganizations.mockResolvedValue({
      content: [{ ...pendingOrg, verificationStatus: 'VERIFIED' }],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true
    });
    renderApp(['/coordinator/partners']);
    expect(await screen.findByText('Verified Partner Organizations')).toBeInTheDocument();
    expect(await screen.findByText('Sunrise Aid')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /approve/i })).not.toBeInTheDocument();
  });

  it('allows admin review page rejection with required reason', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'admin-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 99,
      name: 'Platform Admin',
      email: 'admin@relieflink.org',
      role: 'ADMIN'
    });

    const pendingDetails = {
      id: 30,
      name: 'Harbor Care',
      type: 'Community Organization',
      contactPerson: 'Neha',
      contactNumber: '9876543210',
      serviceArea: 'Harbor Ward',
      certificateNumber: 'NGO-HW-44',
      certificateFileName: 'harbor-cert.pdf',
      hasCertificate: true,
      accountOwnerName: 'Neha',
      accountOwnerEmail: 'neha@relieflink.org',
      verificationStatus: 'PENDING',
      createdAt: '2026-12-18T09:20:00',
      updatedAt: '2026-12-18T09:20:00',
      verificationHistory: []
    };
    adminApi.getAdminOrganizationById.mockResolvedValue(pendingDetails);
    adminApi.rejectAdminOrganization.mockResolvedValue({
      ...pendingDetails,
      verificationStatus: 'REJECTED',
      verificationRemarks: 'Invalid phone line'
    });

    renderApp(['/admin/organizations/30']);

    expect(await screen.findByText('Harbor Care')).toBeInTheDocument();
    expect(screen.getByText('NGO-HW-44')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /view issued certificate/i })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /reject application/i }));
    expect(await screen.findByText(/rejection reason is required/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/rejection reason/i), {
      target: { value: 'Invalid phone line' }
    });
    fireEvent.click(screen.getByRole('button', { name: /reject application/i }));
    fireEvent.click(await screen.findByRole('button', { name: /reject organization/i }));

    await waitFor(() => {
      expect(adminApi.rejectAdminOrganization).toHaveBeenCalledWith('30', 'Invalid phone line');
    });
    expect(await screen.findByText(/organization rejected with feedback recorded/i)).toBeInTheDocument();
  });

  it('enforces role-based route protection for volunteer and partner routes', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 5,
      name: 'Volunteer User',
      email: 'vol@relieflink.org',
      role: 'VOLUNTEER'
    });

    renderApp(['/partner/organization']);
    expect(await screen.findByText(/access denied \(403\)/i)).toBeInTheDocument();
  });
});
