import { ROLES } from './constants';

const DELIVERY_NOTIFICATION_TYPES = new Set([
  'DELIVERY_REPORTED',
  'DELIVERY_AWAITING_VERIFICATION',
  'DELIVERY_EVIDENCE_REJECTED',
  'DELIVERY_DISCREPANCY_REPORTED',
  'DELIVERY_VERIFIED',
  'VERIFICATION_OVERDUE'
]);

export function resolveNotificationEntityPath(entityType, entityId, role, notificationType = '') {
  if (!entityType || !role) {
    return null;
  }

  const normalizedType = String(entityType).trim();
  const hasId = entityId !== null && entityId !== undefined && Number(entityId) > 0;

  if (role === ROLES.ADMIN) {
    switch (normalizedType) {
      case 'PartnerOrganization':
        return hasId ? `/admin/organizations/${entityId}` : '/admin/organizations';
      case 'User':
        if (notificationType === 'COORDINATOR_REGISTERED' || notificationType === 'COORDINATOR_RESUBMITTED') {
          return '/admin/coordinators?tab=PENDING';
        }
        if (notificationType === 'COORDINATOR_CREATED' || notificationType === 'COORDINATOR_AREAS_UPDATED') {
          return '/admin/coordinators';
        }
        return '/admin/users';
      case 'AuditHistory':
        return '/admin/audit';
      case 'AidNeed':
      case 'ResourceOffer':
      case 'Allocation':
      case 'DispatchTask':
        return '/admin/reports';
      default:
        return null;
    }
  }

  if (role === ROLES.COORDINATOR) {
    switch (normalizedType) {
      case 'PartnerOrganization':
        return '/coordinator/partners';
      case 'User':
        if (notificationType === 'COORDINATOR_REJECTED') {
          return '/coordinator/status';
        }
        return notificationType === 'COORDINATOR_AREAS_UPDATED' ? '/profile' : '/coordinator/dashboard';
      case 'AidNeed':
        return hasId ? `/coordinator/needs/${entityId}` : '/coordinator/needs';
      case 'ResourceOffer':
        return hasId ? `/coordinator/offers/${entityId}` : '/coordinator/offers';
      case 'Allocation':
        return hasId ? `/coordinator/allocations/${entityId}` : '/coordinator/allocations';
      case 'DispatchTask':
        if (DELIVERY_NOTIFICATION_TYPES.has(notificationType)) {
          return hasId ? `/coordinator/deliveries/${entityId}` : '/coordinator/deliveries';
        }
        return hasId ? `/coordinator/dispatch/${entityId}` : '/coordinator/dispatch';
      case 'AuditHistory':
        return '/coordinator/reports';
      default:
        return null;
    }
  }

  if (role === ROLES.PARTNER) {
    switch (normalizedType) {
      case 'PartnerOrganization':
        return '/partner/organization';
      case 'ResourceOffer':
        return hasId ? `/partner/offers/${entityId}` : '/partner/offers';
      case 'Allocation':
        return hasId ? `/partner/allocations/${entityId}` : '/partner/allocations';
      case 'DispatchTask':
        if (notificationType === 'DELIVERY_VERIFIED') {
          return '/partner/contributions';
        }
        return '/partner/allocations';
      default:
        return null;
    }
  }

  if (role === ROLES.VOLUNTEER) {
    if (normalizedType === 'DispatchTask') {
      if (notificationType === 'TASK_REASSIGNED' || !hasId) {
        return '/volunteer/tasks';
      }
      return `/volunteer/tasks/${entityId}`;
    }
    return null;
  }

  return null;
}

export function getSeverityBadgeClass(severity) {
  switch (severity) {
    case 'CRITICAL':
      return 'bg-danger';
    case 'WARNING':
      return 'bg-warning text-dark';
    case 'SUCCESS':
      return 'bg-success';
    case 'INFO':
    default:
      return 'bg-info text-dark';
  }
}

export function formatNotificationTypeLabel(type) {
  if (!type) return '';
  return String(type)
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}
