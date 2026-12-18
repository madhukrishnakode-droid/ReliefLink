import { createContext, useCallback, useEffect, useMemo, useState } from 'react';
import { getCurrentUser, loginUser, registerUser } from '../api/authApi';
import { setUnauthorizedHandler } from '../api/axiosInstance';
import { TOKEN_STORAGE_KEY } from '../utils/constants';

export const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_STORAGE_KEY));
  const [loading, setLoading] = useState(true);

  const clearAuthState = useCallback(() => {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    setToken(null);
    setUser(null);
  }, []);

  const restoreAuth = useCallback(async () => {
    const storedToken = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (!storedToken) {
      setToken(null);
      setUser(null);
      setLoading(false);
      return null;
    }

    setToken(storedToken);
    setLoading(true);
    try {
      const currentUser = await getCurrentUser();
      setUser(currentUser);
      return currentUser;
    } catch {
      clearAuthState();
      return null;
    } finally {
      setLoading(false);
    }
  }, [clearAuthState]);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      clearAuthState();
    });
    return () => setUnauthorizedHandler(null);
  }, [clearAuthState]);

  useEffect(() => {
    restoreAuth();
  }, [restoreAuth]);

  const login = useCallback(async (credentials) => {
    const authData = await loginUser(credentials);
    localStorage.setItem(TOKEN_STORAGE_KEY, authData.token);
    setToken(authData.token);

    try {
      const currentUser = await getCurrentUser();
      setUser(currentUser);
      return currentUser;
    } catch (error) {
      clearAuthState();
      throw error;
    }
  }, [clearAuthState]);

  const register = useCallback(async (payload) => {
    return registerUser(payload);
  }, []);

  const logout = useCallback(() => {
    clearAuthState();
  }, [clearAuthState]);

  const value = useMemo(
    () => ({
      user,
      token,
      role: user?.role || null,
      assignedAreas: Array.isArray(user?.assignedAreas) ? user.assignedAreas : [],
      approvalStatus: user?.approvalStatus || null,
      preferredServiceArea: user?.preferredServiceArea || null,
      approvalRemarks: user?.approvalRemarks || null,
      reviewedAt: user?.reviewedAt || null,
      active: user?.active !== false,
      isAuthenticated: Boolean(user && token),
      loading,
      login,
      register,
      logout,
      restoreAuth,
      getCurrentUser
    }),
    [user, token, loading, login, register, logout, restoreAuth]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
