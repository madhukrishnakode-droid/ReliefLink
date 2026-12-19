import { useState } from 'react';
import { MapContainer, Marker, TileLayer, useMapEvents } from 'react-leaflet';
import { DELIVERY_ICON, PICKUP_ICON } from './LiveLocationMarker';

const DEFAULT_PICKER_CENTER = [20.5937, 78.9629];

function ClickSelector({ onSelect, disabled }) {
  useMapEvents({
    click(event) {
      if (disabled) return;
      onSelect(Number(event.latlng.lat.toFixed(6)), Number(event.latlng.lng.toFixed(6)));
    }
  });
  return null;
}

export default function CoordinatePicker({
  label = 'Operational Location Coordinates (Optional)',
  helperText = 'Select an approximate public collection or community distribution point on the map. Do not enter private residential addresses.',
  latitude,
  longitude,
  variant = 'pickup',
  disabled = false,
  latError = '',
  lngError = '',
  onChange
}) {
  const [showMap, setShowMap] = useState(false);

  const parsedLat = latitude !== '' && latitude !== null && latitude !== undefined ? Number(latitude) : null;
  const parsedLng = longitude !== '' && longitude !== null && longitude !== undefined ? Number(longitude) : null;
  const hasCoords =
    parsedLat !== null &&
    parsedLng !== null &&
    Number.isFinite(parsedLat) &&
    Number.isFinite(parsedLng);

  const center = hasCoords ? [parsedLat, parsedLng] : DEFAULT_PICKER_CENTER;
  const icon = variant === 'delivery' ? DELIVERY_ICON : PICKUP_ICON;

  return (
    <div className="border rounded p-3 bg-light-subtle">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
        <div>
          <div className="form-label mb-0 fw-semibold">{label}</div>
          <div className="form-text mt-0">{helperText}</div>
        </div>
        <div className="d-flex gap-2">
          {!disabled && (hasCoords || latitude || longitude) && (
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm"
              onClick={() => onChange('', '')}
            >
              Clear Coordinates
            </button>
          )}
          <button
            type="button"
            className="btn btn-outline-primary btn-sm"
            onClick={() => setShowMap((prev) => !prev)}
          >
            {showMap ? 'Hide Map Picker' : 'Select on Map'}
          </button>
        </div>
      </div>

      <div className="row g-2 mb-2">
        <div className="col-md-6">
          <label className="form-label small mb-1">Latitude (-90 to 90)</label>
          <input
            type="number"
            step="any"
            className={`form-control form-control-sm ${latError ? 'is-invalid' : ''}`}
            value={latitude ?? ''}
            onChange={(e) => onChange(e.target.value, longitude ?? '')}
            placeholder="e.g. 16.705"
            disabled={disabled}
          />
          {latError && <div className="invalid-feedback">{latError}</div>}
        </div>
        <div className="col-md-6">
          <label className="form-label small mb-1">Longitude (-180 to 180)</label>
          <input
            type="number"
            step="any"
            className={`form-control form-control-sm ${lngError ? 'is-invalid' : ''}`}
            value={longitude ?? ''}
            onChange={(e) => onChange(latitude ?? '', e.target.value)}
            placeholder="e.g. 74.243"
            disabled={disabled}
          />
          {lngError && <div className="invalid-feedback">{lngError}</div>}
        </div>
      </div>

      {showMap && (
        <div>
          <div className="small text-muted mb-1">
            {disabled ? 'Map view (locked)' : 'Click anywhere on the map to set operational coordinates.'}
          </div>
          <div style={{ height: '240px', width: '100%' }}>
            <MapContainer
              center={center}
              zoom={hasCoords ? 13 : 5}
              style={{ height: '100%', width: '100%', borderRadius: '6px' }}
            >
              <TileLayer
                attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
                url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
              />
              <ClickSelector
                disabled={disabled}
                onSelect={(lat, lng) => onChange(String(lat), String(lng))}
              />
              {hasCoords && <Marker position={[parsedLat, parsedLng]} icon={icon} />}
            </MapContainer>
          </div>
        </div>
      )}
    </div>
  );
}
