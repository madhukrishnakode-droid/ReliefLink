import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as notificationApi from '../api/notificationApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/notificationApi');

function renderApp(initialEntries) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Final Integration Route Verification', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();
    notificationApi.getNotificationSummary.mockResolvedValue({
      unreadCount: 0,
      totalCount: 0,
      latestNotifications: []
    });
  });

  it('renders 404 NotFoundPage for unknown routes and offers dashboard link when signed in', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 4,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });

    renderApp(['/this-route-does-not-exist']);

    expect(await screen.findByText(/Page Not Found \(404\)/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Go to My Dashboard' })).toHaveAttribute(
      'href',
      '/partner/dashboard'
    );
  });

  it('redirects unauthenticated direct access to protected /notifications route to /login', async () => {
    renderApp(['/notifications']);

    await waitFor(() => {
      expect(screen.getByText(/Sign in to your coordination account/i)).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /Sign In/i })).toBeInTheDocument();
    });
  });
});
