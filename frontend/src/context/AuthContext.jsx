import React, { createContext, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/authApi';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem('relieflink_token'));
  const [user, setUser] = useState(() => {
    const saved = localStorage.getItem('relieflink_user');
    try {
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState(Boolean(localStorage.getItem('relieflink_token')));

  useEffect(() => {
    if (!token) {
      setLoading(false);
      return;
    }
    let cancelled = false;
    authApi
      .getMe()
      .then((me) => {
        if (!cancelled) {
          const normalized = {
            name: me.name,
            email: me.email,
            role: me.role,
            partnerId: me.partnerId
          };
          setUser(normalized);
          localStorage.setItem('relieflink_user', JSON.stringify(normalized));
        }
      })
      .catch(() => {
        if (!cancelled) {
          localStorage.removeItem('relieflink_token');
          localStorage.removeItem('relieflink_user');
          setToken(null);
          setUser(null);
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [token]);

  const login = async (email, password) => {
    const data = await authApi.login({ email, password });
    const userPayload = {
      name: data.name,
      email: data.email,
      role: data.role,
      partnerId: data.partnerId
    };
    localStorage.setItem('relieflink_token', data.accessToken);
    localStorage.setItem('relieflink_user', JSON.stringify(userPayload));
    setToken(data.accessToken);
    setUser(userPayload);
    return userPayload;
  };

  const logout = () => {
    localStorage.removeItem('relieflink_token');
    localStorage.removeItem('relieflink_user');
    setToken(null);
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ token, user, loading, isAuthenticated: Boolean(token && user), login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
