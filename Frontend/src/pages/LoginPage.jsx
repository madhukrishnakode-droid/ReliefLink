import { useState } from 'react';
import { Link as RouterLink, useLocation, useNavigate } from 'react-router-dom';
import {
  Box,
  Button,
  Card,
  CardContent,
  Container,
  IconButton,
  InputAdornment,
  Link,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import VisibilityOutlinedIcon from '@mui/icons-material/VisibilityOutlined';
import VisibilityOffOutlinedIcon from '@mui/icons-material/VisibilityOffOutlined';
import FavoriteBorderIcon from '@mui/icons-material/FavoriteBorder';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../api/axiosClient';
import StatusAlert from '../components/StatusAlert';

export default function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();

  const [form, setForm] = useState({ email: '', password: '' });
  const [errors, setErrors] = useState({});
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [apiFeedback, setApiFeedback] = useState(null);

  const from = location.state?.from?.pathname || '/';
  const registrationBanner = location.state?.registeredEmail
    ? `Account created for ${location.state.registeredEmail}. Please sign in.`
    : null;

  const validate = () => {
    const nextErrors = {};
    if (!form.email.trim()) {
      nextErrors.email = 'Email is required.';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
      nextErrors.email = 'Enter a valid email address.';
    }
    if (!form.password) {
      nextErrors.password = 'Password is required.';
    }
    setErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  };

  const handleChange = (field) => (event) => {
    setForm((prev) => ({ ...prev, [field]: event.target.value }));
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: '' }));
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setApiFeedback(null);
    if (!validate()) return;

    setLoading(true);
    try {
      await login({ email: form.email.trim(), password: form.password });
      navigate(from, { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, {
        401: 'Invalid email or password.',
      });
      setApiFeedback({
        statusType: 'error',
        httpStatus: parsed.status,
        title: 'Sign in failed',
        message: parsed.message,
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <Box
      sx={{
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        bgcolor: 'background.default',
        py: 4,
      }}
    >
      <Container maxWidth="sm">
        <Card>
          <CardContent sx={{ p: { xs: 3, sm: 4 } }}>
            <Stack direction="row" spacing={1.5} alignItems="center" sx={{ mb: 3 }}>
              <Box
                sx={{
                  width: 44,
                  height: 44,
                  borderRadius: 2,
                  bgcolor: 'primary.main',
                  color: 'primary.contrastText',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                <FavoriteBorderIcon />
              </Box>
              <Box>
                <Typography variant="h5" component="h1">
                  Sign in to ReliefLink
                </Typography>
                <Typography variant="body2" color="text.secondary">
                  Community Relief Needs, Offers &amp; Volunteer Dispatch
                </Typography>
              </Box>
            </Stack>

            {registrationBanner && !apiFeedback && (
              <StatusAlert statusType="success" message={registrationBanner} />
            )}

            {apiFeedback && (
              <StatusAlert
                statusType={apiFeedback.statusType}
                httpStatus={apiFeedback.httpStatus}
                title={apiFeedback.title}
                message={apiFeedback.message}
                onClose={() => setApiFeedback(null)}
              />
            )}

            <Box component="form" onSubmit={handleSubmit} noValidate aria-label="Sign in form">
              <Stack spacing={2.5}>
                <TextField
                  id="login-email"
                  name="email"
                  label="Email address"
                  type="email"
                  autoComplete="email"
                  required
                  value={form.email}
                  onChange={handleChange('email')}
                  error={Boolean(errors.email)}
                  helperText={errors.email}
                  inputProps={{ 'aria-required': 'true' }}
                />

                <TextField
                  id="login-password"
                  name="password"
                  label="Password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  required
                  value={form.password}
                  onChange={handleChange('password')}
                  error={Boolean(errors.password)}
                  helperText={errors.password}
                  inputProps={{ 'aria-required': 'true' }}
                  InputProps={{
                    endAdornment: (
                      <InputAdornment position="end">
                        <IconButton
                          aria-label={showPassword ? 'Hide password' : 'Show password'}
                          onClick={() => setShowPassword((prev) => !prev)}
                          edge="end"
                        >
                          {showPassword ? <VisibilityOffOutlinedIcon /> : <VisibilityOutlinedIcon />}
                        </IconButton>
                      </InputAdornment>
                    ),
                  }}
                />

                <Button
                  type="submit"
                  variant="contained"
                  size="large"
                  disabled={loading}
                  fullWidth
                >
                  {loading ? 'Signing in...' : 'Sign in'}
                </Button>
              </Stack>
            </Box>

            <Typography variant="body2" color="text.secondary" align="center" sx={{ mt: 3 }}>
              New to ReliefLink?{' '}
              <Link component={RouterLink} to="/register" fontWeight={600}>
                Create an account
              </Link>
            </Typography>
          </CardContent>
        </Card>
      </Container>
    </Box>
  );
}
