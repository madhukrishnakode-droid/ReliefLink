export const VOLUNTEER_CONSENT_TEXT =
  'Your location will be shared with authorized ReliefLink users while this delivery is active. Tracking automatically stops after delivery or cancellation.';

export const VOLUNTEER_KEEP_OPEN_INSTRUCTION =
  'Keep ReliefLink open and location services enabled during your delivery.';

export default function LocationPermissionNotice({
  permissionState,
  geolocationError,
  poorAccuracyWarning,
  online = true,
  pendingQueueCount = 0,
  isPaused = false,
  isActive = false,
  onRetry,
  onPause,
  onResume,
  compact = false
}) {
  const permissionDenied =
    permissionState === 'denied' ||
    permissionState === 'unsupported' ||
    permissionState === 'insecure';

  return (
    <div className={compact ? 'small' : ''}>
      {isActive && !isPaused && !permissionDenied && (
        <div className="alert alert-info py-2 px-3 mb-2" role="status">
          <div className="fw-semibold">
            Your location is being shared with authorized users for this active delivery.
          </div>
          <div className="small mt-1">{VOLUNTEER_KEEP_OPEN_INSTRUCTION}</div>
        </div>
      )}

      {isActive && isPaused && (
        <div className="alert alert-warning py-2 px-3 mb-2 d-flex flex-wrap justify-content-between align-items-center gap-2" role="status">
          <div>
            <strong>Location Sharing Paused:</strong> GPS updates are currently paused and the
            coordinator has been notified.
          </div>
          {onResume && (
            <button type="button" className="btn btn-sm btn-primary" onClick={onResume}>
              Resume Tracking
            </button>
          )}
        </div>
      )}

      {!online && (
        <div className="alert alert-warning py-2 px-3 mb-2" role="alert">
          <strong>Offline / Connection Lost:</strong> Eligible location updates are queued in
          memory ({pendingQueueCount}) and will sync automatically when connectivity returns.
        </div>
      )}

      {(permissionDenied || geolocationError) && (
        <div className="alert alert-danger py-2 px-3 mb-2 d-flex flex-wrap justify-content-between align-items-center gap-2" role="alert">
          <div>
            <strong>Tracking Unavailable:</strong>{' '}
            {geolocationError ||
              'Location permission is denied or unavailable. Enable location access to share live updates.'}
          </div>
          {onRetry && permissionState !== 'unsupported' && permissionState !== 'insecure' && (
            <button type="button" className="btn btn-sm btn-outline-light bg-white text-danger border-danger" onClick={onRetry}>
              Enable Location Tracking
            </button>
          )}
        </div>
      )}

      {poorAccuracyWarning && !permissionDenied && (
        <div className="alert alert-warning py-2 px-3 mb-2" role="status">
          {poorAccuracyWarning}
        </div>
      )}

      {isActive && !isPaused && onPause && (
        <div className="d-flex flex-wrap align-items-center gap-2">
          <button type="button" className="btn btn-sm btn-outline-warning" onClick={onPause}>
            Pause Location Sharing
          </button>
          {onRetry && (
            <button type="button" className="btn btn-sm btn-outline-secondary" onClick={onRetry}>
              Refresh GPS Fix
            </button>
          )}
        </div>
      )}
    </div>
  );
}
