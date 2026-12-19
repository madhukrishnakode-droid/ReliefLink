import { Polyline } from 'react-leaflet';

export default function DeliveryRoutePolyline({ points = [] }) {
  const latLngs = (points || [])
    .filter((p) => typeof p?.latitude === 'number' && typeof p?.longitude === 'number')
    .map((p) => [p.latitude, p.longitude]);

  if (latLngs.length < 2) {
    return null;
  }

  return (
    <Polyline
      positions={latLngs}
      pathOptions={{
        color: '#0d6efd',
        weight: 4,
        opacity: 0.85
      }}
    />
  );
}
