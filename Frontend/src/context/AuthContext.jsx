import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { loginUser, registerUser } from '../api/authApi';
import { TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from '../api/axiosClient';

const AuthContext = createContext(null);

function readStoredUser() {
  try {
    const raw = localStorage.getItem(USER_STORAGE_KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function normalizeRole(role) {
  if (!role) return '';
  return String(role).trim().toUpperCase().replace(/\s+/g, '_');
}

export const ROLE_OPTIONS = [
  { value: 'COORDINATOR', label: 'Coordinator' },
  { value: 'PARTNER_APPLICANT', label: 'Partner Applicant' },
  { value: 'VERIFIED_PARTNER', label: 'Verified Partner' },
  { value: 'VOLUNTEER', label: 'Assigned Volunteer' },
];

export function formatRoleLabel(role) {
  const normalized = normalizeRole(role);
  const found = ROLE_OPTIONS.find((item) => item.value === normalized);
  if (found) return found.label;
  return role || 'Guest';
}

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_STORAGE_KEY) || '');
  const [user, setUser] = useState(() => readStoredUser());

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
    setToken('');
    setUser(null);
  }, []);

  useEffect(() => {
    const handleUnauthorized = () => {
      logout();
    };
    window.addEventListener('relieflink:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('relieflink:unauthorized', handleUnauthorized);
  }, [logout]);

  const login = useCallback(async (credentials) => {
    const data = await loginUser(credentials);
    const nextUser = {
      id: data.id,
      name: data.name,
      email: data.email,
      role: data.role,
    };
    localStorage.setItem(TOKEN_STORAGE_KEY, data.token);
    localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(nextUser));
    setToken(data.token);
    setUser(nextUser);
    return data;
  }, []);

  const register = useCallback(async (payload) => {
    return registerUser(payload);
  }, []);

  const hasRole = useCallback(
    (allowedRoles = []) => {
      if (!user?.role) return false;
      const current = normalizeRole(user.role);
      return allowedRoles.some((r) => normalizeRole(r) === current);
    },
    [user]
  );

  const value = useMemo(
    () => ({
      token,
      user,
      isAuthenticated: Boolean(token),
      login,
      register,
      logout,
      hasRole,
    }),
    [token, user, login, register, logout, hasRole]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
