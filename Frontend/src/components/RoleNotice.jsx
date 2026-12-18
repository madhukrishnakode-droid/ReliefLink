import { Alert } from '@mui/material';
import { formatRoleLabel, useAuth } from '../context/AuthContext';

export default function RoleNotice({ expectedRoles, endpointLabel }) {
  const { user, hasRole } = useAuth();

  if (!user || hasRole(expectedRoles)) {
    return null;
  }

  const expectedText = expectedRoles.map(formatRoleLabel).join(' or ');

  return (
    <Alert severity="warning" sx={{ mb: 2.5 }} role="status">
      <strong>Role Notice:</strong> You are signed in as{' '}
      <strong>{formatRoleLabel(user.role)}</strong>. The <code>{endpointLabel}</code> endpoint is
      designed for <strong>{expectedText}</strong> and may return <code>403 Forbidden</code> for
      other roles.
    </Alert>
  );
}
