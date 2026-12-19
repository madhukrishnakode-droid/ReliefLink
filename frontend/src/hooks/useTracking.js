import { useContext } from 'react';
import { TrackingContext } from '../context/TrackingContext';

const FALLBACK_TRACKING = {
  activeSessions: [],
  watcherActive: false,
  permissionState: 'prompt',
  geolocationError: '',
  poorAccuracyWarning: '',
  latestPosition: null,
  online: true,
  pendingQueueCount: 0,
  refreshSessions: async () => [],
  activateTrackingForTask: async () => null,
  stopTrackingForTask: () => {},
  pauseTaskTracking: async () => null,
  resumeTaskTracking: async () => null,
  retryLocationPermission: () => {},
  sendHeartbeat: async () => {}
};

export function useTracking() {
  return useContext(TrackingContext) || FALLBACK_TRACKING;
}
