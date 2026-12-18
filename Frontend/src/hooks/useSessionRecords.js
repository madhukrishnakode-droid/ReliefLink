import { useCallback, useState } from 'react';

const SESSION_RECORDS_KEY = 'relieflink_session_records';

const DEFAULT_RECORDS = {
  partners: [],
  offers: [],
  allocations: [],
  dispatches: [],
};

function loadRecords() {
  try {
    const raw = sessionStorage.getItem(SESSION_RECORDS_KEY);
    if (!raw) return DEFAULT_RECORDS;
    const parsed = JSON.parse(raw);
    return {
      partners: Array.isArray(parsed.partners) ? parsed.partners : [],
      offers: Array.isArray(parsed.offers) ? parsed.offers : [],
      allocations: Array.isArray(parsed.allocations) ? parsed.allocations : [],
      dispatches: Array.isArray(parsed.dispatches) ? parsed.dispatches : [],
    };
  } catch {
    return DEFAULT_RECORDS;
  }
}

export function useSessionRecords() {
  const [records, setRecords] = useState(loadRecords);

  const addRecord = useCallback((bucket, item) => {
    setRecords((prev) => {
      const existing = prev[bucket] || [];
      const next = {
        ...prev,
        [bucket]: [{ ...item, recordedAt: new Date().toISOString() }, ...existing].slice(0, 20),
      };
      sessionStorage.setItem(SESSION_RECORDS_KEY, JSON.stringify(next));
      return next;
    });
  }, []);

  const clearRecords = useCallback(() => {
    sessionStorage.removeItem(SESSION_RECORDS_KEY);
    setRecords(DEFAULT_RECORDS);
  }, []);

  return {
    records,
    addRecord,
    clearRecords,
  };
}
