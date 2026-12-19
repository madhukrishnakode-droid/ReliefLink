import L from 'leaflet';
import { Circle, Marker, Popup } from 'react-leaflet';

function createPinIcon(color, label) {
  return L.divIcon({
    className: 'rl-map-pin-wrapper',
    html: `<div style="display:flex;align-items:center;justify-content:center;width:28px;height:28px;border-radius:50%;background:${color};color:#fff;font-weight:700;font-size:12px;border:2px solid #ffffff;box-shadow:0 2px 6px rgba(0,0,0,0.35);">${label}</div>`,
    iconSize: [28, 28],
    iconAnchor: [14, 14],
    popupAnchor: [0, -14]
  });
}

export const VOLUNTEER_LIVE_ICON = createPinIcon('#0d6efd', 'V');
export const VOLUNTEER_STALE_ICON = createPinIcon('#6c757d', 'V');
export const PICKUP_ICON = createPinIcon('#fd7e14', 'P');
export const DELIVERY_ICON = createPinIcon('#198754', 'D');

export default function LiveLocationMarker({
  latitude,
  longitude,
  accuracy,
  speed,
  recordedAt,
  volunteerName,
  signalFreshness
}) {
  if (typeof latitude !== 'number' || typeof longitude !== 'number') {
    return null;
  }

  const isStale = signalFreshness === 'SIGNAL_LOST' || signalFreshness === 'DELAYED' || signalFreshness === 'PAUSED';
  const position = [latitude, longitude];
  const circleColor = isStale ? '#6c757d' : '#0d6efd';

  return (
    <>
      {typeof accuracy === 'number' && accuracy > 0 && (
        <Circle
          center={position}
          radius={Math.min(accuracy, 1500)}
          pathOptions={{
            color: circleColor,
            fillColor: circleColor,
            fillOpacity: 0.14,
            weight: 1.5
          }}
        />
      )}
      <Marker position={position} icon={isStale ? VOLUNTEER_STALE_ICON : VOLUNTEER_LIVE_ICON}>
        <Popup>
          <div className="small">
            <div className="fw-semibold">{volunteerName || 'Volunteer'}</div>
            <div>Status: {signalFreshness || 'LIVE'}</div>
            <div>
              Coords: {latitude.toFixed(5)}, {longitude.toFixed(5)}
            </div>
            {typeof accuracy === 'number' && <div>Accuracy: ~{Math.round(accuracy)} m</div>}
            {typeof speed === 'number' && <div>Speed: {speed.toFixed(1)} m/s</div>}
            {recordedAt && <div>Recorded: {new Date(recordedAt).toLocaleString()}</div>}
          </div>
        </Popup>
      </Marker>
    </>
  );
}
