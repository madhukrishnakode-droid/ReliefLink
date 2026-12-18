import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Grid2 as Grid,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material';
import RefreshIcon from '@mui/icons-material/Refresh';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import PageHeader from '../components/PageHeader';
import RoleNotice from '../components/RoleNotice';
import StatusAlert from '../components/StatusAlert';
import { getFulfilmentReport } from '../api/reliefApi';
import { extractApiError } from '../api/axiosClient';

const PIE_COLORS = ['#0F5C6E', '#15803D', '#D97706', '#6B7280', '#2D7D90'];

function normalizeReport(raw) {
  if (!raw) {
    return {
      summary: { totalNeeds: 0, fulfilledNeeds: 0, totalRequested: 0, totalDelivered: 0, fulfilmentRate: 0 },
      rows: [],
      statusBreakdown: [],
    };
  }

  const rows = Array.isArray(raw)
    ? raw
    : Array.isArray(raw.items)
      ? raw.items
      : Array.isArray(raw.records)
        ? raw.records
        : Array.isArray(raw.entries)
          ? raw.entries
          : Array.isArray(raw.byArea)
            ? raw.byArea
            : [];

  const totalRequested =
    raw.totalRequested ??
    raw.totalQuantityRequested ??
    rows.reduce((sum, r) => sum + Number(r.requestedQuantity ?? r.quantityRequired ?? 0), 0);

  const totalDelivered =
    raw.totalDelivered ??
    raw.totalQuantityDelivered ??
    rows.reduce((sum, r) => sum + Number(r.deliveredQuantity ?? r.fulfilledQuantity ?? 0), 0);

  const totalNeeds = raw.totalNeeds ?? rows.length;
  const fulfilledNeeds =
    raw.fulfilledNeeds ??
    raw.verifiedDeliveries ??
    rows.filter((r) => String(r.status || '').toUpperCase() === 'FULFILLED' || Number(r.deliveredQuantity ?? 0) > 0).length;

  const fulfilmentRate =
    raw.fulfilmentRate ??
    raw.fulfillmentRate ??
    (totalRequested > 0 ? Math.round((totalDelivered / totalRequested) * 100) : 0);

  const statusMap = new Map();
  if (Array.isArray(raw.statusBreakdown)) {
    raw.statusBreakdown.forEach((s) => {
      statusMap.set(s.status || s.name || 'UNKNOWN', Number(s.count ?? s.value ?? 0));
    });
  } else {
    rows.forEach((r) => {
      const key = r.status || 'VERIFIED';
      statusMap.set(key, (statusMap.get(key) || 0) + 1);
    });
  }

  const statusBreakdown = Array.from(statusMap.entries()).map(([name, value]) => ({ name, value }));

  return {
    summary: {
      totalNeeds,
      fulfilledNeeds,
      totalRequested,
      totalDelivered,
      fulfilmentRate,
    },
    rows,
    statusBreakdown,
  };
}

