import { useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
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
import SwapHorizOutlinedIcon from '@mui/icons-material/SwapHorizOutlined';
import PageHeader from '../components/PageHeader';
import RoleNotice from '../components/RoleNotice';
import StatusAlert from '../components/StatusAlert';
import { publishOffer } from '../api/reliefApi';
import { extractApiError } from '../api/axiosClient';
import { useSessionRecords } from '../hooks/useSessionRecords';

const INITIAL_OFFER_FORM = {
  partnerId: '',
  resourceName: '',
  category: '',
  quantityAvailable: '',
  unit: 'units',
  serviceArea: '',
  availableUntil: '',
  notes: '',
};

export default function OffersPage() {
  const { records, addRecord } = useSessionRecords();
  const [form, setForm] = useState(INITIAL_OFFER_FORM);
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const validate = () => {
    const next = {};
    if (!form.resourceName.trim()) next.resourceName = 'Resource or item name is required.';
    if (!form.category.trim()) next.category = 'Category is required.';
    const qty = Number(form.quantityAvailable);
    if (!form.quantityAvailable || !Number.isFinite(qty) || qty <= 0) {
      next.quantityAvailable = 'Enter a positive available quantity.';
    }
    if (!form.unit.trim()) next.unit = 'Unit is required.';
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
        partnerId: form.partnerId.trim() ? Number(form.partnerId.trim()) || form.partnerId.trim() : undefined,
        resourceName: form.resourceName.trim(),
        category: form.category.trim(),
        quantityAvailable: Number(form.quantityAvailable),
        unit: form.unit.trim(),
        serviceArea: form.serviceArea.trim(),
        availableUntil: form.availableUntil || undefined,
        notes: form.notes.trim() || undefined,
      };
      const created = await publishOffer(payload);
      const offerId = created?.id ?? created?.offerId ?? 'Assigned';
      addRecord('offers', {
        id: offerId,
        resourceName: created?.resourceName || payload.resourceName,
        quantityAvailable: created?.quantityAvailable ?? payload.quantityAvailable,
        unit: created?.unit || payload.unit,
        serviceArea: created?.serviceArea || payload.serviceArea,
      });
      setFeedback({
        statusType: 'success',
        httpStatus: 201,
        title: 'Resource offer published',
        message: `Offer "${payload.resourceName}" published (Offer ID: ${offerId}).`,
      });
      setForm(INITIAL_OFFER_FORM);
    } catch (err) {
      const parsed = extractApiError(err, {
        403: 'Only Verified Partners are authorized to publish offers.',
      });
      setFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Failed to publish offer',
        message: parsed.message,
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Publish Resource Offer"
        subtitle="Verified partners submit available relief inventory for coordinator allocation."
        method="POST"
        endpoint="/api/offers"
        roleLabel="Verified Partner"
      />

      <RoleNotice expectedRoles={['VERIFIED_PARTNER']} endpointLabel="POST /api/offers" />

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
                Resource Offer Form
              </Typography>
              <Box component="form" onSubmit={handleSubmit} noValidate aria-label="Publish offer form">
                <Grid container spacing={2.5} sx={{ mt: 0.5 }}>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="offer-resource-name"
                      label="Resource / Item name"
                      required
                      placeholder="e.g., Hygiene Kits"
                      value={form.resourceName}
                      onChange={handleChange('resourceName')}
                      error={Boolean(errors.resourceName)}
                      helperText={errors.resourceName}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="offer-category"
                      label="Category"
                      required
                      placeholder="e.g., Hygiene, Food, Shelter"
                      value={form.category}
                      onChange={handleChange('category')}
                      error={Boolean(errors.category)}
                      helperText={errors.category}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 4 }}>
                    <TextField
                      id="offer-quantity"
                      label="Quantity available"
                      type="number"
                      required
                      inputProps={{ min: 1 }}
                      value={form.quantityAvailable}
                      onChange={handleChange('quantityAvailable')}
                      error={Boolean(errors.quantityAvailable)}
                      helperText={errors.quantityAvailable}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 4 }}>
                    <TextField
                      id="offer-unit"
                      label="Unit"
                      required
                      value={form.unit}
                      onChange={handleChange('unit')}
                      error={Boolean(errors.unit)}
                      helperText={errors.unit}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 4 }}>
                    <TextField
                      id="offer-partner-id"
                      label="Partner ID (optional)"
                      value={form.partnerId}
                      onChange={handleChange('partnerId')}
                      helperText="If required by backend"
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="offer-service-area"
                      label="Service / Pickup area"
                      required
                      placeholder="e.g., Central Depot"
                      value={form.serviceArea}
                      onChange={handleChange('serviceArea')}
                      error={Boolean(errors.serviceArea)}
                      helperText={errors.serviceArea}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <TextField
                      id="offer-available-until"
                      label="Available until"
                      type="date"
                      value={form.availableUntil}
                      onChange={handleChange('availableUntil')}
                      InputLabelProps={{ shrink: true }}
                    />
                  </Grid>
                  <Grid size={{ xs: 12 }}>
                    <TextField
                      id="offer-notes"
                      label="Storage or handling notes"
                      multiline
                      rows={2}
                      value={form.notes}
                      onChange={handleChange('notes')}
                    />
                  </Grid>

                  {records.partners.length > 0 && (
                    <Grid size={{ xs: 12 }}>
                      <Typography variant="caption" color="text.secondary" display="block" sx={{ mb: 0.75 }}>
                        Quick-fill Partner ID from session:
                      </Typography>
                      <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                        {records.partners.map((p, idx) => (
                          <Chip
                            key={`${p.id}-${idx}`}
                            size="small"
                            label={`${p.organizationName} (#${p.id})`}
                            onClick={() => setForm((prev) => ({ ...prev, partnerId: String(p.id) }))}
                            clickable
                          />
                        ))}
                      </Stack>
                    </Grid>
                  )}

                  <Grid size={{ xs: 12 }}>
                    <Stack direction="row" spacing={2} justifyContent="flex-end">
                      <Button
                        type="button"
                        variant="outlined"
                        onClick={() => {
                          setForm(INITIAL_OFFER_FORM);
                          setErrors({});
                        }}
                        disabled={loading}
                      >
                        Reset
                      </Button>
                      <Button type="submit" variant="contained" disabled={loading}>
                        {loading ? 'Publishing...' : 'Publish Offer'}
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
                Published Offers (Session)
              </Typography>
              {records.offers.length === 0 ? (
                <Typography variant="body2" color="text.secondary">
                  No offers published in this session yet.
                </Typography>
              ) : (
                <List dense disablePadding>
                  {records.offers.map((offer, idx) => (
                    <ListItem
                      key={`${offer.id}-${idx}`}
                      divider
                      sx={{ px: 0 }}
                      secondaryAction={
                        <Button
                          component={RouterLink}
                          to={`/allocations?offerId=${encodeURIComponent(offer.id)}`}
                          size="small"
                          startIcon={<SwapHorizOutlinedIcon />}
                        >
                          Allocate
                        </Button>
                      }
                    >
                      <ListItemText
                        primary={`${offer.resourceName} (#${offer.id})`}
                        secondary={`${offer.quantityAvailable} ${offer.unit} • ${offer.serviceArea}`}
                      />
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
