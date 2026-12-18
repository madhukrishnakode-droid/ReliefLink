import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as healthApi from '../api/healthApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/healthApi');

function renderWithRouter(initialEntries = ['/']) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Authentication & Authorization Frontend', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    healthApi.fetchHealthStatus.mockResolvedValue({
      status: 'UP',
      application: 'ReliefLink',
      timestamp: '2026-12-18T09:00:00'
    });
  });

  it('validates registration form fields, supports Field Coordinator preferred area, and excludes admin role', async () => {
    renderWithRouter(['/register']);

    const roleSelect = screen.getByLabelText(/account type/i);
    expect(roleSelect).toHaveTextContent(/field coordinator/i);
    expect(roleSelect).toHaveTextContent(/partner organization/i);
    expect(roleSelect).toHaveTextContent(/volunteer/i);
    expect(roleSelect).not.toHaveTextContent(/admin/i);
    expect(screen.queryByLabelText(/preferred service area/i)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /create account/i }));
    expect(await screen.findByText(/full name is required/i)).toBeInTheDocument();
    expect(screen.getByText(/email address is required/i)).toBeInTheDocument();
    expect(screen.getByText(/password is required/i)).toBeInTheDocument();

    fireEvent.change(roleSelect, { target: { value: 'COORDINATOR' } });
    expect(screen.getByLabelText(/preferred service area/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));
    expect(
      await screen.findByText(/preferred service area is required for field coordinator registration/i)
    ).toBeInTheDocument();

    fireEvent.change(roleSelect, { target: { value: 'PARTNER' } });
    expect(screen.queryByLabelText(/preferred service area/i)).not.toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/full name/i), { target: { value: 'Partner Rep' } });
    fireEvent.change(screen.getByLabelText(/email address/i), { target: { value: 'bad-email' } });
    fireEvent.change(screen.getByLabelText(/^password$/i, { selector: 'input' }), { target: { value: '12345' } });
    fireEvent.change(screen.getByLabelText(/confirm password/i, { selector: 'input' }), { target: { value: '99999' } });
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    expect(await screen.findByText(/valid email address/i)).toBeInTheDocument();
    expect(screen.getByText(/at least 8 characters/i)).toBeInTheDocument();
    expect(screen.getByText(/passwords do not match/i)).toBeInTheDocument();
    expect(authApi.registerUser).not.toHaveBeenCalled();
  });

  it('submits Field Coordinator registration with preferred service area cleanly', async () => {
    authApi.registerUser.mockResolvedValue({
      id: 12,
      name: 'Maya Field',
      email: 'maya.coord@example.org',
      role: 'COORDINATOR',
      approvalStatus: 'PENDING',
      preferredServiceArea: 'Harbor Ward'
    });

    renderWithRouter(['/register']);

    fireEvent.change(screen.getByLabelText(/full name/i), { target: { value: 'Maya Field' } });
    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'maya.coord@example.org' }
    });
    fireEvent.change(screen.getByLabelText(/account type/i), { target: { value: 'COORDINATOR' } });
    fireEvent.change(screen.getByLabelText(/preferred service area/i), {
      target: { value: 'Harbor Ward' }
    });
    fireEvent.change(screen.getByLabelText(/^password$/i, { selector: 'input' }), {
      target: { value: 'StrongPass123!' }
    });
    fireEvent.change(screen.getByLabelText(/confirm password/i, { selector: 'input' }), {
      target: { value: 'StrongPass123!' }
    });
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    await waitFor(() => {
      expect(authApi.registerUser).toHaveBeenCalledWith({
        name: 'Maya Field',
        email: 'maya.coord@example.org',
        password: 'StrongPass123!',
        role: 'COORDINATOR',
        preferredServiceArea: 'Harbor Ward'
      });
    });

    expect(await screen.findByText(/sign in to your coordination account/i)).toBeInTheDocument();
    expect(screen.getByText(/pending administrator approval/i)).toBeInTheDocument();
  });

  it('submits registration successfully and redirects to login', async () => {
    authApi.registerUser.mockResolvedValue({
      id: 1,
      name: 'Partner Rep',
      email: 'partner@example.org',
      role: 'PARTNER'
    });

    renderWithRouter(['/register']);

    fireEvent.change(screen.getByLabelText(/full name/i), { target: { value: 'Partner Rep' } });
    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'partner@example.org' }
    });
    fireEvent.change(screen.getByLabelText(/^password$/i, { selector: 'input' }), { target: { value: 'StrongPass123!' } });
    fireEvent.change(screen.getByLabelText(/confirm password/i, { selector: 'input' }), {
      target: { value: 'StrongPass123!' }
    });
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    await waitFor(() => {
      expect(authApi.registerUser).toHaveBeenCalledWith({
        name: 'Partner Rep',
        email: 'partner@example.org',
        password: 'StrongPass123!',
        role: 'PARTNER'
      });
    });

    expect(await screen.findByText(/sign in to your coordination account/i)).toBeInTheDocument();
    expect(screen.getByText(/registration successful/i)).toBeInTheDocument();
  });

  it('logs in and redirects based on role (COORDINATOR, PARTNER, VOLUNTEER)', async () => {
    for (const [role, email, expectedLabel] of [
      ['COORDINATOR', 'coord@relieflink.org', 'Field Coordinator'],
      ['PARTNER', 'partner@relieflink.org', 'Partner Organization'],
      ['VOLUNTEER', 'volunteer@relieflink.org', 'Volunteer']
    ]) {
      localStorage.clear();
      authApi.loginUser.mockResolvedValue({
        token: `jwt-${role}`,
        tokenType: 'Bearer',
        expiresIn: 3600,
        userId: 10,
        name: `${role} User`,
        email,
        role
      });
      authApi.getCurrentUser.mockResolvedValue({
        id: 10,
        name: `${role} User`,
        email,
        role
      });

      const { unmount } = renderWithRouter(['/login']);

      fireEvent.change(screen.getByLabelText(/email address/i), { target: { value: email } });
      fireEvent.change(screen.getByLabelText(/^password$/i, { selector: 'input' }), { target: { value: 'StrongPass123!' } });
      fireEvent.click(screen.getByRole('button', { name: /sign in/i }));

      expect(await screen.findByText(/welcome to relieflink/i)).toBeInTheDocument();
      expect(screen.getAllByText(expectedLabel).length).toBeGreaterThan(0);
      expect(localStorage.getItem(TOKEN_STORAGE_KEY)).toBe(`jwt-${role}`);
      unmount();
    }
  });

  it('redirects unauthenticated users away from protected routes to login', async () => {
    renderWithRouter(['/coordinator/dashboard']);
    expect(await screen.findByText(/sign in to your coordination account/i)).toBeInTheDocument();
  });

  it('restores authentication on page reload using GET /api/auth/me', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'valid-jwt-token');
    authApi.getCurrentUser.mockResolvedValue({
      id: 2,
      name: 'Restored Partner',
      email: 'restored@relieflink.org',
      role: 'PARTNER'
    });

    renderWithRouter(['/partner/dashboard']);

    expect(await screen.findByText(/welcome to relieflink/i)).toBeInTheDocument();
    expect(screen.getAllByText(/restored partner/i).length).toBeGreaterThan(0);
    expect(authApi.getCurrentUser).toHaveBeenCalledTimes(1);
  });

  it('clears invalid stored token and redirects to login when /api/auth/me fails', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'expired-or-invalid-token');
    authApi.getCurrentUser.mockRejectedValue(new Error('401 Unauthorized'));

    renderWithRouter(['/volunteer/dashboard']);

    expect(await screen.findByText(/sign in to your coordination account/i)).toBeInTheDocument();
    expect(localStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
  });

  it('redirects authenticated user to Unauthorized when accessing another role route', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'volunteer-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 3,
      name: 'Volunteer User',
      email: 'vol@relieflink.org',
      role: 'VOLUNTEER'
    });

    renderWithRouter(['/coordinator/dashboard']);

    expect(await screen.findByText(/access denied \(403\)/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /return to my dashboard/i })).toHaveAttribute(
      'href',
      '/volunteer/dashboard'
    );
  });

  it('logs out cleanly by removing token, clearing user state, and redirecting to login', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 4,
      name: 'Partner Logout Test',
      email: 'logout@relieflink.org',
      role: 'PARTNER'
    });

    renderWithRouter(['/partner/dashboard']);
    expect(await screen.findByText(/welcome to relieflink/i)).toBeInTheDocument();

    const logoutButtons = screen.getAllByRole('button', { name: /^logout$/i });
    fireEvent.click(logoutButtons[0]);

    expect(await screen.findByText(/sign in to your coordination account/i)).toBeInTheDocument();
    expect(localStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
  });
});
