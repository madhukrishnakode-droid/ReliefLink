import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as authApi from '../api/authApi';
import * as deliveryApi from '../api/deliveryApi';
import * as notificationApi from '../api/notificationApi';
import * as trackingApi from '../api/trackingApi';
import * as volunteerApi from '../api/volunteerApi';
import { AuthProvider } from '../context/AuthContext';
import AppRoutes from '../routes/AppRoutes';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

vi.mock('../api/authApi');
vi.mock('../api/deliveryApi');
vi.mock('../api/notificationApi');
vi.mock('../api/trackingApi');
vi.mock('../api/volunteerApi');
vi.mock('../hooks/useTrackingSocket', () => ({
  useTrackingSocket: () => ({ connected: true, socketError: '' })
}));
vi.mock('react-leaflet', () => ({
  MapContainer: ({ children }) => <div data-testid="leaflet-map-container">{children}</div>,
  TileLayer: () => null,
  Marker: ({ children }) => <div data-testid="leaflet-marker">{children}</div>,
  Popup: ({ children }) => <div>{children}</div>,
  Polyline: () => <div data-testid="leaflet-polyline" />,
  Circle: () => <div data-testid="leaflet-circle" />,
  useMap: () => ({
    zoomIn: vi.fn(),
    zoomOut: vi.fn(),
    setView: vi.fn(),
    fitBounds: vi.fn(),
    panTo: vi.fn(),
    getZoom: () => 13
  }),
  useMapEvents: () => null
}));

