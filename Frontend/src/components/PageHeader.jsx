import { Box, Chip, Stack, Typography } from '@mui/material';

export default function PageHeader({ title, subtitle, method, endpoint, roleLabel, action }) {
  return (
    <Box
      sx={{
        mb: 3,
        display: 'flex',
        flexDirection: { xs: 'column', sm: 'row' },
        justifyContent: 'space-between',
        alignItems: { xs: 'flex-start', sm: 'center' },
        gap: 2,
      }}
    >
      <Box>
        <Typography variant="h4" component="h1" gutterBottom sx={{ fontSize: { xs: '1.5rem', md: '1.875rem' } }}>
          {title}
        </Typography>
        {subtitle && (
          <Typography variant="body1" color="text.secondary" sx={{ mb: 1 }}>
            {subtitle}
          </Typography>
        )}
        {(endpoint || roleLabel) && (
          <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
            {method && endpoint && (
              <Chip
                size="small"
                color="primary"
                variant="outlined"
                label={`${method} ${endpoint}`}
                sx={{ fontFamily: 'monospace', fontWeight: 600 }}
              />
            )}
            {roleLabel && (
              <Chip
                size="small"
                color="secondary"
                variant="outlined"
                label={`Role: ${roleLabel}`}
              />
            )}
          </Stack>
        )}
      </Box>
      {action && <Box>{action}</Box>}
    </Box>
  );
}
