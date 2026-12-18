import { useState } from 'react';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Grid2 as Grid,
  List,
  ListItem,
  ListItemText,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import PageHeader from '../components/PageHeader';
import RoleNotice from '../components/RoleNotice';
import StatusAlert from '../components/StatusAlert';
import { registerPartner } from '../api/reliefApi';
import { extractApiError } from '../api/axiosClient';
import { useSessionRecords } from '../hooks/useSessionRecords';

const INITIAL_FORM = {
  organizationName: '',
  contactName: '',
  contactEmail: '',
  contactPhone: '',
  serviceArea: '',
  registrationNumber: '',
  capabilities: '',
  address: '',
};

export default function PartnersPage() {
  const { records, addRecord } = useSessionRecords();
  const [form, setForm] = useState(INITIAL_FORM);
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const validate = () => {
    const next = {};
    if (!form.organizationName.trim()) next.organizationName = 'Organization name is required.';
    if (!form.contactName.trim()) next.contactName = 'Primary contact name is required.';
    if (!form.contactEmail.trim()) {
      next.contactEmail = 'Contact email is required.';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.contactEmail.trim())) {
      next.contactEmail = 'Enter a valid email address.';
    }
    if (!form.contactPhone.trim()) next.contactPhone = 'Contact phone is required.';
    if (!form.serviceArea.trim()) next.serviceArea = 'Service area is required.';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleChange = (field) => (event) => {
    setForm((prev) => ({ ...prev, [field]: event.target.value }));
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: '' }));
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFeedback(null);
    if (!validate()) return;

    setLoading(true);
    try {
      const payload = {
        organizationName: form.organizationName.trim(),
        contactName: form.contactName.trim(),
        contactEmail: form.contactEmail.trim(),
        contactPhone: form.contactPhone.trim(),
        serviceArea: form.serviceArea.trim(),
        registrationNumber: form.registrationNumber.trim() || undefined,
        capabilities: form.capabilities.trim() || undefined,
        address: form.address.trim() || undefined,
      };
      const created = await registerPartner(payload);
      const partnerId = created?.id ?? created?.partnerId ?? 'Assigned by server';
      addRecord('partners', {
        id: partnerId,
        organizationName: created?.organizationName || payload.organizationName,
        serviceArea: created?.serviceArea || payload.serviceArea,
        status: created?.status || 'PENDING_VERIFICATION',
      });
      setFeedback({
        statusType: 'success',
        httpStatus: 201,
        title: 'Partner profile registered',
        message: `Registered "${payload.organizationName}" (Partner ID: ${partnerId}).`,
      });
      setForm(INITIAL_FORM);
    } catch (err) {
      const parsed = extractApiError(err, {
        400: 'Invalid partner application fields.',
      });
      setFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Partner registration failed',
        message: parsed.message,
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Partner Profile Registration"
        subtitle="Register an NGO, supplier, or community organization as a ReliefLink partner applicant."
        method="POST"
        endpoint="/api/partners"
        roleLabel="Partner Applicant"
      />

      <RoleNotice expectedRoles={['PARTNER_APPLICANT', 'VERIFIED_PARTNER']} endpointLabel="POST /api/partners" />

      {feedback && (
        <StatusAlert
          statusType={feedback.statusType}
          httpStatus={feedback.httpStatus}
          title={feedback.title}
          message={feedback.message}
          onClose={() => setFeedback(null)}
        />
      )}

      <Grid container spacing={3}>
        <Grid size={{ xs: 12, lg: 8 }}>
          <Card>
            <CardContent sx={{ p: { xs: 2.5, sm: 3.5 } }}>
              <Typography variant="h6" component="h2" gutterBottom>
                Partner Application Form
              </Typography>
              <Box component="form" onSubmit={handleSubmit} noValidate aria-label="Partner registration form">
                <Grid container spacing={2.5} sx={{ mt: 0.5 }}>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="partner-org-name"
                      label="Organization name"
                      required
                      value={form.organizationName}
                      onChange={handleChange('organizationName')}
                      error={Boolean(errors.organizationName)}
                      helperText={errors.organizationName}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="partner-reg-number"
                      label="Registration / License ID"
                      value={form.registrationNumber}
                      onChange={handleChange('registrationNumber')}
                      helperText="Optional charity or business registration number"
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="partner-contact-name"
                      label="Primary contact name"
                      required
                      value={form.contactName}
                      onChange={handleChange('contactName')}
                      error={Boolean(errors.contactName)}
                      helperText={errors.contactName}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="partner-contact-email"
                      label="Contact email"
                      type="email"
                      required
                      value={form.contactEmail}
                      onChange={handleChange('contactEmail')}
                      error={Boolean(errors.contactEmail)}
                      helperText={errors.contactEmail}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="partner-contact-phone"
                      label="Contact phone"
                      type="tel"
                      required
                      value={form.contactPhone}
                      onChange={handleChange('contactPhone')}
                      error={Boolean(errors.contactPhone)}
                      helperText={errors.contactPhone}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="partner-service-area"
                      label="Primary service area"
                      required
                      placeholder="e.g., North District"
                      value={form.serviceArea}
                      onChange={handleChange('serviceArea')}
                      error={Boolean(errors.serviceArea)}
                      helperText={errors.serviceArea}
                    />
                  </Grid>
                  <Grid size={{ xs: 12 }}>
                    <TextField
                      id="partner-capabilities"
                      label="Resource capabilities"
                      placeholder="e.g., Drinking water, dry rations, first-aid kits"
                      value={form.capabilities}
                      onChange={handleChange('capabilities')}
                    />
                  </Grid>
                  <Grid size={{ xs: 12 }}>
                    <TextField
                      id="partner-address"
                      label="Warehouse / Office address"
                      multiline
                      rows={2}
                      value={form.address}
                      onChange={handleChange('address')}
                    />
                  </Grid>
                  <Grid size={{ xs: 12 }}>
                    <Stack direction="row" spacing={2} justifyContent="flex-end">
                      <Button
                        type="button"
                        variant="outlined"
                        onClick={() => {
                          setForm(INITIAL_FORM);
                          setErrors({});
                        }}
                        disabled={loading}
                      >
                        Reset
                      </Button>
                      <Button type="submit" variant="contained" disabled={loading}>
                        {loading ? 'Submitting...' : 'Register Partner'}
                      </Button>
                    </Stack>
                  </Grid>
                </Grid>
              </Box>
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, lg: 4 }}>
          <Card>
            <CardContent>
              <Typography variant="h6" component="h2" gutterBottom>
                Recently Registered (Session)
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
                Partner profiles submitted during this session are listed here for quick reference.
              </Typography>
              {records.partners.length === 0 ? (
                <Typography variant="body2" color="text.secondary">
                  No partner profiles submitted in this session yet.
                </Typography>
              ) : (
                <List dense disablePadding>
                  {records.partners.map((partner, idx) => (
                    <ListItem key={`${partner.id}-${idx}`} divider sx={{ px: 0 }}>
                      <ListItemText
                        primary={partner.organizationName}
                        secondary={`ID: ${partner.id} • Area: ${partner.serviceArea}`}
                      />
                      <Chip size="small" label={partner.status} variant="outlined" />
                    </ListItem>
                  ))}
                </List>
              )}
            </CardContent>
          </Card>
        </Grid>
      </Grid>
    </Box>
  );
}
