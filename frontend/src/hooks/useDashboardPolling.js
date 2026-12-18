import { useCallback, useEffect, useRef, useState } from 'react';

const DEFAULT_POLL_INTERVAL_MS = 60000;

export function useDashboardPolling(fetcher, pollIntervalMs = DEFAULT_POLL_INTERVAL_MS) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState('');
  const [lastUpdated, setLastUpdated] = useState(null);

  const inFlightRef = useRef(false);
  const requestSeqRef = useRef(0);
  const abortControllerRef = useRef(null);
  const dataRef = useRef(null);

  useEffect(() => {
    dataRef.current = data;
  }, [data]);

  const load = useCallback(
    async ({ background = false } = {}) => {
      if (inFlightRef.current) {
        return;
      }
      inFlightRef.current = true;
      const requestId = ++requestSeqRef.current;

      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
      }
      const controller = new AbortController();
      abortControllerRef.current = controller;

      if (!dataRef.current && !background) {
        setLoading(true);
      } else {
        setRefreshing(true);
      }

      try {
        const result = await fetcher({ signal: controller.signal });
        if (requestId === requestSeqRef.current) {
          setData(result || null);
          setError('');
          setLastUpdated(new Date());
        }
      } catch (err) {
        if (err?.name === 'CanceledError' || err?.code === 'ERR_CANCELED') {
          return;
        }
        if (requestId === requestSeqRef.current) {
          const message =
            err?.response?.data?.message || 'Unable to load dashboard statistics.';
          setError(message);
        }
      } finally {
        if (requestId === requestSeqRef.current) {
          setLoading(false);
          setRefreshing(false);
        }
        inFlightRef.current = false;
      }
    },
    [fetcher]
  );

  useEffect(() => {
    load({ background: false });

    const intervalId =
      pollIntervalMs > 0
        ? window.setInterval(() => {
            if (document.visibilityState === 'visible') {
              load({ background: true });
            }
          }, pollIntervalMs)
        : null;

    const handleVisibilityOrFocus = () => {
      if (document.visibilityState === 'visible') {
        load({ background: true });
      }
    };

    window.addEventListener('focus', handleVisibilityOrFocus);
    document.addEventListener('visibilitychange', handleVisibilityOrFocus);

    return () => {
      if (intervalId) {
        window.clearInterval(intervalId);
      }
      window.removeEventListener('focus', handleVisibilityOrFocus);
      document.removeEventListener('visibilitychange', handleVisibilityOrFocus);
      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
      }
      inFlightRef.current = false;
    };
  }, [load, pollIntervalMs]);

  const refresh = useCallback(() => load({ background: Boolean(dataRef.current) }), [load]);

  return {
    data,
    loading,
    refreshing,
    error,
    lastUpdated,
    refresh
  };
}
