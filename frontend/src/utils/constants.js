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
