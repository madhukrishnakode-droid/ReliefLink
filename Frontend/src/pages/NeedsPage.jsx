import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  FormHelperText,
  Grid2 as Grid,
  InputLabel,
  MenuItem,
  Pagination,
  Select,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import SearchIcon from '@mui/icons-material/Search';
import SwapHorizOutlinedIcon from '@mui/icons-material/SwapHorizOutlined';
import PageHeader from '../components/PageHeader';
import RoleNotice from '../components/RoleNotice';
import StatusAlert from '../components/StatusAlert';
import { createNeed, searchNeeds } from '../api/reliefApi';
import { extractApiError } from '../api/axiosClient';

const STATUS_FILTERS = ['OPEN', 'PARTIALLY_ALLOCATED', 'ALLOCATED', 'FULFILLED', 'CLOSED', ''];
const URGENCY_OPTIONS = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

const INITIAL_NEED_FORM = {
  title: '',
  category: '',
  area: '',
  quantityRequired: '',
  unit: 'units',
  urgency: 'HIGH',
  description: '',
};

function normalizeNeedsResponse(data) {
  if (!data) return { items: [], totalPages: 1, totalElements: 0 };
  if (Array.isArray(data)) {
    return { items: data, totalPages: 1, totalElements: data.length };
  }
  const items = Array.isArray(data.content)
    ? data.content
    : Array.isArray(data.items)
      ? data.items
      : Array.isArray(data.needs)
        ? data.needs
        : [];
  const totalPages = typeof data.totalPages === 'number' && data.totalPages > 0 ? data.totalPages : 1;
  const totalElements = typeof data.totalElements === 'number' ? data.totalElements : items.length;
  return { items, totalPages, totalElements };
}

