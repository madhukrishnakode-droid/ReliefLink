export const APP_NAME = 'ReliefLink';

export const TOKEN_STORAGE_KEY = 'relieflink_token';

export const ROLES = {
  COORDINATOR: 'COORDINATOR',
  PARTNER: 'PARTNER',
  VOLUNTEER: 'VOLUNTEER'
};

export const ROLE_DASHBOARD_PATHS = {
  [ROLES.COORDINATOR]: '/coordinator/dashboard',
  [ROLES.PARTNER]: '/partner/dashboard',
  [ROLES.VOLUNTEER]: '/volunteer/dashboard'
};

export function getDashboardPathForRole(role) {
  return ROLE_DASHBOARD_PATHS[role] || '/';
}

export const ORGANIZATION_TYPES = [
  'NGO',
  'Community Organization',
  'Government Organization',
  'Educational Institution',
  'Healthcare Organization',
  'Private Organization',
  'Other'
];

export const VERIFICATION_STATUSES = {
  PENDING: 'PENDING',
  VERIFIED: 'VERIFIED',
  REJECTED: 'REJECTED'
};

export const RESOURCE_CATEGORIES = [
  'FOOD',
  'WATER',
  'CLOTHING',
  'SHELTER',
  'HYGIENE',
  'MEDICAL_SUPPLIES',
  'OTHER'
];

export const MEASUREMENT_UNITS = [
  'KG',
  'LITRE',
  'PACKET',
  'PIECE',
  'KIT',
  'BOX',
  'UNIT'
];

export const FRACTIONAL_UNITS = ['KG', 'LITRE'];

export const URGENCY_LEVELS = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

export const HOUSEHOLD_SIZE_BANDS = [
  { value: '1-2', label: '1–2' },
  { value: '3-5', label: '3–5' },
  { value: '6-10', label: '6–10' },
  { value: '11+', label: '11+' },
  { value: 'NOT_SPECIFIED', label: 'Not Specified' }
];

export const NEED_STATUSES = {
  PENDING: 'PENDING',
  OPEN: 'OPEN',
  REJECTED: 'REJECTED',
  PARTIALLY_FULFILLED: 'PARTIALLY_FULFILLED',
  FULFILLED: 'FULFILLED',
  EXPIRED: 'EXPIRED',
  CANCELLED: 'CANCELLED'
};

export const OFFER_STATUSES = {
  AVAILABLE: 'AVAILABLE',
  PARTIALLY_ALLOCATED: 'PARTIALLY_ALLOCATED',
  EXHAUSTED: 'EXHAUSTED',
  EXPIRED: 'EXPIRED',
  WITHDRAWN: 'WITHDRAWN'
};

export const ALLOCATION_STATUSES = {
  RESERVED: 'RESERVED',
  DISPATCHED: 'DISPATCHED',
  FULFILLED: 'FULFILLED',
  CANCELLED: 'CANCELLED'
};

export const DISPATCH_STATUSES = {
  ASSIGNED: 'ASSIGNED',
  ACCEPTED: 'ACCEPTED',
  DECLINED: 'DECLINED',
  PICKED_UP: 'PICKED_UP',
  DELIVERED: 'DELIVERED',
  CONFIRMED: 'CONFIRMED',
  CANCELLED: 'CANCELLED'
};

export const DELIVERY_VERIFICATION_STATUSES = {
  PENDING: 'PENDING',
  UNDER_REVIEW: 'UNDER_REVIEW',
  VERIFIED: 'VERIFIED',
  REJECTED: 'REJECTED'
};

export const DISCREPANCY_TYPES = [
  'QUANTITY_SHORTAGE',
  'DAMAGED_RESOURCES',
  'RESOURCE_LOSS',
  'INCOMPLETE_DELIVERY',
  'RECIPIENT_UNAVAILABLE',
  'OTHER'
];
