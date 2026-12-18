import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../../hooks/useAuth';
import { APP_NAME, ROLES, getDashboardPathForRole } from '../../utils/constants';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export default function Register() {
  const { isAuthenticated, role, loading, register } = useAuth();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [preferredServiceArea, setPreferredServiceArea] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [accountType, setAccountType] = useState(ROLES.PARTNER);
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [successMessage, setSuccessMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (!loading && isAuthenticated) {
    return <Navigate to={getDashboardPathForRole(role)} replace />;
  }

  const validate = () => {
    const errors = {};
    if (!name.trim()) {
      errors.name = 'Full name is required.';
    } else if (name.trim().length > 120) {
      errors.name = 'Full name must not exceed 120 characters.';
    }

    const trimmedEmail = email.trim();
    if (!trimmedEmail) {
      errors.email = 'Email address is required.';
    } else if (!EMAIL_PATTERN.test(trimmedEmail)) {
      errors.email = 'Please enter a valid email address.';
    }

    if (accountType === ROLES.COORDINATOR) {
      const trimmedArea = preferredServiceArea.trim();
      if (!trimmedArea) {
        errors.preferredServiceArea = 'Preferred service area is required for Field Coordinator registration.';
      } else if (trimmedArea.length > 160) {
        errors.preferredServiceArea = 'Preferred service area must not exceed 160 characters.';
      }
    }

    if (!password) {
      errors.password = 'Password is required.';
    } else if (password.length < 8) {
      errors.password = 'Password must be at least 8 characters.';
    } else if (new TextEncoder().encode(password).length > 72) {
      errors.password = 'Password must not exceed 72 bytes.';
    }

    if (!confirmPassword) {
      errors.confirmPassword = 'Please confirm your password.';
    } else if (password !== confirmPassword) {
      errors.confirmPassword = 'Passwords do not match.';
    }

    if (![ROLES.COORDINATOR, ROLES.PARTNER, ROLES.VOLUNTEER].includes(accountType)) {
      errors.role = 'Please select Field Coordinator, Partner Organization, or Volunteer.';
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (submitting) {
      return;
    }

    setApiError('');
    setSuccessMessage('');
    if (!validate()) {
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        name: name.trim(),
        email: email.trim(),
        password,
        role: accountType
      };
      if (accountType === ROLES.COORDINATOR) {
        payload.preferredServiceArea = preferredServiceArea.trim();
      }
      await register(payload);
      const message =
        accountType === ROLES.COORDINATOR
          ? 'Registration successful. Your Field Coordinator account is pending Administrator approval—please sign in to view your account status.'
          : 'Registration successful. Please sign in with your new account.';
      setSuccessMessage(message);
      navigate('/login', { replace: true, state: { message } });
    } catch (error) {
      const serverErrors = error?.response?.data?.fieldErrors;
      if (serverErrors && typeof serverErrors === 'object') {
        setFieldErrors((prev) => ({ ...prev, ...serverErrors }));
      }
      setApiError(
        error?.response?.data?.message || 'Unable to complete registration. Please try again.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="row justify-content-center">
      <div className="col-md-7 col-lg-6">
        <div className="card shadow-sm">
          <div className="card-body p-4">
            <div className="mb-4 text-center">
              <h1 className="h4 fw-bold mb-1">Create your {APP_NAME} account</h1>
              <p className="text-muted small mb-0">
                Register as a Field Coordinator, Partner Organization representative, or Volunteer
              </p>
            </div>

            {successMessage && (
              <div className="alert alert-success" role="status">
                {successMessage}
              </div>
            )}

            {apiError && (
              <div className="alert alert-danger" role="alert">
                {apiError}
              </div>
            )}

            <form onSubmit={handleSubmit} noValidate>
              <div className="mb-3">
                <label htmlFor="register-name" className="form-label">
                  Full Name
                </label>
                <input
                  id="register-name"
                  type="text"
                  className={`form-control ${fieldErrors.name ? 'is-invalid' : ''}`}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Enter your full name"
                  autoComplete="name"
                  disabled={submitting}
                />
                {fieldErrors.name && <div className="invalid-feedback">{fieldErrors.name}</div>}
              </div>

              <div className="mb-3">
                <label htmlFor="register-email" className="form-label">
                  Email Address
                </label>
                <input
                  id="register-email"
                  type="email"
                  className={`form-control ${fieldErrors.email ? 'is-invalid' : ''}`}
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="you@example.org"
                  autoComplete="email"
                  disabled={submitting}
                />
                {fieldErrors.email && <div className="invalid-feedback">{fieldErrors.email}</div>}
              </div>

              <div className="mb-3">
                <label htmlFor="register-role" className="form-label">
                  Account Type
                </label>
                <select
                  id="register-role"
                  className={`form-select ${fieldErrors.role ? 'is-invalid' : ''}`}
                  value={accountType}
                  onChange={(e) => setAccountType(e.target.value)}
                  disabled={submitting}
                >
                  <option value={ROLES.COORDINATOR}>Field Coordinator</option>
                  <option value={ROLES.PARTNER}>Partner Organization</option>
                  <option value={ROLES.VOLUNTEER}>Volunteer</option>
                </select>
                {fieldErrors.role && <div className="invalid-feedback">{fieldErrors.role}</div>}
                {accountType === ROLES.COORDINATOR && (
                  <div className="form-text">
                    Field Coordinator accounts require Administrator approval and authorized service-area assignment before operational tools open.
                  </div>
                )}
              </div>

              {accountType === ROLES.COORDINATOR && (
                <div className="mb-3">
                  <label htmlFor="register-preferred-area" className="form-label">
                    Preferred Service Area
                  </label>
                  <input
                    id="register-preferred-area"
                    type="text"
                    className={`form-control ${fieldErrors.preferredServiceArea ? 'is-invalid' : ''}`}
                    value={preferredServiceArea}
                    onChange={(e) => setPreferredServiceArea(e.target.value)}
                    placeholder="e.g. Harbor Ward or North District"
                    maxLength={160}
                    disabled={submitting}
                  />
                  {fieldErrors.preferredServiceArea && (
                    <div className="invalid-feedback">{fieldErrors.preferredServiceArea}</div>
                  )}
                  <div className="form-text">
                    Submitted as a preference for Administrator review; authorized areas are assigned after approval.
                  </div>
                </div>
              )}

              <div className="mb-3">
                <label htmlFor="register-password" className="form-label">
                  Password
                </label>
                <div className="input-group">
                  <input
                    id="register-password"
                    type={showPassword ? 'text' : 'password'}
                    className={`form-control ${fieldErrors.password ? 'is-invalid' : ''}`}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="At least 8 characters"
                    autoComplete="new-password"
                    disabled={submitting}
                  />
                  <button
                    type="button"
                    className="btn btn-outline-secondary"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    disabled={submitting}
                  >
                    {showPassword ? 'Hide' : 'Show'}
                  </button>
                  {fieldErrors.password && (
                    <div className="invalid-feedback d-block">{fieldErrors.password}</div>
                  )}
                </div>
              </div>

              <div className="mb-3">
                <label htmlFor="register-confirm-password" className="form-label">
                  Confirm Password
                </label>
                <div className="input-group">
                  <input
                    id="register-confirm-password"
                    type={showConfirmPassword ? 'text' : 'password'}
                    className={`form-control ${fieldErrors.confirmPassword ? 'is-invalid' : ''}`}
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
                    placeholder="Re-enter your password"
                    autoComplete="new-password"
                    disabled={submitting}
                  />
                  <button
                    type="button"
                    className="btn btn-outline-secondary"
                    onClick={() => setShowConfirmPassword((prev) => !prev)}
                    aria-label={showConfirmPassword ? 'Hide confirm password' : 'Show confirm password'}
                    disabled={submitting}
                  >
                    {showConfirmPassword ? 'Hide' : 'Show'}
                  </button>
                  {fieldErrors.confirmPassword && (
                    <div className="invalid-feedback d-block">{fieldErrors.confirmPassword}</div>
                  )}
                </div>
              </div>

              <button type="submit" className="btn btn-primary w-100" disabled={submitting}>
                {submitting ? (
                  <>
                    <span
                      className="spinner-border spinner-border-sm me-2"
                      role="status"
                      aria-hidden="true"
                    />
                    Creating account...
                  </>
                ) : (
                  'Create Account'
                )}
              </button>
            </form>

            <div className="mt-3 text-center small">
              <span className="text-muted">Already have an account? </span>
              <Link to="/login">Sign in</Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