export default function NeedsPage() {
  const navigate = useNavigate();

  const [filters, setFilters] = useState({ status: 'OPEN', area: '', page: 0 });
  const [needsData, setNeedsData] = useState({ items: [], totalPages: 1, totalElements: 0 });
  const [listLoading, setListLoading] = useState(false);
  const [listFeedback, setListFeedback] = useState(null);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [form, setForm] = useState(INITIAL_NEED_FORM);
  const [formErrors, setFormErrors] = useState({});
  const [createLoading, setCreateLoading] = useState(false);
  const [createFeedback, setCreateFeedback] = useState(null);

  const fetchNeeds = useCallback(async (queryParams) => {
    setListLoading(true);
    setListFeedback(null);
    try {
      const data = await searchNeeds(queryParams);
      setNeedsData(normalizeNeedsResponse(data));
    } catch (err) {
      const parsed = extractApiError(err);
      setListFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Failed to load community needs',
        message: parsed.message,
      });
    } finally {
      setListLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchNeeds(filters);
  }, [fetchNeeds, filters]);

  const handleSearchSubmit = (event) => {
    event.preventDefault();
    setFilters((prev) => ({ ...prev, page: 0 }));
  };

  const validateForm = () => {
    const next = {};
    if (!form.title.trim()) next.title = 'Need title or item name is required.';
    if (!form.category.trim()) next.category = 'Category is required.';
    if (!form.area.trim()) next.area = 'Area / locality is required.';
    const qty = Number(form.quantityRequired);
    if (!form.quantityRequired || !Number.isFinite(qty) || qty <= 0) {
      next.quantityRequired = 'Enter a positive quantity greater than 0.';
    }
    if (!form.unit.trim()) next.unit = 'Unit is required.';
    setFormErrors(next);
    return Object.keys(next).length === 0;
  };

  const handleCreateSubmit = async (event) => {
    event.preventDefault();
    setCreateFeedback(null);
    if (!validateForm()) return;

    setCreateLoading(true);
    try {
      const payload = {
        title: form.title.trim(),
        category: form.category.trim(),
        area: form.area.trim(),
        quantityRequired: Number(form.quantityRequired),
        unit: form.unit.trim(),
        urgency: form.urgency,
        description: form.description.trim() || undefined,
      };
      const created = await createNeed(payload);
      setDialogOpen(false);
      setForm(INITIAL_NEED_FORM);
      setListFeedback({
        statusType: 'success',
        httpStatus: 201,
        title: 'Community need created',
        message: `Need "${created?.title || payload.title}" created (ID: ${created?.id ?? 'assigned'}).`,
      });
      fetchNeeds(filters);
    } catch (err) {
      const parsed = extractApiError(err, {
        403: 'Only Coordinators can create community needs.',
      });
      setCreateFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Could not create need',
        message: parsed.message,
      });
    } finally {
      setCreateLoading(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Community Needs"
        subtitle="Create urgent relief requests and search open needs by status and area."
        method="GET / POST"
        endpoint="/api/needs"
        roleLabel="Coordinator"
        action={
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => {
              setCreateFeedback(null);
              setDialogOpen(true);
            }}
          >
            Create Need
          </Button>
        }
      />

      <RoleNotice expectedRoles={['COORDINATOR']} endpointLabel="POST /api/needs" />

      {listFeedback && (
        <StatusAlert
          statusType={listFeedback.statusType}
          httpStatus={listFeedback.httpStatus}
          title={listFeedback.title}
          message={listFeedback.message}
          onClose={() => setListFeedback(null)}
        />
      )}

      <Card sx={{ mb: 3 }}>
        <CardContent>
          <Box component="form" onSubmit={handleSearchSubmit} aria-label="Search needs form">
            <Grid container spacing={2} alignItems="center">
              <Grid size={{ xs: 12, sm: 4 }}>
                <FormControl fullWidth size="small">
                  <InputLabel id="needs-status-filter-label">Status</InputLabel>
                  <Select
                    labelId="needs-status-filter-label"
                    id="needs-status-filter"
                    value={filters.status}
                    label="Status"
                    onChange={(e) => setFilters((prev) => ({ ...prev, status: e.target.value, page: 0 }))}
                  >
                    {STATUS_FILTERS.map((st) => (
                      <MenuItem key={st || 'ALL'} value={st}>
                        {st || 'All Statuses'}
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>
              </Grid>
              <Grid size={{ xs: 12, sm: 5 }}>
                <TextField
                  id="needs-area-filter"
                  label="Area / District"
                  size="small"
                  placeholder="Filter by area (e.g., North District)"
                  value={filters.area}
                  onChange={(e) => setFilters((prev) => ({ ...prev, area: e.target.value }))}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 3 }}>
                <Button
                  type="submit"
                  variant="outlined"
                  startIcon={<SearchIcon />}
                  fullWidth
                  disabled={listLoading}
                >
                  {listLoading ? 'Searching...' : 'Search Needs'}
                </Button>
              </Grid>
            </Grid>
          </Box>
        </CardContent>
      </Card>

      <Card>
        <CardContent>
          <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
            <Typography variant="h6" component="h2">
              Needs Directory
            </Typography>
            <Typography variant="body2" color="text.secondary">
              {needsData.totalElements} record(s)
            </Typography>
          </Stack>

          <TableContainer>
            <Table aria-label="Community needs table">
              <TableHead>
                <TableRow>
                  <TableCell>ID</TableCell>
                  <TableCell>Title / Item</TableCell>
                  <TableCell>Category</TableCell>
                  <TableCell>Area</TableCell>
                  <TableCell align="right">Quantity</TableCell>
                  <TableCell>Urgency</TableCell>
                  <TableCell>Status</TableCell>
                  <TableCell align="right">Actions</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {needsData.items.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={8} align="center" sx={{ py: 4 }}>
                      <Typography variant="body2" color="text.secondary">
                        {listLoading ? 'Loading needs...' : 'No needs matched your current filter.'}
                      </Typography>
                    </TableCell>
                  </TableRow>
                ) : (
                  needsData.items.map((need, idx) => {
                    const id = need.id ?? need.needId ?? idx + 1;
                    const qty = need.quantityRequired ?? need.quantity ?? '—';
                    const remaining = need.remainingQuantity ?? need.quantityRemaining;
                    return (
                      <TableRow key={id} hover>
                        <TableCell>{id}</TableCell>
                        <TableCell>
                          <Typography variant="body2" fontWeight={600}>
                            {need.title || need.itemName || 'Relief Need'}
                          </Typography>
                          {need.description && (
                            <Typography variant="caption" color="text.secondary">
                              {need.description}
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell>{need.category || '—'}</TableCell>
                        <TableCell>{need.area || '—'}</TableCell>
                        <TableCell align="right">
                          {qty} {need.unit || ''}
                          {remaining !== undefined && (
                            <Typography variant="caption" display="block" color="text.secondary">
                              Remaining: {remaining}
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell>
                          <Chip
                            size="small"
                            label={need.urgency || 'NORMAL'}
                            color={need.urgency === 'CRITICAL' ? 'error' : need.urgency === 'HIGH' ? 'warning' : 'default'}
                            variant="outlined"
                          />
                        </TableCell>
                        <TableCell>
                          <Chip
                            size="small"
                            label={need.status || 'OPEN'}
                            color={need.status === 'FULFILLED' ? 'success' : 'primary'}
                          />
                        </TableCell>
                        <TableCell align="right">
                          <Button
                            size="small"
                            startIcon={<SwapHorizOutlinedIcon />}
                            onClick={() => navigate(`/allocations?needId=${encodeURIComponent(id)}`)}
                          >
                            Allocate
                          </Button>
                        </TableCell>
                      </TableRow>
                    );
                  })
                )}
              </TableBody>
            </Table>
          </TableContainer>

          <Stack direction="row" justifyContent="center" sx={{ mt: 2.5 }}>
            <Pagination
              count={needsData.totalPages}
              page={filters.page + 1}
              onChange={(_, pageNum) => setFilters((prev) => ({ ...prev, page: pageNum - 1 }))}
              color="primary"
              aria-label="Needs pages"
            />
          </Stack>
        </CardContent>
      </Card>

      <Dialog
        open={dialogOpen}
        onClose={() => !createLoading && setDialogOpen(false)}
        fullWidth
        maxWidth="sm"
        aria-labelledby="create-need-dialog-title"
      >
        <DialogTitle id="create-need-dialog-title">Create Community Need</DialogTitle>
        <Box component="form" onSubmit={handleCreateSubmit} noValidate>
          <DialogContent dividers>
            {createFeedback && (
              <StatusAlert
                statusType={createFeedback.statusType}
                httpStatus={createFeedback.httpStatus}
                title={createFeedback.title}
                message={createFeedback.message}
                onClose={() => setCreateFeedback(null)}
              />
            )}

            <Stack spacing={2.5}>
              <TextField
                id="need-title"
                label="Need title / Resource item"
                required
                placeholder="e.g., Bottled Drinking Water"
                value={form.title}
                onChange={(e) => setForm((p) => ({ ...p, title: e.target.value }))}
                error={Boolean(formErrors.title)}
                helperText={formErrors.title}
              />
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    id="need-category"
                    label="Category"
                    required
                    placeholder="e.g., Water, Food, Medical"
                    value={form.category}
                    onChange={(e) => setForm((p) => ({ ...p, category: e.target.value }))}
                    error={Boolean(formErrors.category)}
                    helperText={formErrors.category}
                  />
                </Grid>
                <Grid size={{ xs: 12, sm: 6 }}>
                  <TextField
                    id="need-area"
                    label="Target area"
                    required
                    placeholder="e.g., East Ward 4"
                    value={form.area}
                    onChange={(e) => setForm((p) => ({ ...p, area: e.target.value }))}
                    error={Boolean(formErrors.area)}
                    helperText={formErrors.area}
                  />
                </Grid>
              </Grid>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, sm: 4 }}>
                  <TextField
                    id="need-qty"
                    label="Quantity required"
                    type="number"
                    required
                    inputProps={{ min: 1 }}
                    value={form.quantityRequired}
                    onChange={(e) => setForm((p) => ({ ...p, quantityRequired: e.target.value }))}
                    error={Boolean(formErrors.quantityRequired)}
                    helperText={formErrors.quantityRequired}
                  />
                </Grid>
                <Grid size={{ xs: 12, sm: 4 }}>
                  <TextField
                    id="need-unit"
                    label="Unit"
                    required
                    placeholder="liters, boxes, kits"
                    value={form.unit}
                    onChange={(e) => setForm((p) => ({ ...p, unit: e.target.value }))}
                    error={Boolean(formErrors.unit)}
                    helperText={formErrors.unit}
                  />
                </Grid>
                <Grid size={{ xs: 12, sm: 4 }}>
                  <FormControl fullWidth>
                    <InputLabel id="need-urgency-label">Urgency</InputLabel>
                    <Select
                      labelId="need-urgency-label"
                      id="need-urgency"
                      value={form.urgency}
                      label="Urgency"
                      onChange={(e) => setForm((p) => ({ ...p, urgency: e.target.value }))}
                    >
                      {URGENCY_OPTIONS.map((urg) => (
                        <MenuItem key={urg} value={urg}>
                          {urg}
                        </MenuItem>
                      ))}
                    </Select>
                    <FormHelperText>Priority level</FormHelperText>
                  </FormControl>
                </Grid>
              </Grid>
              <TextField
                id="need-description"
                label="Description / Special notes"
                multiline
                rows={2}
                value={form.description}
                onChange={(e) => setForm((p) => ({ ...p, description: e.target.value }))}
              />
            </Stack>
          </DialogContent>
          <DialogActions sx={{ px: 3, py: 2 }}>
            <Button onClick={() => setDialogOpen(false)} disabled={createLoading}>
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={createLoading}>
              {createLoading ? 'Creating...' : 'Submit Need'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>
    </Box>
  );
}
