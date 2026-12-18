export const APP_NAME = 'ReliefLink';

export const TOKEN_STORAGE_KEY = 'relieflink_token';

export const ROLES = {
  ADMIN: 'ADMIN',
  COORDINATOR: 'COORDINATOR',
  PARTNER: 'PARTNER',
  VOLUNTEER: 'VOLUNTEER'
};

export const ROLE_LABELS = {
  [ROLES.ADMIN]: 'Administrator',
  [ROLES.COORDINATOR]: 'Field Coordinator',
  [ROLES.PARTNER]: 'Partner Organization',
  [ROLES.VOLUNTEER]: 'Volunteer'
};

export function getRoleLabel(role) {
  return ROLE_LABELS[role] || role || 'User';
}

export const ROLE_DASHBOARD_PATHS = {
  [ROLES.ADMIN]: '/admin/dashboard',
  [ROLES.COORDINATOR]: '/coordinator/dashboard',
  [ROLES.PARTNER]: '/partner/dashboard',
  [ROLES.VOLUNTEER]: '/volunteer/dashboard'
};

export const COORDINATOR_APPROVAL_STATUSES = {
  PENDING: 'PENDING',
  APPROVED: 'APPROVED',
  REJECTED: 'REJECTED'
};

export function isCoordinatorRestricted(userOrStatus, maybeRole) {
  const role = maybeRole || userOrStatus?.role;
  const status = maybeRole ? userOrStatus : userOrStatus?.approvalStatus;
  return (
    role === ROLES.COORDINATOR &&
    (status === COORDINATOR_APPROVAL_STATUSES.PENDING ||
      status === COORDINATOR_APPROVAL_STATUSES.REJECTED)
  );
}

export function getDashboardPathForRole(role, approvalStatus = null) {
  if (
    role === ROLES.COORDINATOR &&
    (approvalStatus === COORDINATOR_APPROVAL_STATUSES.PENDING ||
      approvalStatus === COORDINATOR_APPROVAL_STATUSES.REJECTED)
  ) {
    return '/coordinator/status';
  }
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

export const DASHBOARD_STATUS_COLORS = {
  VERIFIED: '#198754',
  CONFIRMED: '#198754',
  FULFILLED: '#198754',
  AVAILABLE: '#198754',
  OPEN: '#0d6efd',
  ASSIGNED: '#0d6efd',
  ACCEPTED: '#0d6efd',
  SCHEDULED: '#0dcaf0',
  PENDING: '#ffc107',
  UNDER_REVIEW: '#ffc107',
  PARTIALLY_FULFILLED: '#6f42c1',
  PICKED_UP: '#6f42c1',
  DELIVERED: '#20c997',
  EXHAUSTED: '#fd7e14',
  REJECTED: '#dc3545',
  OVERDUE: '#dc3545',
  CRITICAL: '#dc3545',
  CANCELLED: '#6c757d',
  EXPIRED: '#adb5bd',
  WITHDRAWN: '#6c757d'
};

export function formatDashboardDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = value instanceof Date ? value : new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}
