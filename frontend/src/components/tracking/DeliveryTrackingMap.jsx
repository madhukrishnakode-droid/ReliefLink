import { useEffect, useMemo, useRef, useState } from 'react';
import { MapContainer, Marker, Popup, TileLayer, useMap } from 'react-leaflet';
import DeliveryRoutePolyline from './DeliveryRoutePolyline';
import LiveLocationMarker, { DELIVERY_ICON, PICKUP_ICON } from './LiveLocationMarker';

const DEFAULT_CENTER = [20.5937, 78.9629];

function MapController({ mapRef, followVolunteer, volunteerLat, volunteerLng }) {
  const map = useMap();

  useEffect(() => {
    mapRef.current = map;
  }, [map, mapRef]);

  useEffect(() => {
    if (followVolunteer && typeof volunteerLat === 'number' && typeof volunteerLng === 'number') {
      map.panTo([volunteerLat, volunteerLng], { animate: true });
    }
  }, [followVolunteer, volunteerLat, volunteerLng, map]);

  return null;
}

export default function DeliveryTrackingMap({
  trackingDetails,
  routePoints = [],
  height = 380
}) {
  const mapRef = useRef(null);
  const containerRef = useRef(null);
  const [followVolunteer, setFollowVolunteer] = useState(false);

  const volLat = trackingDetails?.latitude;
  const volLng = trackingDetails?.longitude;
  const pickupLat = trackingDetails?.pickupLatitude;
  const pickupLng = trackingDetails?.pickupLongitude;
  const deliveryLat = trackingDetails?.deliveryLatitude;
  const deliveryLng = trackingDetails?.deliveryLongitude;

  const hasVolunteer = typeof volLat === 'number' && typeof volLng === 'number';
  const hasPickup = typeof pickupLat === 'number' && typeof pickupLng === 'number';
  const hasDelivery = typeof deliveryLat === 'number' && typeof deliveryLng === 'number';

  const initialCenter = useMemo(() => {
    if (hasVolunteer) return [volLat, volLng];
    if (hasPickup) return [pickupLat, pickupLng];
    if (hasDelivery) return [deliveryLat, deliveryLng];
    if (routePoints.length > 0) {
      const last = routePoints[routePoints.length - 1];
      if (typeof last?.latitude === 'number' && typeof last?.longitude === 'number') {
        return [last.latitude, last.longitude];
      }
    }
    return DEFAULT_CENTER;
  }, [hasVolunteer, volLat, volLng, hasPickup, pickupLat, pickupLng, hasDelivery, deliveryLat, deliveryLng, routePoints]);

  const initialZoom = hasVolunteer || hasPickup || hasDelivery || routePoints.length > 0 ? 13 : 5;

  const handleFitRoute = () => {
    const map = mapRef.current;
    if (!map) return;
    const coords = [];
    if (hasVolunteer) coords.push([volLat, volLng]);
    if (hasPickup) coords.push([pickupLat, pickupLng]);
    if (hasDelivery) coords.push([deliveryLat, deliveryLng]);
    routePoints.forEach((pt) => {
      if (typeof pt?.latitude === 'number' && typeof pt?.longitude === 'number') {
        coords.push([pt.latitude, pt.longitude]);
      }
    });
    if (coords.length === 1) {
      map.setView(coords[0], 15);
    } else if (coords.length > 1) {
      map.fitBounds(coords, { padding: [36, 36], maxZoom: 16 });
    }
  };

  const handleCenterOn = (lat, lng) => {
    const map = mapRef.current;
    if (map && typeof lat === 'number' && typeof lng === 'number') {
      map.setView([lat, lng], Math.max(map.getZoom(), 14), { animate: true });
    }
  };

  const handleFullscreen = () => {
    const el = containerRef.current;
    if (!el) return;
    if (!document.fullscreenElement && el.requestFullscreen) {
      el.requestFullscreen().catch(() => {});
    } else if (document.fullscreenElement && document.exitFullscreen) {
      document.exitFullscreen().catch(() => {});
    }
  };

  return (
    <div ref={containerRef} className="border rounded bg-white p-2" data-testid="delivery-tracking-map">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
        <div className="d-flex flex-wrap align-items-center gap-1">
          <button
            type="button"
            className="btn btn-outline-secondary btn-sm"
            onClick={() => mapRef.current?.zoomIn()}
          >
            + Zoom In
          </button>
          <button
            type="button"
            className="btn btn-outline-secondary btn-sm"
            onClick={() => mapRef.current?.zoomOut()}
          >
            - Zoom Out
          </button>
          <button
            type="button"
            className="btn btn-outline-secondary btn-sm"
            onClick={handleFitRoute}
          >
            Fit Route
          </button>
          {hasVolunteer && (
            <button
              type="button"
              className="btn btn-outline-primary btn-sm"
              onClick={() => handleCenterOn(volLat, volLng)}
            >
              Center Volunteer
            </button>
          )}
          {hasPickup && (
            <button
              type="button"
              className="btn btn-outline-warning btn-sm"
              onClick={() => handleCenterOn(pickupLat, pickupLng)}
            >
              Center Pickup
            </button>
          )}
          {hasDelivery && (
            <button
              type="button"
              className="btn btn-outline-success btn-sm"
              onClick={() => handleCenterOn(deliveryLat, deliveryLng)}
            >
              Center Delivery
            </button>
          )}
        </div>

        <div className="d-flex flex-wrap align-items-center gap-2">
          {hasVolunteer && (
            <div className="form-check form-switch mb-0">
              <input
                id="follow-volunteer-switch"
                type="checkbox"
                className="form-check-input"
                checked={followVolunteer}
                onChange={(e) => setFollowVolunteer(e.target.checked)}
              />
              <label htmlFor="follow-volunteer-switch" className="form-check-label small">
                Follow Volunteer
              </label>
            </div>
          )}
          <button
            type="button"
            className="btn btn-outline-dark btn-sm"
            onClick={handleFullscreen}
          >
            Fullscreen
          </button>
        </div>
      </div>

      {!hasVolunteer && !hasPickup && !hasDelivery && routePoints.length === 0 && (
        <div className="alert alert-light border small mb-2">
          No GPS coordinates have been recorded yet. Live volunteer coordinates will appear once the volunteer grants location permission.
        </div>
      )}

      <div style={{ height: `${height}px`, width: '100%' }}>
        <MapContainer
          center={initialCenter}
          zoom={initialZoom}
          style={{ height: '100%', width: '100%', borderRadius: '6px' }}
        >
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
            url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
          />
          <MapController
            mapRef={mapRef}
            followVolunteer={followVolunteer}
            volunteerLat={volLat}
            volunteerLng={volLng}
          />

          <DeliveryRoutePolyline points={routePoints} />

          {hasPickup && (
            <Marker position={[pickupLat, pickupLng]} icon={PICKUP_ICON}>
              <Popup>
                <div className="small">
                  <div className="fw-semibold">Pickup Point</div>
                  <div>{trackingDetails?.pickupArea || 'Pickup Area'}</div>
                  <div>
                    {pickupLat.toFixed(5)}, {pickupLng.toFixed(5)}
                  </div>
                </div>
              </Popup>
            </Marker>
          )}

          {hasDelivery && (
            <Marker position={[deliveryLat, deliveryLng]} icon={DELIVERY_ICON}>
              <Popup>
                <div className="small">
                  <div className="fw-semibold">Delivery Area</div>
                  <div>{trackingDetails?.deliveryArea || 'Delivery Area'}</div>
                  <div>
                    {deliveryLat.toFixed(5)}, {deliveryLng.toFixed(5)}
                  </div>
                </div>
              </Popup>
            </Marker>
          )}

          {hasVolunteer && (
            <LiveLocationMarker
              latitude={volLat}
              longitude={volLng}
              accuracy={trackingDetails?.accuracy}
              speed={trackingDetails?.speed}
              recordedAt={trackingDetails?.lastRecordedAt || trackingDetails?.lastUpdatedAt}
              volunteerName={trackingDetails?.volunteerName}
              signalFreshness={trackingDetails?.signalFreshness}
            />
          )}
        </MapContainer>
      </div>

      <div className="d-flex flex-wrap gap-3 small text-muted mt-2">
        <span>
          <span className="badge bg-primary me-1">V</span> Volunteer Live Location
        </span>
        <span>
          <span className="badge me-1" style={{ backgroundColor: '#fd7e14' }}>P</span> Pickup Point
        </span>
        <span>
          <span className="badge bg-success me-1">D</span> Delivery Area
        </span>
        <span>Recorded GPS Path (actual coordinates only)</span>
      </div>
    </div>
  );
}
