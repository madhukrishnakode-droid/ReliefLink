import { Alert, AlertTitle, Chip, Stack } from '@mui/material';

export default function StatusAlert({ statusType, title, message, httpStatus, onClose }) {
  if (!message) return null;

  const severity = statusType === 'success' ? 'success' : statusType === 'warning' ? 'warning' : 'error';

  return (
    <Alert
      severity={severity}
      onClose={onClose}
      role="alert"
      aria-live="polite"
      sx={{ mb: 2.5 }}
    >
      <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap" sx={{ mb: title ? 0.5 : 0 }}>
        {title && <AlertTitle sx={{ mb: 0 }}>{title}</AlertTitle>}
        {httpStatus && (
          <Chip
            size="small"
            label={`HTTP ${httpStatus}`}
            color={severity}
            variant="outlined"
            sx={{ fontWeight: 600 }}
          />
        )}
      </Stack>
      {message}
    </Alert>
  );
}
