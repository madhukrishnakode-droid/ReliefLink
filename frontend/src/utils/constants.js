export const ORGANIZATION_TYPES = [
  { value: 'NGO', label: 'NGO' },
  { value: 'GOVERNMENT', label: 'Government Agency' },
  { value: 'PRIVATE_ORGANIZATION', label: 'Private Organization' },
  { value: 'CHARITABLE_TRUST', label: 'Charitable Trust' },
  { value: 'COMMUNITY_GROUP', label: 'Community Group' },
  { value: 'OTHER', label: 'Other' }
];

export const RESOURCE_CATEGORIES = [
  'FOOD',
  'WATER',
  'MEDICINE',
  'CLOTHING',
  'SHELTER',
  'BLANKETS',
  'HYGIENE_KITS',
  'TRANSPORT',
  'OTHER'
];

export const OFFER_STATUSES = [
  'AVAILABLE',
  'PARTIALLY_ALLOCATED',
  'FULLY_ALLOCATED',
  'EXPIRED',
  'CANCELLED'
];

export const UNIT_SUGGESTIONS = [
  'kg',
  'litres',
  'packets',
  'boxes',
  'bottles',
  'pieces',
  'kits'
];

export function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString();
}