export default function FulfilmentReportPage() {
  const [reportRaw, setReportRaw] = useState(null);
  const [loading, setLoading] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const loadReport = useCallback(async () => {
    setLoading(true);
    setFeedback(null);
    try {
      const data = await getFulfilmentReport();
      setReportRaw(data);
    } catch (err) {
      const parsed = extractApiError(err, {
        403: 'Only Coordinators can view the verified fulfilment report.',
      });
      setFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Unable to load fulfilment report',
        message: parsed.message,
      });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  const normalized = useMemo(() => normalizeReport(reportRaw), [reportRaw]);

  const barData = useMemo(() => {
    const grouped = new Map();
    normalized.rows.forEach((row, idx) => {
      const label = row.area || row.category || row.needTitle || `Item ${idx + 1}`;
      const current = grouped.get(label) || { name: label, requested: 0, allocated: 0, delivered: 0 };
      current.requested += Number(row.requestedQuantity ?? row.quantityRequired ?? 0);
      current.allocated += Number(row.allocatedQuantity ?? 0);
      current.delivered += Number(row.deliveredQuantity ?? row.fulfilledQuantity ?? 0);
      grouped.set(label, current);
    });
    return Array.from(grouped.values());
  }, [normalized.rows]);

  return (
    <Box>
      <PageHeader
        title="Verified Fulfilment Report"
        subtitle="Track verified community need deliveries, fulfilment rates, and distribution by area."
        method="GET"
        endpoint="/api/reports/fulfilment"
        roleLabel="Coordinator"
        action={
          <Button variant="outlined" startIcon={<RefreshIcon />} onClick={loadReport} disabled={loading}>
            {loading ? 'Refreshing...' : 'Refresh Report'}
          </Button>
        }
      />

      <RoleNotice expectedRoles={['COORDINATOR']} endpointLabel="GET /api/reports/fulfilment" />

      {feedback && (
        <StatusAlert
          statusType={feedback.statusType}
          httpStatus={feedback.httpStatus}
          title={feedback.title}
          message={feedback.message}
          onClose={() => setFeedback(null)}
        />
      )}

      <Grid container spacing={2.5} sx={{ mb: 3 }}>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Total Needs Tracked
              </Typography>
              <Typography variant="h4">{normalized.summary.totalNeeds}</Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Verified Fulfilled
              </Typography>
              <Typography variant="h4" color="success.main">
                {normalized.summary.fulfilledNeeds}
              </Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Delivered / Requested Qty
              </Typography>
              <Typography variant="h4">
                {normalized.summary.totalDelivered} / {normalized.summary.totalRequested}
              </Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Fulfilment Rate
              </Typography>
              <Typography variant="h4" color="primary.main">
                {normalized.summary.fulfilmentRate}%
              </Typography>
            </CardContent>
          </Card>
        </Grid>
      </Grid>

      <Grid container spacing={3} sx={{ mb: 3 }}>
        <Grid size={{ xs: 12, lg: 8 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent>
              <Typography variant="h6" component="h2" gutterBottom>
                Requested vs. Allocated vs. Delivered by Area
              </Typography>
              {barData.length === 0 ? (
                <Box sx={{ py: 8, textAlign: 'center' }}>
                  <Typography variant="body2" color="text.secondary">
                    No fulfilment metrics available to plot yet.
                  </Typography>
                </Box>
              ) : (
                <Box sx={{ width: '100%', height: 320 }}>
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={barData} margin={{ top: 12, right: 16, left: 0, bottom: 8 }}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E5E7EB" />
                      <XAxis dataKey="name" />
                      <YAxis />
                      <Tooltip />
                      <Legend />
                      <Bar dataKey="requested" name="Requested" fill="#6B7280" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="allocated" name="Allocated" fill="#D97706" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="delivered" name="Verified Delivered" fill="#0F5C6E" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </Box>
              )}
            </CardContent>
          </Card>
        </Grid>

        <Grid size={{ xs: 12, lg: 4 }}>
          <Card sx={{ height: '100%' }}>
            <CardContent>
              <Typography variant="h6" component="h2" gutterBottom>
                Status Distribution
              </Typography>
              {normalized.statusBreakdown.length === 0 ? (
                <Box sx={{ py: 8, textAlign: 'center' }}>
                  <Typography variant="body2" color="text.secondary">
                    No status breakdown data available.
                  </Typography>
                </Box>
              ) : (
                <Box sx={{ width: '100%', height: 320 }}>
                  <ResponsiveContainer width="100%" height="100%">
                    <PieChart>
                      <Pie
                        data={normalized.statusBreakdown}
                        dataKey="value"
                        nameKey="name"
                        cx="50%"
                        cy="50%"
                        innerRadius={55}
                        outerRadius={95}
                        paddingAngle={3}
                        label
                      >
                        {normalized.statusBreakdown.map((entry, index) => (
                          <Cell key={entry.name} fill={PIE_COLORS[index % PIE_COLORS.length]} />
                        ))}
                      </Pie>
                      <Tooltip />
                      <Legend />
                    </PieChart>
                  </ResponsiveContainer>
                </Box>
              )}
            </CardContent>
          </Card>
        </Grid>
      </Grid>

      <Card>
        <CardContent>
          <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
            <Typography variant="h6" component="h2">
              Verified Fulfilment Breakdown
            </Typography>
            <Typography variant="body2" color="text.secondary">
              {normalized.rows.length} row(s)
            </Typography>
          </Stack>
          <TableContainer>
            <Table aria-label="Verified fulfilment report table">
              <TableHead>
                <TableRow>
                  <TableCell>Need / Area</TableCell>
                  <TableCell>Category</TableCell>
                  <TableCell align="right">Requested</TableCell>
                  <TableCell align="right">Allocated</TableCell>
                  <TableCell align="right">Delivered</TableCell>
                  <TableCell>Status</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {normalized.rows.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={6} align="center" sx={{ py: 4 }}>
                      <Typography variant="body2" color="text.secondary">
                        {loading ? 'Loading report...' : 'No fulfilment entries returned.'}
                      </Typography>
                    </TableCell>
                  </TableRow>
                ) : (
                  normalized.rows.map((row, idx) => (
                    <TableRow key={row.id ?? row.needId ?? idx} hover>
                      <TableCell>
                        <Typography variant="body2" fontWeight={600}>
                          {row.needTitle || row.title || row.area || `Entry #${idx + 1}`}
                        </Typography>
                        {row.area && row.needTitle && (
                          <Typography variant="caption" color="text.secondary">
                            {row.area}
                          </Typography>
                        )}
                      </TableCell>
                      <TableCell>{row.category || '—'}</TableCell>
                      <TableCell align="right">{row.requestedQuantity ?? row.quantityRequired ?? 0}</TableCell>
                      <TableCell align="right">{row.allocatedQuantity ?? 0}</TableCell>
                      <TableCell align="right">{row.deliveredQuantity ?? row.fulfilledQuantity ?? 0}</TableCell>
                      <TableCell>
                        <Chip
                          size="small"
                          label={row.status || 'VERIFIED'}
                          color={row.status === 'FULFILLED' ? 'success' : 'primary'}
                          variant="outlined"
                        />
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </CardContent>
      </Card>
    </Box>
  );
}
