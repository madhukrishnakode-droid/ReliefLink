import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Eye, EyeOff } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { extractApiError } from '../api/axiosConfig';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const user = await login(email.trim(), password);
      if (user.role === 'REVIEWER') {
        navigate('/reviewer/dashboard', { replace: true });
      } else if (user.role === 'COORDINATOR') {
        navigate('/coordinator/dashboard', { replace: true });
      } else {
        navigate('/partner/dashboard', { replace: true });
      }
    } catch (err) {
      setError(extractApiError(err, 'Invalid email or password').message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1.5rem', backgroundColor: '#F6F4EF' }}>
      <div className="card" style={{ maxWidth: 420, width: '100%', padding: '1.75rem' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem', marginBottom: '1.25rem' }}>
          <span className="brand-mark">RL</span>
          <div>
            <h1 style={{ margin: 0, fontSize: '1.25rem' }}>Sign in to ReliefLink</h1>
            <p style={{ margin: 0, fontSize: '0.82rem', color: '#767E79' }}>
              Partner, Reviewer & Field Coordinator Access
            </p>
          </div>
        </div>

        {error && (
          <div className="alert alert-error" style={{ marginBottom: '1rem' }}>
            <div>{error}</div>
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Email Address</label>
            <input
              type="email"
              className="form-control"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@organization.org"
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label">Password</label>
            <div style={{ position: 'relative' }}>
              <input
                type={showPassword ? 'text' : 'password'}
                className="form-control"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                style={{ paddingRight: '2.4rem' }}
                required
              />
              <button
                type="button"
                onClick={() => setShowPassword((v) => !v)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                style={{
                  position: 'absolute',
                  right: '0.6rem',
                  top: '50%',
                  transform: 'translateY(-50%)',
                  background: 'transparent',
                  border: 'none',
                  cursor: 'pointer',
                  color: '#767E79'
                }}
              >
                {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
              </button>
            </div>
          </div>

          <button type="submit" className="btn btn-primary" disabled={loading} style={{ width: '100%', marginTop: '0.35rem' }}>
            {loading ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <div style={{ marginTop: '1.2rem', paddingTop: '1rem', borderTop: '1px solid #DFDBD0', display: 'flex', justifyContent: 'space-between', fontSize: '0.84rem' }}>
          <Link to="/" style={{ color: '#525B56' }}>← Home</Link>
          <Link to="/register" style={{ color: '#1F513F', fontWeight: 600 }}>Register Organization</Link>
        </div>
      </div>
    </div>
  );
}
