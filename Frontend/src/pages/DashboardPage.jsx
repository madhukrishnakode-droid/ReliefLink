import { useEffect, useState } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import {
  Box,
  Button,
  Card,
  CardActions,
  CardContent,
  Chip,
  Grid2 as Grid,
  Stack,
  Typography,
} from '@mui/material';
import HandshakeOutlinedIcon from '@mui/icons-material/HandshakeOutlined';
import VolunteerActivismOutlinedIcon from '@mui/icons-material/VolunteerActivismOutlined';
import Inventory2OutlinedIcon from '@mui/icons-material/Inventory2Outlined';
import SwapHorizOutlinedIcon from '@mui/icons-material/SwapHorizOutlined';
import LocalShippingOutlinedIcon from '@mui/icons-material/LocalShippingOutlined';
import AssessmentOutlinedIcon from '@mui/icons-material/AssessmentOutlined';
import ArrowForwardIcon from '@mui/icons-material/ArrowForward';
import PageHeader from '../components/PageHeader';
import { formatRoleLabel, useAuth } from '../context/AuthContext';
import { searchNeeds } from '../api/reliefApi';
import { useSessionRecords } from '../hooks/useSessionRecords';

const WORKFLOW_CARDS = [
  {
    title: '1. Partner Registration',
    description: 'Submit partner organization profile and verification details.',
    endpoint: 'POST /api/partners',
    role: 'Partner Applicant',
    to: '/partners',
    icon: <HandshakeOutlinedIcon color="primary" />,
  },
  {
    title: '2. Community Needs',
    description: 'Create new community relief needs and search open requests by area.',
    endpoint: 'POST & GET /api/needs',
    role: 'Coordinator',
    to: '/needs',
    icon: <VolunteerActivismOutlinedIcon color="primary" />,
  },
  {
    title: '3. Resource Offers',
    description: 'Verified partners publish available supplies, quantities, and service areas.',
    endpoint: 'POST /api/offers',
    role: 'Verified Partner',
    to: '/offers',
    icon: <Inventory2OutlinedIcon color="primary" />,
  },
  {
    title: '4. Need Allocations',
    description: 'Allocate published offer quantities against open community needs.',
    endpoint: 'POST /api/needs/{id}/allocations',
    role: 'Coordinator',
    to: '/allocations',
    icon: <SwapHorizOutlinedIcon color="primary" />,
  },
  {
    title: '5. Volunteer Dispatches',
    description: 'Create dispatch tasks, update pickup/delivery status, and confirm deliveries.',
    endpoint: 'POST & PATCH /api/dispatches',
    role: 'Coordinator / Volunteer',
    to: '/dispatches',
    icon: <LocalShippingOutlinedIcon color="primary" />,
  },
  {
    title: '6. Fulfilment Report',
    description: 'Inspect verified delivery metrics and fulfilment charts across areas.',
    endpoint: 'GET /api/reports/fulfilment',
    role: 'Coordinator',
    to: '/reports/fulfilment',
    icon: <AssessmentOutlinedIcon color="primary" />,
  },
];

export default function DashboardPage() {
  const { user, hasRole } = useAuth();
  const { records } = useSessionRecords();
  const [openNeedsCount, setOpenNeedsCount] = useState(null);

  useEffect(() => {
    let active = true;
    async function loadOpenNeedsPreview() {
      if (!hasRole(['COORDINATOR'])) return;
      try {
        const data = await searchNeeds({ status: 'OPEN', area: '', page: 0 });
        if (!active) return;
        if (typeof data?.totalElements === 'number') {
          setOpenNeedsCount(data.totalElements);
        } else if (Array.isArray(data?.content)) {
          setOpenNeedsCount(data.content.length);
        } else if (Array.isArray(data)) {
          setOpenNeedsCount(data.length);
        }
      } catch {
        // Non-blocking preview on dashboard
      }
    }
    loadOpenNeedsPreview();
    return () => {
      active = false;
    };
  }, [hasRole]);

  return (
    <Box>
      <PageHeader
        title={`Welcome, ${user?.name || 'Coordinator'}`}
        subtitle="Manage partner onboarding, community needs, resource offers, allocations, and volunteer dispatches."
        roleLabel={formatRoleLabel(user?.role)}
      />

      <Grid container spacing={2.5} sx={{ mb: 4 }}>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Open Needs
              </Typography>
              <Typography variant="h4" sx={{ mt: 0.5 }}>
                {openNeedsCount !== null ? openNeedsCount : '—'}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Live via GET /api/needs?status=OPEN
              </Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Session Partners
              </Typography>
              <Typography variant="h4" sx={{ mt: 0.5 }}>
                {records.partners.length}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Registered in this session
              </Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Session Offers
              </Typography>
              <Typography variant="h4" sx={{ mt: 0.5 }}>
                {records.offers.length}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Published in this session
              </Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 3 }}>
          <Card>
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Session Dispatches
              </Typography>
              <Typography variant="h4" sx={{ mt: 0.5 }}>
                {records.dispatches.length}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Created in this session
              </Typography>
            </CardContent>
          </Card>
        </Grid>
      </Grid>

      <Typography variant="h6" component="h2" sx={{ mb: 2 }}>
        ReliefLink Workflow Modules
      </Typography>
      <Grid container spacing={2.5}>
        {WORKFLOW_CARDS.map((card) => (
          <Grid key={card.to} size={{ xs: 12, sm: 6, lg: 4 }}>
            <Card sx={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
              <CardContent sx={{ flexGrow: 1 }}>
                <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 1.5 }}>
                  {card.icon}
                  <Chip size="small" label={card.role} variant="outlined" />
                </Stack>
                <Typography variant="h6" component="h3" gutterBottom>
                  {card.title}
                </Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
                  {card.description}
                </Typography>
                <Chip
                  size="small"
                  label={card.endpoint}
                  sx={{ fontFamily: 'monospace', fontSize: '0.75rem' }}
                />
              </CardContent>
              <CardActions sx={{ px: 2, pb: 2 }}>
                <Button
                  component={RouterLink}
                  to={card.to}
                  endIcon={<ArrowForwardIcon />}
                  size="small"
                >
                  Open module
                </Button>
              </CardActions>
            </Card>
          </Grid>
        ))}
      </Grid>
    </Box>
  );
}
