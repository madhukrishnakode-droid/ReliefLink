import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  FormControl,
  FormHelperText,
  Grid2 as Grid,
  InputLabel,
  List,
  ListItem,
  ListItemText,
  MenuItem,
  Select,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import PageHeader from '../components/PageHeader';
import RoleNotice from '../components/RoleNotice';
import StatusAlert from '../components/StatusAlert';
import { allocateOfferToNeed, searchNeeds } from '../api/reliefApi';
import { extractApiError } from '../api/axiosClient';
import { useSessionRecords } from '../hooks/useSessionRecords';

export default function AllocationsPage() {
  const [searchParams] = useSearchParams();
  const { records, addRecord } = useSessionRecords();

  const [openNeeds, setOpenNeeds] = useState([]);
  const [needId, setNeedId] = useState(() => searchParams.get('needId') || '');
  const [offerId, setOfferId] = useState(() => searchParams.get('offerId') || '');
  const [quantity, setQuantity] = useState('');
  const [notes, setNotes] = useState('');
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);
  const [feedback, setFeedback] = useState(null);

  useEffect(() => {
    let active = true;
    async function loadNeedsForPicker() {
      try {
        const data = await searchNeeds({ status: 'OPEN', area: '', page: 0 });
        if (!active) return;
        const list = Array.isArray(data)
          ? data
          : Array.isArray(data?.content)
            ? data.content
            : Array.isArray(data?.items)
              ? data.items
              : [];
        setOpenNeeds(list);
      } catch {
        // Manual Need ID input remains available
      }
    }
    loadNeedsForPicker();
    return () => {
      active = false;
    };
  }, []);

  const validate = () => {
    const next = {};
    if (!String(needId).trim()) next.needId = 'Target Need ID is required.';
    if (!String(offerId).trim()) next.offerId = 'Source Offer ID is required.';
    const qty = Number(quantity);
    if (!quantity || !Number.isFinite(qty) || qty <= 0) {
      next.quantity = 'Enter a positive allocation quantity.';
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setFeedback(null);
    if (!validate()) return;

    setLoading(true);
    try {
      const cleanNeedId = String(needId).trim();
      const parsedOfferId = Number(String(offerId).trim()) || String(offerId).trim();
      const payload = {
        offerId: parsedOfferId,
        quantity: Number(quantity),
        allocatedQuantity: Number(quantity),
        notes: notes.trim() || undefined,
      };
      const created = await allocateOfferToNeed(cleanNeedId, payload);
      const allocationId = created?.id ?? created?.allocationId ?? 'Assigned';
      addRecord('allocations', {
        id: allocationId,
        needId: cleanNeedId,
        offerId: parsedOfferId,
        quantity: Number(quantity),
      });
      setFeedback({
        statusType: 'success',
        httpStatus: 201,
        title: 'Allocation recorded',
        message: `Allocated ${quantity} units from Offer #${parsedOfferId} to Need #${cleanNeedId} (Allocation ID: ${allocationId}).`,
      });
      setQuantity('');
      setNotes('');
    } catch (err) {
      const parsed = extractApiError(err, {
        409: 'Allocation conflict — insufficient offer stock or duplicate allocation.',
        422: 'Unprocessable allocation — quantity exceeds remaining need or offer constraints.',
      });
      setFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Allocation failed',
        message: parsed.message,
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Allocate Offer Quantity"
        subtitle="Match available partner resource offers to open community needs."
        method="POST"
        endpoint="/api/needs/{id}/allocations"
        roleLabel="Coordinator"
      />

      <RoleNotice expectedRoles={['COORDINATOR']} endpointLabel="POST /api/needs/{id}/allocations" />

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
                Allocation Assignment Form
              </Typography>
              <Box component="form" onSubmit={handleSubmit} noValidate aria-label="Allocate offer form">
                <Stack spacing={2.5} sx={{ mt: 1 }}>
                  {openNeeds.length > 0 && (
                    <FormControl fullWidth>
                      <InputLabel id="allocation-need-select-label">Select Open Need (optional helper)</InputLabel>
                      <Select
                        labelId="allocation-need-select-label"
                        id="allocation-need-select"
                        value={openNeeds.some((n) => String(n.id ?? n.needId) === String(needId)) ? String(needId) : ''}
                        label="Select Open Need (optional helper)"
                        onChange={(e) => {
                          setNeedId(e.target.value);
                          setErrors((prev) => ({ ...prev, needId: '' }));
                        }}
                      >
                        {openNeeds.map((n, idx) => {
                          const id = n.id ?? n.needId ?? idx + 1;
                          return (
                            <MenuItem key={id} value={String(id)}>
                              #{id} — {n.title || n.itemName || 'Need'} ({n.area || 'N/A'})
                            </MenuItem>
                          );
                        })}
                      </Select>
                      <FormHelperText>
                        Loaded from GET /api/needs?status=OPEN. You can also enter a Need ID manually below.
                      </FormHelperText>
                    </FormControl>
                  )}

                  <Grid container spacing={2}>
                    <Grid size={{ xs: 12, sm: 4 }}>
                      <TextField
                        id="allocation-need-id"
                        label="Need ID"
                        required
                        value={needId}
                        onChange={(e) => {
                          setNeedId(e.target.value);
                          setErrors((prev) => ({ ...prev, needId: '' }));
                        }}
                        error={Boolean(errors.needId)}
                        helperText={errors.needId || 'Path parameter {id}'}
                      />
                    </Grid>
                    <Grid size={{ xs: 12, sm: 4 }}>
                      <TextField
                        id="allocation-offer-id"
                        label="Offer ID"
                        required
                        value={offerId}
                        onChange={(e) => {
                          setOfferId(e.target.value);
                          setErrors((prev) => ({ ...prev, offerId: '' }));
                        }}
                        error={Boolean(errors.offerId)}
                        helperText={errors.offerId}
                      />
                    </Grid>
                    <Grid size={{ xs: 12, sm: 4 }}>
                      <TextField
                        id="allocation-quantity"
                        label="Quantity to allocate"
                        type="number"
                        required
                        inputProps={{ min: 1 }}
                        value={quantity}
                        onChange={(e) => {
                          setQuantity(e.target.value);
                          setErrors((prev) => ({ ...prev, quantity: '' }));
                        }}
                        error={Boolean(errors.quantity)}
                        helperText={errors.quantity}
                      />
                    </Grid>
                  </Grid>

                  {records.offers.length > 0 && (
                    <Box>
                      <Typography variant="caption" color="text.secondary" display="block" sx={{ mb: 0.75 }}>
                        Quick-fill Offer ID from session:
                      </Typography>
                      <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                        {records.offers.map((offer, idx) => (
                          <Chip
                            key={`${offer.id}-${idx}`}
                            size="small"
                            label={`#${offer.id}: ${offer.resourceName} (${offer.quantityAvailable} ${offer.unit})`}
                            onClick={() => {
                              setOfferId(String(offer.id));
                              setErrors((prev) => ({ ...prev, offerId: '' }));
                            }}
                            clickable
                          />
                        ))}
                      </Stack>
                    </Box>
                  )}

                  <TextField
                    id="allocation-notes"
                    label="Allocation notes"
                    multiline
                    rows={2}
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                  />

                  <Stack direction="row" spacing={2} justifyContent="flex-end">
                    <Button type="submit" variant="contained" disabled={loading}>
                      {loading ? 'Allocating...' : 'Allocate Quantity'}
                    </Button>
                  </Stack>
                </Stack>
              </Box>
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, lg: 4 }}>
          <Card>
            <CardContent>
              <Typography variant="h6" component="h2" gutterBottom>
                Recent Allocations (Session)
              </Typography>
              {records.allocations.length === 0 ? (
                <Typography variant="body2" color="text.secondary">
                  No allocations created during this session yet.
                </Typography>
              ) : (
                <List dense disablePadding>
                  {records.allocations.map((alloc, idx) => (
                    <ListItem key={`${alloc.id}-${idx}`} divider sx={{ px: 0 }}>
                      <ListItemText
                        primary={`Allocation #${alloc.id} • Qty: ${alloc.quantity}`}
                        secondary={`Need #${alloc.needId} ← Offer #${alloc.offerId}`}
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
