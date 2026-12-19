import axiosInstance from './axiosInstance';

export async function getTrackedDeliveries(params = {}) {
  const cleaned = {};
  if (params.search) cleaned.search = params.search;
  if (params.status) cleaned.status = params.status;
  if (params.area) cleaned.area = params.area;
  if (params.inProgress !== '' && params.inProgress !== null && params.inProgress !== undefined) {
    cleaned.inProgress = params.inProgress;
  }
  cleaned.page = params.page ?? 0;
  cleaned.size = params.size ?? 10;

  const response = await axiosInstance.get('/api/tracking/deliveries', { params: cleaned });
  return response.data;
}

export async function getDeliveryTrackingDetails(taskId) {
  const response = await axiosInstance.get(`/api/tracking/deliveries/${taskId}`);
  return response.data;
}

export async function getLatestTrackingLocation(taskId) {
  const response = await axiosInstance.get(`/api/tracking/deliveries/${taskId}/location`);
  return response.data;
}

export async function getTrackingRouteHistory(taskId, params = {}) {
  const response = await axiosInstance.get(`/api/tracking/deliveries/${taskId}/history`, {
    params
  });
  return response.data;
}

export async function getVolunteerActiveTrackingSessions() {
  const response = await axiosInstance.get('/api/volunteer/tracking/sessions');
  return response.data;
}

export async function submitTrackingLocation(taskId, payload) {
  const response = await axiosInstance.post(
    `/api/volunteer/tasks/${taskId}/tracking/location`,
    payload
  );
  return response.data;
}

export async function pauseTracking(taskId, reason = '') {
  const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/tracking/pause`, {
    reason: reason || null
  });
  return response.data;
}

export async function resumeTracking(taskId) {
  const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/tracking/resume`);
  return response.data;
}

export async function reportTrackingPermissionUnavailable(taskId, reason = '') {
  const response = await axiosInstance.post(
    `/api/volunteer/tasks/${taskId}/tracking/permission-unavailable`,
    { reason: reason || null }
  );
  return response.data;
}

export async function sendTrackingHeartbeat(taskId) {
  const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/tracking/heartbeat`);
  return response.data;
}
