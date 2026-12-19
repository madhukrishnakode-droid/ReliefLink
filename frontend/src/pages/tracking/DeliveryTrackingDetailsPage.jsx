import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  getDeliveryTrackingDetails,
  getTrackingRouteHistory
} from '../../api/trackingApi';
import DeliveryProgressTimeline from '../../components/tracking/DeliveryProgressTimeline';
import DeliveryTrackingMap from '../../components/tracking/DeliveryTrackingMap';
import LocationPermissionNotice from '../../components/tracking/LocationPermissionNotice';
import TrackingSummaryCard from '../../components/tracking/TrackingSummaryCard';
import { useTracking } from '../../hooks/useTracking';
import { useTrackingSocket } from '../../hooks/useTrackingSocket';

export default function DeliveryTrackingDetailsPage() {
  const { taskId } = useParams();
  const [details, setDetails] = useState(null);
  const [routePoints, setRoutePoints] = useState([]);
  const [selectedSessionId, setSelectedSessionId] = useState('');
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');
  const [actionError, setActionError] = useState('');

  const {
    permissionState,
    geolocationError,
    poorAccuracyWarning,
    online,
    pendingQueueCount,
    pauseTaskTracking,
    resumeTaskTracking,
    retryLocationPermission,
    stopTrackingForTask,
    refreshSessions
  } = useTracking();

  const loadTracking = useCallback(
    async (sessionOverride = null) => {
      setLoading(true);
      setApiError('');
      try {
        const data = await getDeliveryTrackingDetails(taskId);
        setDetails(data);
        if (data.authorizedForPreciseTracking) {
          const targetSessionId =
            sessionOverride ||
            (data.trackingSessionId ? String(data.trackingSessionId) : '');
          if (!sessionOverride && targetSessionId) {
            setSelectedSessionId(targetSessionId);
          }
          const history = await getTrackingRouteHistory(
            taskId,
            targetSessionId ? { sessionId: targetSessionId } : {}
          );
          setRoutePoints(Array.isArray(history) ? history : []);
        } else {
          setRoutePoints([]);
        }
      } catch (error) {
        setDetails(null);
        setApiError(error?.response?.data?.message || 'Unable to load delivery tracking details.');
      } finally {
        setLoading(false);
      }
    },
    [taskId]
  );

  useEffect(() => {
    loadTracking();
  }, [loadTracking]);

  const handleLiveUpdate = useCallback(
    (payload) => {
      if (!payload || Number(payload.dispatchTaskId) !== Number(taskId)) {
        return;
      }
      setDetails((prev) =>
        prev
          ? {
              ...prev,
              deliveryStatus: payload.deliveryStatus ?? prev.deliveryStatus,
              trackingStatus: payload.trackingStatus ?? prev.trackingStatus,
              signalFreshness: payload.signalFreshness ?? prev.signalFreshness,
              latitude: payload.latitude ?? prev.latitude,
              longitude: payload.longitude ?? prev.longitude,
              accuracy: payload.accuracy ?? prev.accuracy,
              speed: payload.speed ?? prev.speed,
              heading: payload.heading ?? prev.heading,
              lastRecordedAt: payload.recordedAt ?? prev.lastRecordedAt,
              lastUpdatedAt: payload.lastUpdatedAt ?? prev.lastUpdatedAt,
              totalDistanceMeters: payload.totalDistanceMeters ?? prev.totalDistanceMeters,
              stopReason: payload.stopReason ?? prev.stopReason,
              canTransmit:
                payload.sessionActive === false ? false : prev.canTransmit
            }
          : prev
      );

      if (
        typeof payload.latitude === 'number' &&
        typeof payload.longitude === 'number' &&
        payload.trackingStatus === 'ACTIVE'
      ) {
        setRoutePoints((prev) => {
          const last = prev[prev.length - 1];
          if (
            last &&
            last.latitude === payload.latitude &&
            last.longitude === payload.longitude &&
            last.recordedAt === payload.recordedAt
          ) {
            return prev;
          }
          return [
            ...prev,
            {
              latitude: payload.latitude,
              longitude: payload.longitude,
              accuracy: payload.accuracy,
              speed: payload.speed,
              heading: payload.heading,
              recordedAt: payload.recordedAt
            }
          ];
        });
      }

      if (payload.sessionActive === false) {
        stopTrackingForTask(taskId);
      }
    },
    [taskId, stopTrackingForTask]
  );

  const { connected, socketError } = useTrackingSocket({
    taskId,
    enabled: Boolean(details?.authorizedForPreciseTracking),
    onLocationUpdate: handleLiveUpdate,
    onStatusUpdate: handleLiveUpdate
  });

  const handleSessionSelect = async (event) => {
    const value = event.target.value;
    setSelectedSessionId(value);
    await loadTracking(value);
  };

  const handlePause = async () => {
    setActionError('');
    try {
      await pauseTaskTracking(taskId, 'Volunteer paused sharing from tracking page');
      await loadTracking();
    } catch (error) {
      setActionError(error?.response?.data?.message || 'Unable to pause tracking.');
    }
  };

  const handleResume = async () => {
    setActionError('');
    try {
      await resumeTaskTracking(taskId);
      await loadTracking();
    } catch (error) {
      setActionError(error?.response?.data?.message || 'Unable to resume tracking.');
      await refreshSessions();
    }
  };

  if (loading && !details) {
    return (
      <div className="d-flex justify-content-center py-5">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading delivery tracking...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="d-flex flex-column gap-3" data-testid="delivery-tracking-details">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2">
        <div className="d-flex align-items-center gap-2">
          <Link to="/tracking" className="btn btn-outline-secondary btn-sm">
            ← Back to Delivery Tracking
          </Link>
          {details?.authorizedForPreciseTracking && (
            <span className={`badge ${connected ? 'bg-success' : 'bg-secondary'}`}>
              {connected ? 'Live Socket Connected' : 'Polling / Reconnecting'}
            </span>
          )}
        </div>
        <button
          type="button"
          className="btn btn-outline-primary btn-sm"
          onClick={() => loadTracking(selectedSessionId)}
        >
          Refresh Tracking
        </button>
      </div>

      {apiError && (
        <div className="alert alert-danger mb-0" role="alert">
          {apiError}
        </div>
      )}

      {actionError && (
        <div className="alert alert-danger mb-0" role="alert">
          {actionError}
        </div>
      )}

      {socketError && (
        <div className="alert alert-warning py-2 small mb-0" role="status">
          {socketError}
        </div>
      )}

      {details && (
        <>
          <TrackingSummaryCard details={details} />

          {details.canTransmit && (
            <LocationPermissionNotice
              permissionState={permissionState}
              geolocationError={geolocationError}
              poorAccuracyWarning={poorAccuracyWarning}
              online={online}
              pendingQueueCount={pendingQueueCount}
              isActive
              isPaused={details.trackingStatus === 'PAUSED'}
              onRetry={retryLocationPermission}
              onPause={handlePause}
              onResume={handleResume}
            />
          )}

          {details.authorizedForPreciseTracking ? (
            <div className="row g-3">
              <div className="col-lg-8">
                <div className="d-flex flex-column gap-2">
                  {Array.isArray(details.sessions) && details.sessions.length > 1 && (
                    <div className="d-flex flex-wrap align-items-center justify-content-between gap-2 bg-light p-2 rounded border">
                      <span className="small fw-semibold">
                        Assignment Sessions ({details.sessions.length} total — separated by volunteer assignment)
                      </span>
                      <select
                        className="form-select form-select-sm"
                        style={{ maxWidth: '280px' }}
                        value={selectedSessionId}
                        onChange={handleSessionSelect}
                      >
                        {details.sessions.map((s) => (
                          <option key={s.sessionId} value={String(s.sessionId)}>
                            Session #{s.sessionId} — {s.volunteerName} ({s.status})
                          </option>
                        ))}
                      </select>
                    </div>
                  )}

                  <DeliveryTrackingMap
                    trackingDetails={details}
                    routePoints={routePoints}
                    height={420}
                  />
                </div>
              </div>
              <div className="col-lg-4">
                <DeliveryProgressTimeline details={details} />
              </div>
            </div>
          ) : (
            <div className="row g-3">
              <div className="col-lg-7">
                <div className="alert alert-info mb-0" role="note">
                  <h2 className="h6 mb-1">Privacy-Protected Delivery Overview</h2>
                  <p className="small mb-0">
                    Precise GPS coordinates, volunteer identity, pickup location, and route history are
                    restricted to the assigned volunteer, contributing partner organization, authorized
                    area coordinators, and administrators.
                  </p>
                </div>
              </div>
              <div className="col-lg-5">
                <DeliveryProgressTimeline details={details} />
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
