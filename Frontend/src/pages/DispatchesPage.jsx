import { useState } from 'react';
import {
  Box,
  Button,
  Card,
  CardContent,
  Checkbox,
  Chip,
  FormControl,
  FormControlLabel,
  FormHelperText,
  Grid2 as Grid,
  InputLabel,
  List,
  ListItem,
  ListItemText,
  MenuItem,
  Select,
  Stack,
  Tab,
  Tabs,
  TextField,
  Typography,
} from '@mui/material';
import PageHeader from '../components/PageHeader';
import RoleNotice from '../components/RoleNotice';
import StatusAlert from '../components/StatusAlert';
import { confirmDelivery, createDispatch, updateDispatchStatus } from '../api/reliefApi';
import { extractApiError } from '../api/axiosClient';
import { useSessionRecords } from '../hooks/useSessionRecords';

const DISPATCH_STATUSES = ['ASSIGNED', 'EN_ROUTE_PICKUP', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED'];

export default function DispatchesPage() {
  const { records, addRecord } = useSessionRecords();
  const [activeTab, setActiveTab] = useState(0);
  const [feedback, setFeedback] = useState(null);

  // Tab 0: POST /api/dispatches
  const [createForm, setCreateForm] = useState({
    needId: '',
    allocationId: '',
    volunteerId: '',
    pickupLocation: '',
    deliveryLocation: '',
    scheduledAt: '',
    notes: '',
  });
  const [createErrors, setCreateErrors] = useState({});
  const [createLoading, setCreateLoading] = useState(false);

  // Tab 1: PATCH /api/dispatches/{id}/status
  const [statusForm, setStatusForm] = useState({
    dispatchId: '',
    status: 'PICKED_UP',
    remarks: '',
  });
  const [statusErrors, setStatusErrors] = useState({});
  const [statusLoading, setStatusLoading] = useState(false);

  // Tab 2: POST /api/dispatches/{id}/confirm-delivery
  const [confirmForm, setConfirmForm] = useState({
    dispatchId: '',
    recipientName: '',
    deliveredQuantity: '',
    conditionNotes: '',
    acknowledged: true,
  });
  const [confirmErrors, setConfirmErrors] = useState({});
  const [confirmLoading, setConfirmLoading] = useState(false);

  const handleCreateDispatch = async (event) => {
    event.preventDefault();
    setFeedback(null);
    const next = {};
    if (!createForm.needId.trim() && !createForm.allocationId.trim()) {
      next.needId = 'Provide a Need ID or Allocation ID.';
    }
    if (!createForm.volunteerId.trim()) next.volunteerId = 'Assigned Volunteer ID or email is required.';
    if (!createForm.pickupLocation.trim()) next.pickupLocation = 'Pickup location is required.';
    if (!createForm.deliveryLocation.trim()) next.deliveryLocation = 'Delivery location is required.';
    setCreateErrors(next);
    if (Object.keys(next).length > 0) return;

    setCreateLoading(true);
    try {
      const payload = {
        needId: createForm.needId.trim() ? Number(createForm.needId) || createForm.needId.trim() : undefined,
        allocationId: createForm.allocationId.trim()
          ? Number(createForm.allocationId) || createForm.allocationId.trim()
          : undefined,
        volunteerId: Number(createForm.volunteerId) || createForm.volunteerId.trim(),
        pickupLocation: createForm.pickupLocation.trim(),
        deliveryLocation: createForm.deliveryLocation.trim(),
        scheduledAt: createForm.scheduledAt || undefined,
        notes: createForm.notes.trim() || undefined,
      };
      const created = await createDispatch(payload);
      const dispatchId = created?.id ?? created?.dispatchId ?? 'Assigned';
      addRecord('dispatches', {
        id: dispatchId,
        volunteerId: payload.volunteerId,
        deliveryLocation: payload.deliveryLocation,
        status: created?.status || 'ASSIGNED',
      });
      setStatusForm((prev) => ({ ...prev, dispatchId: String(dispatchId) }));
      setConfirmForm((prev) => ({ ...prev, dispatchId: String(dispatchId) }));
      setFeedback({
        statusType: 'success',
        httpStatus: 201,
        title: 'Dispatch task created',
        message: `Created Dispatch #${dispatchId} assigned to volunteer ${payload.volunteerId}.`,
      });
      setCreateForm({
        needId: '',
        allocationId: '',
        volunteerId: '',
        pickupLocation: '',
        deliveryLocation: '',
        scheduledAt: '',
        notes: '',
      });
    } catch (err) {
      const parsed = extractApiError(err, {
        403: 'Only Coordinators can create volunteer dispatch tasks.',
      });
      setFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Failed to create dispatch task',
        message: parsed.message,
      });
    } finally {
      setCreateLoading(false);
    }
  };

  const handleUpdateStatus = async (event) => {
    event.preventDefault();
    setFeedback(null);
    const next = {};
    if (!statusForm.dispatchId.trim()) next.dispatchId = 'Dispatch ID is required.';
    if (!statusForm.status) next.status = 'Status is required.';
    setStatusErrors(next);
    if (Object.keys(next).length > 0) return;

    setStatusLoading(true);
    try {
      const cleanId = statusForm.dispatchId.trim();
      const updated = await updateDispatchStatus(cleanId, {
        status: statusForm.status,
        remarks: statusForm.remarks.trim() || undefined,
      });
      setFeedback({
        statusType: 'success',
        httpStatus: 200,
        title: 'Dispatch status updated',
        message: `Dispatch #${cleanId} updated to ${updated?.status || statusForm.status}.`,
      });
    } catch (err) {
      const parsed = extractApiError(err, {
        403: 'Only the assigned volunteer can update this dispatch status.',
        409: 'Invalid status transition for the current dispatch state.',
      });
      setFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Failed to update status',
        message: parsed.message,
      });
    } finally {
      setStatusLoading(false);
    }
  };

  const handleConfirmDelivery = async (event) => {
    event.preventDefault();
    setFeedback(null);
    const next = {};
    if (!confirmForm.dispatchId.trim()) next.dispatchId = 'Dispatch ID is required.';
    if (!confirmForm.recipientName.trim()) next.recipientName = 'Recipient / community contact name is required.';
    const qty = Number(confirmForm.deliveredQuantity);
    if (!confirmForm.deliveredQuantity || !Number.isFinite(qty) || qty <= 0) {
      next.deliveredQuantity = 'Enter a positive delivered quantity.';
    }
    if (!confirmForm.acknowledged) {
      next.acknowledged = 'Delivery acknowledgement must be checked.';
    }
    setConfirmErrors(next);
    if (Object.keys(next).length > 0) return;

    setConfirmLoading(true);
    try {
      const cleanId = confirmForm.dispatchId.trim();
      await confirmDelivery(cleanId, {
        recipientName: confirmForm.recipientName.trim(),
        deliveredQuantity: Number(confirmForm.deliveredQuantity),
        conditionNotes: confirmForm.conditionNotes.trim() || undefined,
        acknowledged: confirmForm.acknowledged,
      });
      setFeedback({
        statusType: 'success',
        httpStatus: 201,
        title: 'Delivery confirmed',
        message: `Recorded delivery acknowledgement for Dispatch #${cleanId} (${confirmForm.deliveredQuantity} units).`,
      });
      setConfirmForm((prev) => ({
        ...prev,
        recipientName: '',
        deliveredQuantity: '',
        conditionNotes: '',
      }));
    } catch (err) {
      const parsed = extractApiError(err, {
        422: 'Delivery cannot be confirmed in its current state or quantity exceeds dispatch.',
      });
      setFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Delivery confirmation failed',
        message: parsed.message,
      });
    } finally {
      setConfirmLoading(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Volunteer Dispatches & Delivery"
        subtitle="Assign volunteer dispatch tasks, track pickup/transit status, and record delivery acknowledgements."
        method="POST / PATCH"
        endpoint="/api/dispatches"
        roleLabel="Coordinator & Assigned Volunteer"
      />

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
            <Box sx={{ borderBottom: 1, borderColor: 'divider', px: 2 }}>
              <Tabs
                value={activeTab}
                onChange={(_, val) => {
                  setActiveTab(val);
                  setFeedback(null);
                }}
                variant="scrollable"
                scrollButtons="auto"
                aria-label="Dispatch workflow tabs"
              >
                <Tab label="1. Create Dispatch (Coordinator)" id="dispatch-tab-0" />
                <Tab label="2. Update Status (Volunteer)" id="dispatch-tab-1" />
                <Tab label="3. Confirm Delivery" id="dispatch-tab-2" />
              </Tabs>
            </Box>

            <CardContent sx={{ p: { xs: 2.5, sm: 3.5 } }}>
              {activeTab === 0 && (
                <Box component="form" onSubmit={handleCreateDispatch} noValidate aria-label="Create dispatch form">
                  <RoleNotice expectedRoles={['COORDINATOR']} endpointLabel="POST /api/dispatches" />
                  <Grid container spacing={2.5}>
                    <Grid size={{ xs: 12, sm: 6 }}>
                      <TextField
                        id="dispatch-need-id"
                        label="Need ID"
                        value={createForm.needId}
                        onChange={(e) => setCreateForm((p) => ({ ...p, needId: e.target.value }))}
                        error={Boolean(createErrors.needId)}
                        helperText={createErrors.needId || 'Need ID or Allocation ID'}
                      />
                    </Grid>
                    <Grid size={{ xs: 12, sm: 6 }}>
                      <TextField
                        id="dispatch-allocation-id"
                        label="Allocation ID (optional)"
                        value={createForm.allocationId}
                        onChange={(e) => setCreateForm((p) => ({ ...p, allocationId: e.target.value }))}
                      />
                    </Grid>
                    <Grid size={{ xs: 12, sm: 6 }}>
                      <TextField
                        id="dispatch-volunteer-id"
                        label="Assigned Volunteer ID / Email"
                        required
                        value={createForm.volunteerId}
                        onChange={(e) => setCreateForm((p) => ({ ...p, volunteerId: e.target.value }))}
                        error={Boolean(createErrors.volunteerId)}
                        helperText={createErrors.volunteerId}
                      />
                    </Grid>
                    <Grid size={{ xs: 12, sm: 6 }}>
                      <TextField
                        id="dispatch-scheduled-at"
                        label="Scheduled pickup time"
                        type="datetime-local"
                        value={createForm.scheduledAt}
                        onChange={(e) => setCreateForm((p) => ({ ...p, scheduledAt: e.target.value }))}
                        InputLabelProps={{ shrink: true }}
                      />
                    </Grid>
                    <Grid size={{ xs: 12, sm: 6 }}>
                      <TextField
                        id="dispatch-pickup-location"
                        label="Pickup location"
                        required
                        value={createForm.pickupLocation}
                        onChange={(e) => setCreateForm((p) => ({ ...p, pickupLocation: e.target.value }))}
                        error={Boolean(createErrors.pickupLocation)}
                        helperText={createErrors.pickupLocation}
                      />
                    </Grid>
                    <Grid size={{ xs: 12, sm: 6 }}>
                      <TextField
                        id="dispatch-delivery-location"
                        label="Delivery location"
                        required
                        value={createForm.deliveryLocation}
                        onChange={(e) => setCreateForm((p) => ({ ...p, deliveryLocation: e.target.value }))}
                        error={Boolean(createErrors.deliveryLocation)}
                        helperText={createErrors.deliveryLocation}
                      />
                    </Grid>
                    <Grid size={{ xs: 12 }}>
                      <TextField
                        id="dispatch-notes"
                        label="Dispatch instructions"
                        multiline
                        rows={2}
                        value={createForm.notes}
                        onChange={(e) => setCreateForm((p) => ({ ...p, notes: e.target.value }))}
                      />
                    </Grid>
                    <Grid size={{ xs: 12 }}>
                      <Stack direction="row" justifyContent="flex-end">
                        <Button type="submit" variant="contained" disabled={createLoading}>
                          {createLoading ? 'Creating...' : 'Create Dispatch Task'}
                        </Button>
                      </Stack>
                    </Grid>
                  </Grid>
                </Box>
              )}

              {activeTab === 1 && (
                <Box component="form" onSubmit={handleUpdateStatus} noValidate aria-label="Update dispatch status form">
                  <RoleNotice expectedRoles={['VOLUNTEER']} endpointLabel="PATCH /api/dispatches/{id}/status" />
                  <Stack spacing={2.5}>
                    <TextField
                      id="status-dispatch-id"
                      label="Dispatch ID"
                      required
                      value={statusForm.dispatchId}
                      onChange={(e) => setStatusForm((p) => ({ ...p, dispatchId: e.target.value }))}
                      error={Boolean(statusErrors.dispatchId)}
                      helperText={statusErrors.dispatchId || 'Path parameter {id}'}
                    />
                    <FormControl fullWidth required error={Boolean(statusErrors.status)}>
                      <InputLabel id="dispatch-status-label">Pickup / Delivery Status</InputLabel>
                      <Select
                        labelId="dispatch-status-label"
                        id="dispatch-status-select"
                        value={statusForm.status}
                        label="Pickup / Delivery Status"
                        onChange={(e) => setStatusForm((p) => ({ ...p, status: e.target.value }))}
                      >
                        {DISPATCH_STATUSES.map((st) => (
                          <MenuItem key={st} value={st}>
                            {st}
                          </MenuItem>
                        ))}
                      </Select>
                      <FormHelperText>{statusErrors.status}</FormHelperText>
                    </FormControl>
                    <TextField
                      id="status-remarks"
                      label="Transit / Status remarks"
                      multiline
                      rows={2}
                      value={statusForm.remarks}
                      onChange={(e) => setStatusForm((p) => ({ ...p, remarks: e.target.value }))}
                    />
                    <Stack direction="row" justifyContent="flex-end">
                      <Button type="submit" variant="contained" disabled={statusLoading}>
                        {statusLoading ? 'Updating...' : 'Update Status'}
                      </Button>
                    </Stack>
                  </Stack>
                </Box>
              )}

              {activeTab === 2 && (
                <Box component="form" onSubmit={handleConfirmDelivery} noValidate aria-label="Confirm delivery form">
                  <RoleNotice
                    expectedRoles={['VOLUNTEER', 'COORDINATOR']}
                    endpointLabel="POST /api/dispatches/{id}/confirm-delivery"
                  />
                  <Stack spacing={2.5}>
                    <Grid container spacing={2}>
                      <Grid size={{ xs: 12, sm: 4 }}>
                        <TextField
                          id="confirm-dispatch-id"
                          label="Dispatch ID"
                          required
                          value={confirmForm.dispatchId}
                          onChange={(e) => setConfirmForm((p) => ({ ...p, dispatchId: e.target.value }))}
                          error={Boolean(confirmErrors.dispatchId)}
                          helperText={confirmErrors.dispatchId}
                        />
                      </Grid>
                      <Grid size={{ xs: 12, sm: 4 }}>
                        <TextField
                          id="confirm-recipient"
                          label="Recipient name"
                          required
                          value={confirmForm.recipientName}
                          onChange={(e) => setConfirmForm((p) => ({ ...p, recipientName: e.target.value }))}
                          error={Boolean(confirmErrors.recipientName)}
                          helperText={confirmErrors.recipientName}
                        />
                      </Grid>
                      <Grid size={{ xs: 12, sm: 4 }}>
                        <TextField
                          id="confirm-qty"
                          label="Delivered quantity"
                          type="number"
                          required
                          inputProps={{ min: 1 }}
                          value={confirmForm.deliveredQuantity}
                          onChange={(e) => setConfirmForm((p) => ({ ...p, deliveredQuantity: e.target.value }))}
                          error={Boolean(confirmErrors.deliveredQuantity)}
                          helperText={confirmErrors.deliveredQuantity}
                        />
                      </Grid>
                    </Grid>
                    <TextField
                      id="confirm-notes"
                      label="Delivery condition & remarks"
                      multiline
                      rows={2}
                      value={confirmForm.conditionNotes}
                      onChange={(e) => setConfirmForm((p) => ({ ...p, conditionNotes: e.target.value }))}
                    />
                    <Box>
                      <FormControlLabel
                        control={
                          <Checkbox
                            checked={confirmForm.acknowledged}
                            onChange={(e) => setConfirmForm((p) => ({ ...p, acknowledged: e.target.checked }))}
                          />
                        }
                        label="I acknowledge that the relief goods were handed over and verified on site."
                      />
                      {confirmErrors.acknowledged && (
                        <Typography variant="caption" color="error" display="block">
                          {confirmErrors.acknowledged}
                        </Typography>
                      )}
                    </Box>
                    <Stack direction="row" justifyContent="flex-end">
                      <Button type="submit" variant="contained" color="success" disabled={confirmLoading}>
                        {confirmLoading ? 'Recording...' : 'Confirm Delivery'}
                      </Button>
                    </Stack>
                  </Stack>
                </Box>
              )}
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, lg: 4 }}>
          <Card>
            <CardContent>
              <Typography variant="h6" component="h2" gutterBottom>
                Session Dispatches
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
                Click any dispatch ID to load it into the status or delivery confirmation form.
              </Typography>
              {records.dispatches.length === 0 ? (
                <Typography variant="body2" color="text.secondary">
                  No dispatches created in this session yet.
                </Typography>
              ) : (
                <List dense disablePadding>
                  {records.dispatches.map((d, idx) => (
                    <ListItem key={`${d.id}-${idx}`} divider sx={{ px: 0 }}>
                      <ListItemText
                        primary={`Dispatch #${d.id} → ${d.deliveryLocation}`}
                        secondary={`Volunteer: ${d.volunteerId}`}
                      />
                      <Chip
                        size="small"
                        label="Use ID"
                        clickable
                        onClick={() => {
                          setStatusForm((p) => ({ ...p, dispatchId: String(d.id) }));
                          setConfirmForm((p) => ({ ...p, dispatchId: String(d.id) }));
                        }}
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
