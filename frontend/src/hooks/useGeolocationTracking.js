import { useTracking } from './useTracking';

export function useGeolocationTracking(taskId) {
  const tracking = useTracking();
  const activeSession =
    taskId != null
      ? tracking.activeSessions.find((s) => Number(s.dispatchTaskId) === Number(taskId)) || null
      : null;

  return {
    ...tracking,
    activeSession
  };
}