function renderApp(initialEntries = ['/tracking']) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('ReliefLink Real-Time GPS Delivery Tracking Frontend', () => {
  let watchPositionMock;
  let clearWatchMock;
  let getCurrentPositionMock;

  beforeEach(() => {
    vi.clearAllMocks();
    localStorage.clear();

    notificationApi.getUnreadCount.mockResolvedValue({ unreadCount: 0 });
    notificationApi.getNotifications.mockResolvedValue({ content: [], page: 0, totalPages: 0 });

    trackingApi.getVolunteerActiveTrackingSessions.mockResolvedValue([]);
    trackingApi.submitTrackingLocation.mockResolvedValue({
      dispatchTaskId: 501,
      trackingStatus: 'ACTIVE',
      signalFreshness: 'LIVE',
      latitude: 16.705,
      longitude: 74.243,
      accuracy: 10,
      totalDistanceMeters: 0,
      lastUpdatedAt: '2026-12-19T06:00:00'
    });
    trackingApi.pauseTracking.mockResolvedValue({
      dispatchTaskId: 501,
      trackingStatus: 'PAUSED',
      signalFreshness: 'PAUSED'
    });
    trackingApi.resumeTracking.mockResolvedValue({
      dispatchTaskId: 501,
      trackingStatus: 'WAITING_FOR_LOCATION',
      signalFreshness: 'WAITING_FOR_LOCATION'
    });
    trackingApi.reportTrackingPermissionUnavailable.mockResolvedValue({
      dispatchTaskId: 501,
      trackingStatus: 'WAITING_FOR_LOCATION',
      signalFreshness: 'WAITING_FOR_LOCATION'
    });
    trackingApi.getTrackingRouteHistory.mockResolvedValue([
      { latitude: 16.701, longitude: 74.241, accuracy: 12, recordedAt: '2026-12-19T05:59:00' },
      { latitude: 16.705, longitude: 74.243, accuracy: 10, recordedAt: '2026-12-19T06:00:00' }
    ]);

    watchPositionMock = vi.fn((onSuccess) => {
      onSuccess({
        coords: {
          latitude: 16.705,
          longitude: 74.243,
          accuracy: 10,
          speed: 3.5,
          heading: 90
        },
        timestamp: Date.now()
      });
      return 99;
    });
    clearWatchMock = vi.fn();
    getCurrentPositionMock = vi.fn();

    Object.defineProperty(global.navigator, 'geolocation', {
      configurable: true,
      value: {
        watchPosition: watchPositionMock,
        clearWatch: clearWatchMock,
        getCurrentPosition: getCurrentPositionMock
      }
    });
  });

  it('starts GPS watcher automatically on volunteer task accept, supports pause/resume, and stops on delivery', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'vol-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 40,
      name: 'Maya Volunteer',
      email: 'maya.vol@relieflink.org',
      role: 'VOLUNTEER'
    });

    const assignedTask = {
      id: 501,
      status: 'ASSIGNED',
      resourceName: 'Drinking Water',
      offerCategory: 'WATER',
      allocatedQty: 20,
      unit: 'LITRE',
      partnerName: 'Water Aid Org',
      pickupArea: 'Harbor Depot',
      deliveryArea: 'East Shelter',
      auditHistory: []
    };
    const acceptedTask = {
      ...assignedTask,
      status: 'ACCEPTED',
      acceptedAt: '2026-12-19T05:55:00'
    };
    const pickedUpTask = {
      ...acceptedTask,
      status: 'PICKED_UP',
      pickedUpAt: '2026-12-19T06:05:00'
    };
    const deliveredTask = {
      ...pickedUpTask,
      status: 'DELIVERED',
      deliveredAt: '2026-12-19T06:20:00',
      reportedDeliveredQty: 20
    };

    volunteerApi.getMyTaskById.mockResolvedValue(assignedTask);
    volunteerApi.acceptTask.mockResolvedValue(acceptedTask);
    trackingApi.getDeliveryTrackingDetails.mockResolvedValue({
      dispatchTaskId: 501,
      deliveryReference: 'DLV-00501',
      deliveryStatus: 'ACCEPTED',
      trackingStatus: 'WAITING_FOR_LOCATION',
      signalFreshness: 'WAITING_FOR_LOCATION',
      authorizedForPreciseTracking: true,
      canTransmit: true,
      updateIntervalSeconds: 5,
      stationaryHeartbeatSeconds: 15,
      minimumMovementMeters: 10
    });
    deliveryApi.confirmPickup.mockResolvedValue(pickedUpTask);
    deliveryApi.recordDelivery.mockResolvedValue(deliveredTask);

    renderApp(['/volunteer/tasks/501']);
    expect(await screen.findByText(/task #501: drinking water/i)).toBeInTheDocument();
    expect(watchPositionMock).not.toHaveBeenCalled();

    // Open accept modal -> verify consent text -> confirm
    fireEvent.click(screen.getByRole('button', { name: /accept task/i }));
    expect(
      await screen.findByText(/your location will be shared with authorized relieflink users/i)
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /confirm accept/i }));

    await waitFor(() => {
      expect(volunteerApi.acceptTask).toHaveBeenCalledWith(501);
      expect(watchPositionMock).toHaveBeenCalledTimes(1);
      expect(trackingApi.submitTrackingLocation).toHaveBeenCalled();
    });

    expect(await screen.findByTestId('volunteer-live-tracking-panel')).toBeInTheDocument();
    expect(
      screen.getByText(/keep relieflink open and location services enabled during your delivery/i)
    ).toBeInTheDocument();

    // Pause sharing
    fireEvent.click(screen.getByRole('button', { name: /pause location sharing/i }));
    await waitFor(() => {
      expect(trackingApi.pauseTracking).toHaveBeenCalledWith(501, expect.any(String));
    });
    expect(await screen.findByText(/location sharing paused/i)).toBeInTheDocument();

    // Resume sharing
    fireEvent.click(screen.getByRole('button', { name: /resume tracking/i }));
    await waitFor(() => {
      expect(trackingApi.resumeTracking).toHaveBeenCalledWith(501);
    });

    // Confirm pickup then confirm physical delivery -> clearWatch stops GPS immediately
    fireEvent.click(screen.getByRole('button', { name: /confirm pickup/i }));
    const confirmPickupButtons = await screen.findAllByRole('button', { name: /^confirm pickup$/i });
    fireEvent.click(confirmPickupButtons[confirmPickupButtons.length - 1]);
    await waitFor(() => {
      expect(deliveryApi.confirmPickup).toHaveBeenCalled();
    });

    fireEvent.click(await screen.findByRole('button', { name: /record delivery/i }));
    fireEvent.click(await screen.findByRole('button', { name: /confirm delivery/i }));

    await waitFor(() => {
      expect(deliveryApi.recordDelivery).toHaveBeenCalled();
      expect(clearWatchMock).toHaveBeenCalledWith(99);
    });
  });

  it('displays shared Delivery Tracking overview with privacy-safe non-authorized view and full authorized map', async () => {
    localStorage.setItem(TOKEN_STORAGE_KEY, 'partner-jwt');
    authApi.getCurrentUser.mockResolvedValue({
      id: 22,
      name: 'Partner Rep',
      email: 'partner@relieflink.org',
      role: 'PARTNER'
    });

    trackingApi.getTrackedDeliveries.mockResolvedValue({
      content: [
        {
          dispatchTaskId: 71,
          deliveryReference: 'DLV-00071',
          category: 'FOOD',
          deliveryArea: 'Coastal Zone',
          deliveryStatus: 'PICKED_UP',
          trackingStatus: 'ACTIVE',
          signalFreshness: 'LIVE',
          trackingAvailable: true,
          authorizedForPreciseTracking: true,
          inProgress: true,
          resourceName: 'Rice Packs',
          allocatedQty: 30,
          unit: 'KG',
          pickupArea: 'Partner Warehouse',
          lastUpdatedAt: '2026-12-19T06:00:00'
        },
        {
          dispatchTaskId: 72,
          deliveryReference: 'DLV-00072',
          category: 'MEDICAL_SUPPLIES',
          deliveryArea: 'North Zone',
          deliveryStatus: 'ACCEPTED',
          trackingStatus: 'ACTIVE',
          signalFreshness: 'LIVE',
          trackingAvailable: true,
          authorizedForPreciseTracking: false,
          inProgress: true,
          lastUpdatedAt: '2026-12-19T06:00:00'
        }
      ],
      page: 0,
      totalPages: 1,
      totalElements: 2,
      first: true,
      last: true
    });

    trackingApi.getDeliveryTrackingDetails.mockResolvedValue({
      dispatchTaskId: 72,
      deliveryReference: 'DLV-00072',
      deliveryStatus: 'ACCEPTED',
      trackingStatus: 'ACTIVE',
      signalFreshness: 'LIVE',
      authorizedForPreciseTracking: false,
      canTransmit: false,
      category: 'MEDICAL_SUPPLIES',
      deliveryArea: 'North Zone',
      inProgress: true,
      assignedAt: '2026-12-19T05:45:00',
      acceptedAt: '2026-12-19T05:50:00'
    });

    const { unmount } = renderApp(['/tracking']);
    expect(await screen.findByTestId('delivery-tracking-page')).toBeInTheDocument();
    expect(await screen.findByText('DLV-00071')).toBeInTheDocument();
    expect(screen.getByText('Overview Only')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /delivery tracking/i })).toHaveAttribute('href', '/tracking');
    unmount();

    // Navigating directly to unauthorized delivery shows privacy notice & timeline without map
    renderApp(['/tracking/72']);
    expect(await screen.findByTestId('delivery-tracking-details')).toBeInTheDocument();
    expect(await screen.findByText(/privacy-protected delivery overview/i)).toBeInTheDocument();
    expect(screen.queryByTestId('delivery-tracking-map')).not.toBeInTheDocument();
  });
});
