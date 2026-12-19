import { createContext, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  getDeliveryTrackingDetails,
  getVolunteerActiveTrackingSessions,
  pauseTracking,
  reportTrackingPermissionUnavailable,
  resumeTracking,
  sendTrackingHeartbeat,
  submitTrackingLocation
} from '../api/trackingApi';
import { useAuth } from '../hooks/useAuth';
import { ROLES } from '../utils/constants';

export const TrackingContext = createContext(null);

const MAX_PENDING_QUEUE = 25;
const DEFAULT_UPDATE_INTERVAL_MS = 5000;
const DEFAULT_HEARTBEAT_MS = 15000;
const DEFAULT_MIN_MOVEMENT_M = 10;

function haversineDistanceMeters(lat1, lon1, lat2, lon2) {
  const toRad = (deg) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  return 6371000 * (2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)));
}

function isSecureBrowserContext() {
  if (typeof window === 'undefined') {
    return true;
  }
  const host = window.location?.hostname || '';
  return (
    window.isSecureContext !== false ||
    host === 'localhost' ||
    host === '127.0.0.1' ||
    host === '[::1]'
  );
}

function buildClientEventId(taskId, seq) {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `${taskId}-${seq}-${crypto.randomUUID()}`;
  }
  return `${taskId}-${seq}-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export function TrackingProvider({ children }) {
  const { isAuthenticated, role } = useAuth();
  const isVolunteer = isAuthenticated && role === ROLES.VOLUNTEER;

  const [activeSessions, setActiveSessions] = useState([]);
  const [watcherActive, setWatcherActive] = useState(false);
  const [permissionState, setPermissionState] = useState(() => {
    if (!isSecureBrowserContext()) return 'insecure';
    if (typeof navigator === 'undefined' || !navigator.geolocation) return 'unsupported';
    return 'prompt';
  });
  const [geolocationError, setGeolocationError] = useState('');
  const [poorAccuracyWarning, setPoorAccuracyWarning] = useState('');
  const [latestPosition, setLatestPosition] = useState(null);
  const [online, setOnline] = useState(() =>
    typeof navigator === 'undefined' ? true : navigator.onLine !== false
  );
  const [pendingQueueCount, setPendingQueueCount] = useState(0);

  const sessionsRef = useRef([]);
  const watchIdRef = useRef(null);
  const seqRef = useRef(1);
  const lastSentByTaskRef = useRef(new Map());
  const pendingQueueRef = useRef([]);
  const retryTimerRef = useRef(null);
  const backoffMsRef = useRef(2000);
  const tabIdRef = useRef(`tab-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`);
  const isLeaderRef = useRef(true);
  const lastSentEventSignaturesRef = useRef(new Map());

  useEffect(() => {
    sessionsRef.current = activeSessions;
  }, [activeSessions]);

  const stopWatcher = useCallback(() => {
    if (watchIdRef.current !== null && typeof navigator !== 'undefined' && navigator.geolocation) {
      navigator.geolocation.clearWatch(watchIdRef.current);
      watchIdRef.current = null;
    }
    setWatcherActive(false);
  }, []);

  const clearTaskState = useCallback((taskId) => {
    lastSentByTaskRef.current.delete(taskId);
    pendingQueueRef.current = pendingQueueRef.current.filter((item) => item.taskId !== taskId);
    setPendingQueueCount(pendingQueueRef.current.length);
  }, []);

  const refreshSessions = useCallback(async () => {
    if (!isVolunteer) {
      setActiveSessions([]);
      return [];
    }
    try {
      const list = await getVolunteerActiveTrackingSessions();
      const normalized = Array.isArray(list) ? list : [];
      setActiveSessions(normalized);
      return normalized;
    } catch {
      return sessionsRef.current;
    }
  }, [isVolunteer]);

  const enqueuePendingUpdate = useCallback((item) => {
    const queue = pendingQueueRef.current;
    if (queue.some((existing) => existing.payload.clientEventId === item.payload.clientEventId)) {
      return;
    }
    const next = [...queue, item];
    if (next.length > MAX_PENDING_QUEUE) {
      next.splice(0, next.length - MAX_PENDING_QUEUE);
    }
    pendingQueueRef.current = next;
    setPendingQueueCount(next.length);
  }, []);

  const flushPendingQueue = useCallback(async () => {
    if (!isVolunteer || !online || pendingQueueRef.current.length === 0) {
      return;
    }
    const freshSessions = await refreshSessions();
    const eligibleTaskIds = new Set(
      freshSessions
        .filter((s) => s.canTransmit && s.trackingStatus !== 'PAUSED')
        .map((s) => s.dispatchTaskId)
    );

    const remaining = [];
    for (const item of pendingQueueRef.current) {
      if (!eligibleTaskIds.has(item.taskId)) {
        continue;
      }
      try {
        const updated = await submitTrackingLocation(item.taskId, item.payload);
        setActiveSessions((prev) =>
          prev.map((s) =>
            s.dispatchTaskId === item.taskId
              ? {
                  ...s,
                  trackingStatus: updated.trackingStatus,
                  signalFreshness: updated.signalFreshness,
                  latitude: updated.latitude,
                  longitude: updated.longitude,
                  accuracy: updated.accuracy,
                  totalDistanceMeters: updated.totalDistanceMeters,
                  lastUpdatedAt: updated.lastUpdatedAt
                }
              : s
          )
        );
        backoffMsRef.current = 2000;
      } catch (error) {
        const status = error?.response?.status;
        if (status === 400 || status === 403 || status === 404 || status === 409) {
          // Terminal or paused session — discard point cleanly
          continue;
        }
        remaining.push(item);
      }
    }

    pendingQueueRef.current = remaining;
    setPendingQueueCount(remaining.length);
    if (remaining.length > 0) {
      clearTimeout(retryTimerRef.current);
      const delay = backoffMsRef.current;
      backoffMsRef.current = Math.min(delay * 2, 30000);
      retryTimerRef.current = setTimeout(() => {
        flushPendingQueue();
      }, delay);
    }
  }, [isVolunteer, online, refreshSessions]);

  const handlePositionSuccess = useCallback(
    async (position) => {
      const coords = position?.coords;
      if (!coords || !Number.isFinite(coords.latitude) || !Number.isFinite(coords.longitude)) {
        return;
      }

      setPermissionState('granted');
      setGeolocationError('');
      const accuracy = Number.isFinite(coords.accuracy) ? coords.accuracy : 0;
      if (accuracy > 150) {
        setPoorAccuracyWarning(
          `GPS accuracy is currently low (~${Math.round(accuracy)} m). Move to an open area for better precision.`
        );
      } else {
        setPoorAccuracyWarning('');
      }

      const snapshot = {
        latitude: coords.latitude,
        longitude: coords.longitude,
        accuracy,
        speed: Number.isFinite(coords.speed) && coords.speed >= 0 ? coords.speed : null,
        heading:
          Number.isFinite(coords.heading) && coords.heading >= 0 && coords.heading <= 360
            ? coords.heading
            : null,
        recordedAt: new Date(position.timestamp || Date.now()).toISOString()
      };
      setLatestPosition(snapshot);

      if (!isLeaderRef.current) {
        return;
      }

      const currentSessions = sessionsRef.current.filter(
        (s) => s.canTransmit && s.trackingStatus !== 'PAUSED'
      );
      if (currentSessions.length === 0) {
        return;
      }

      const nowMs = Date.now();
      for (const session of currentSessions) {
        const taskId = session.dispatchTaskId;
        const updateIntervalMs = (session.updateIntervalSeconds || 5) * 1000 || DEFAULT_UPDATE_INTERVAL_MS;
        const heartbeatMs = (session.stationaryHeartbeatSeconds || 15) * 1000 || DEFAULT_HEARTBEAT_MS;
        const minMovementMeters = session.minimumMovementMeters ?? DEFAULT_MIN_MOVEMENT_M;

        const prevSent = lastSentByTaskRef.current.get(taskId);
        let shouldSend = false;
        if (!prevSent) {
          shouldSend = true;
        } else {
          const elapsedMs = nowMs - prevSent.sentAtMs;
          const movedMeters = haversineDistanceMeters(
            prevSent.latitude,
            prevSent.longitude,
            snapshot.latitude,
            snapshot.longitude
          );
          if (movedMeters >= minMovementMeters && elapsedMs >= updateIntervalMs) {
            shouldSend = true;
          } else if (elapsedMs >= heartbeatMs) {
            shouldSend = true;
          }
        }

        if (!shouldSend) {
          continue;
        }

        const seq = seqRef.current++;
        const payload = {
          ...snapshot,
          clientEventId: buildClientEventId(taskId, seq),
          sequenceNumber: seq
        };

        lastSentByTaskRef.current.set(taskId, {
          sentAtMs: nowMs,
          latitude: snapshot.latitude,
          longitude: snapshot.longitude
        });

        if (!online) {
          enqueuePendingUpdate({ taskId, payload });
          continue;
        }

        try {
          const updated = await submitTrackingLocation(taskId, payload);
          setActiveSessions((prev) =>
            prev.map((s) =>
              s.dispatchTaskId === taskId
                ? {
                    ...s,
                    trackingStatus: updated.trackingStatus,
                    signalFreshness: updated.signalFreshness,
                    latitude: updated.latitude,
                    longitude: updated.longitude,
                    accuracy: updated.accuracy,
                    speed: updated.speed,
                    heading: updated.heading,
                    totalDistanceMeters: updated.totalDistanceMeters,
                    lastUpdatedAt: updated.lastUpdatedAt
                  }
                : s
            )
          );
        } catch (error) {
          const status = error?.response?.status;
          if (!status || status >= 500 || error.code === 'ERR_NETWORK') {
            enqueuePendingUpdate({ taskId, payload });
          } else if (status === 403 || status === 404 || status === 409) {
            await refreshSessions();
          }
        }
      }
    },
    [online, enqueuePendingUpdate, refreshSessions]
  );

  const handlePositionError = useCallback(
    async (err) => {
      if (!err) {
        return;
      }
      let message = 'Unable to obtain GPS location from your device.';
      let nextPermission = permissionState;
      if (err.code === 1) {
        nextPermission = 'denied';
        message =
          'Location permission was denied or dismissed. Enable location tracking in your browser to share live delivery updates.';
      } else if (err.code === 2) {
        message = 'Device location services are currently unavailable.';
      } else if (err.code === 3) {
        message = 'GPS request timed out while acquiring device coordinates.';
      }
      setPermissionState(nextPermission);
      setGeolocationError(message);

      if (err.code === 1) {
        const currentSessions = sessionsRef.current.filter(
          (s) => s.canTransmit && s.trackingStatus !== 'PAUSED'
        );
        for (const session of currentSessions) {
          if (lastSentEventSignaturesRef.current.get(session.dispatchTaskId) === 'DENIED') {
            continue;
          }
          lastSentEventSignaturesRef.current.set(session.dispatchTaskId, 'DENIED');
          try {
            await reportTrackingPermissionUnavailable(session.dispatchTaskId, message);
          } catch {
            // Ignore non-critical reporting failure
          }
        }
      }
    },
    [permissionState]
  );

  const startWatcherIfNeeded = useCallback(() => {
    if (!isVolunteer) {
      stopWatcher();
      return;
    }
    const eligible = sessionsRef.current.filter(
      (s) => s.canTransmit && s.trackingStatus !== 'PAUSED'
    );
    if (eligible.length === 0) {
      stopWatcher();
      return;
    }
    if (!isSecureBrowserContext()) {
      setPermissionState('insecure');
      setGeolocationError(
        'Browser geolocation requires HTTPS or localhost. Open ReliefLink over HTTPS to stream device GPS.'
      );
      return;
    }
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setPermissionState('unsupported');
      setGeolocationError('This browser does not support HTML5 Geolocation tracking.');
      return;
    }
    if (!isLeaderRef.current || watchIdRef.current !== null) {
      return;
    }

    const id = navigator.geolocation.watchPosition(handlePositionSuccess, handlePositionError, {
      enableHighAccuracy: true,
      maximumAge: 5000,
      timeout: 15000
    });
    watchIdRef.current = id;
    setWatcherActive(true);
  }, [isVolunteer, stopWatcher, handlePositionSuccess, handlePositionError]);

  useEffect(() => {
    startWatcherIfNeeded();
  }, [activeSessions, startWatcherIfNeeded]);

  useEffect(() => {
    if (!isVolunteer) {
      stopWatcher();
      clearTimeout(retryTimerRef.current);
      pendingQueueRef.current = [];
      setPendingQueueCount(0);
      lastSentByTaskRef.current.clear();
      setActiveSessions([]);
      return;
    }
    refreshSessions();
  }, [isVolunteer, refreshSessions, stopWatcher]);

  useEffect(() => {
    if (typeof window === 'undefined') {
      return undefined;
    }
    const handleOnline = () => {
      setOnline(true);
    };
    const handleOffline = () => {
      setOnline(false);
    };
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  useEffect(() => {
    if (online && pendingQueueRef.current.length > 0) {
      flushPendingQueue();
    }
  }, [online, flushPendingQueue]);

  useEffect(() => {
    if (!isVolunteer || typeof BroadcastChannel === 'undefined') {
      return undefined;
    }
    const channel = new BroadcastChannel('relieflink_tracking_sync');
    channel.postMessage({ type: 'CLAIM_LEADER', tabId: tabIdRef.current });
    channel.onmessage = (event) => {
      const msg = event?.data;
      if (!msg || msg.tabId === tabIdRef.current) {
        return;
      }
      if (msg.type === 'CLAIM_LEADER') {
        isLeaderRef.current = false;
        stopWatcher();
      } else if (msg.type === 'RELEASE_LEADER') {
        isLeaderRef.current = true;
        startWatcherIfNeeded();
      }
    };
    return () => {
      if (isLeaderRef.current) {
        channel.postMessage({ type: 'RELEASE_LEADER', tabId: tabIdRef.current });
      }
      channel.close();
    };
  }, [isVolunteer, stopWatcher, startWatcherIfNeeded]);

  useEffect(() => {
    if (!isVolunteer || typeof navigator === 'undefined' || !navigator.permissions?.query) {
      return undefined;
    }
    let permStatus = null;
    let active = true;
    navigator.permissions
      .query({ name: 'geolocation' })
      .then((status) => {
        if (!active) return;
        permStatus = status;
        setPermissionState(status.state);
        status.onchange = () => {
          setPermissionState(status.state);
          if (status.state === 'granted') {
            setGeolocationError('');
            startWatcherIfNeeded();
          } else if (status.state === 'denied') {
            stopWatcher();
          }
        };
      })
      .catch(() => {
        // Permissions API unsupported or blocked; handled by watchPosition callbacks
      });
    return () => {
      active = false;
      if (permStatus) {
        permStatus.onchange = null;
      }
    };
  }, [isVolunteer, startWatcherIfNeeded, stopWatcher]);

  useEffect(() => {
    return () => {
      stopWatcher();
      clearTimeout(retryTimerRef.current);
    };
  }, [stopWatcher]);

  const activateTrackingForTask = useCallback(
    async (taskId) => {
      if (!isVolunteer) return null;
      isLeaderRef.current = true;
      try {
        const details = await getDeliveryTrackingDetails(taskId);
        setActiveSessions((prev) => {
          const without = prev.filter((s) => s.dispatchTaskId !== Number(taskId));
          return details.canTransmit ? [details, ...without] : without;
        });
        return details;
      } catch {
        await refreshSessions();
        return null;
      }
    },
    [isVolunteer, refreshSessions]
  );

  const stopTrackingForTask = useCallback(
    (taskId) => {
      const numericId = Number(taskId);
      clearTaskState(numericId);
      setActiveSessions((prev) => prev.filter((s) => s.dispatchTaskId !== numericId));
    },
    [clearTaskState]
  );

  const pauseTaskTracking = useCallback(async (taskId, reason = '') => {
    const updated = await pauseTracking(taskId, reason);
    setActiveSessions((prev) =>
      prev.map((s) =>
        s.dispatchTaskId === Number(taskId)
          ? {
              ...s,
              trackingStatus: updated.trackingStatus,
              signalFreshness: updated.signalFreshness
            }
          : s
      )
    );
    return updated;
  }, []);

  const resumeTaskTracking = useCallback(
    async (taskId) => {
      const updated = await resumeTracking(taskId);
      isLeaderRef.current = true;
      setActiveSessions((prev) =>
        prev.map((s) =>
          s.dispatchTaskId === Number(taskId)
            ? {
                ...s,
                trackingStatus: updated.trackingStatus,
                signalFreshness: updated.signalFreshness
              }
            : s
        )
      );
      stopWatcher();
      setTimeout(() => startWatcherIfNeeded(), 0);
      return updated;
    },
    [stopWatcher, startWatcherIfNeeded]
  );

  const retryLocationPermission = useCallback(() => {
    isLeaderRef.current = true;
    lastSentEventSignaturesRef.current.clear();
    setGeolocationError('');
    stopWatcher();
    if (!isSecureBrowserContext()) {
      setPermissionState('insecure');
      setGeolocationError(
        'Browser geolocation requires HTTPS or localhost. Open ReliefLink over HTTPS to enable GPS tracking.'
      );
      return;
    }
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setPermissionState('unsupported');
      setGeolocationError('This browser does not support HTML5 Geolocation tracking.');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        handlePositionSuccess(pos);
        startWatcherIfNeeded();
      },
      (err) => {
        handlePositionError(err);
      },
      { enableHighAccuracy: true, maximumAge: 5000, timeout: 15000 }
    );
  }, [stopWatcher, handlePositionSuccess, handlePositionError, startWatcherIfNeeded]);

  const sendHeartbeat = useCallback(async (taskId) => {
    try {
      await sendTrackingHeartbeat(taskId);
    } catch {
      // Ignore transient heartbeat errors
    }
  }, []);

  const value = useMemo(
    () => ({
      activeSessions,
      watcherActive,
      permissionState,
      geolocationError,
      poorAccuracyWarning,
      latestPosition,
      online,
      pendingQueueCount,
      refreshSessions,
      activateTrackingForTask,
      stopTrackingForTask,
      pauseTaskTracking,
      resumeTaskTracking,
      retryLocationPermission,
      sendHeartbeat
    }),
    [
      activeSessions,
      watcherActive,
      permissionState,
      geolocationError,
      poorAccuracyWarning,
      latestPosition,
      online,
      pendingQueueCount,
      refreshSessions,
      activateTrackingForTask,
      stopTrackingForTask,
      pauseTaskTracking,
      resumeTaskTracking,
      retryLocationPermission,
      sendHeartbeat
    ]
  );

  return <TrackingContext.Provider value={value}>{children}</TrackingContext.Provider>;
}
