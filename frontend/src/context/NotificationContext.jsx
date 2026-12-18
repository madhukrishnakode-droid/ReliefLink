import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import {
  getNotificationSummary,
  markAllNotificationsAsRead,
  markNotificationAsRead
} from '../api/notificationApi';
import { useAuth } from '../hooks/useAuth';

const EMPTY_SUMMARY = {
  unreadCount: 0,
  totalCount: 0,
  latestNotifications: []
};

const POLL_INTERVAL_MS = 30000;

const NotificationContext = createContext(null);

export function NotificationProvider({ children }) {
  const { isAuthenticated, user } = useAuth();
  const [summary, setSummary] = useState(EMPTY_SUMMARY);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [lastRefreshedAt, setLastRefreshedAt] = useState(null);
  const activeUserIdRef = useRef(user?.id ?? null);

  useEffect(() => {
    activeUserIdRef.current = isAuthenticated ? (user?.id ?? null) : null;
  }, [isAuthenticated, user?.id]);

  const refreshSummary = useCallback(async () => {
    if (!isAuthenticated) {
      setSummary(EMPTY_SUMMARY);
      setError(null);
      return EMPTY_SUMMARY;
    }

    const requestUserId = user?.id ?? null;
    setLoading(true);
    try {
      const data = await getNotificationSummary();
      if (activeUserIdRef.current !== requestUserId) {
        return EMPTY_SUMMARY;
      }
      const normalized = {
        unreadCount: data?.unreadCount ?? 0,
        totalCount: data?.totalCount ?? 0,
        latestNotifications: Array.isArray(data?.latestNotifications) ? data.latestNotifications : []
      };
      setSummary(normalized);
      setError(null);
      setLastRefreshedAt(new Date());
      return normalized;
    } catch (err) {
      // Avoid breaking unauthenticated/mocked legacy views if endpoint isn't mocked
      if (activeUserIdRef.current === requestUserId) {
        setError(err?.response?.data?.message || null);
      }
      return null;
    } finally {
      if (activeUserIdRef.current === requestUserId) {
        setLoading(false);
      }
    }
  }, [isAuthenticated, user?.id]);

  useEffect(() => {
    if (!isAuthenticated) {
      setSummary(EMPTY_SUMMARY);
      setError(null);
      setLastRefreshedAt(null);
      return undefined;
    }

    refreshSummary();

    const intervalId = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        refreshSummary();
      }
    }, POLL_INTERVAL_MS);

    const handleVisibilityChange = () => {
      if (document.visibilityState === 'visible') {
        refreshSummary();
      }
    };
    document.addEventListener('visibilitychange', handleVisibilityChange);

    return () => {
      window.clearInterval(intervalId);
      document.removeEventListener('visibilitychange', handleVisibilityChange);
    };
  }, [isAuthenticated, user?.id, refreshSummary]);

  const markAsRead = useCallback(
    async (notificationId) => {
      if (!isAuthenticated || !notificationId) return null;
      const result = await markNotificationAsRead(notificationId);
      setSummary((prev) => ({
        unreadCount: typeof result?.unreadCount === 'number' ? result.unreadCount : Math.max(0, prev.unreadCount - 1),
        totalCount: prev.totalCount,
        latestNotifications: prev.latestNotifications.map((item) =>
          item.id === notificationId
            ? { ...item, read: true, readAt: result?.readAt || new Date().toISOString() }
            : item
        )
      }));
      return result;
    },
    [isAuthenticated]
  );

  const markAllAsRead = useCallback(async () => {
    if (!isAuthenticated) return null;
    const result = await markAllNotificationsAsRead();
    const readAt = result?.readAt || new Date().toISOString();
    setSummary((prev) => ({
      unreadCount: typeof result?.unreadCount === 'number' ? result.unreadCount : 0,
      totalCount: prev.totalCount,
      latestNotifications: prev.latestNotifications.map((item) =>
        item.read ? item : { ...item, read: true, readAt }
      )
    }));
    return result;
  }, [isAuthenticated]);

  const value = useMemo(
    () => ({
      unreadCount: summary.unreadCount,
      totalCount: summary.totalCount,
      latestNotifications: summary.latestNotifications,
      loading,
      error,
      lastRefreshedAt,
      refreshSummary,
      markAsRead,
      markAllAsRead
    }),
    [summary, loading, error, lastRefreshedAt, refreshSummary, markAsRead, markAllAsRead]
  );

  return <NotificationContext.Provider value={value}>{children}</NotificationContext.Provider>;
}

export function useNotifications() {
  return (
    useContext(NotificationContext) || {
      unreadCount: 0,
      totalCount: 0,
      latestNotifications: [],
      loading: false,
      error: null,
      lastRefreshedAt: null,
      refreshSummary: async () => EMPTY_SUMMARY,
      markAsRead: async () => null,
      markAllAsRead: async () => null
    }
  );
}
