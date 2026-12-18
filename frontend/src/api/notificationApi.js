import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function getNotifications(params = {}, config = {}) {
  const response = await axiosInstance.get('/api/notifications', {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getNotificationSummary(config = {}) {
  const response = await axiosInstance.get('/api/notifications/summary', config);
  return response.data;
}

export async function getUnreadCount(config = {}) {
  const response = await axiosInstance.get('/api/notifications/unread-count', config);
  return response.data;
}

export async function getNotificationById(id) {
  const response = await axiosInstance.get(`/api/notifications/${id}`);
  return response.data;
}

export async function markNotificationAsRead(id) {
  const response = await axiosInstance.patch(`/api/notifications/${id}/read`);
  return response.data;
}

export async function markAllNotificationsAsRead() {
  const response = await axiosInstance.patch('/api/notifications/read-all');
  return response.data;
}
