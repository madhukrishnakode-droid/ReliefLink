import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function getVolunteers(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/volunteers', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getVolunteerById(id) {
  const response = await axiosInstance.get(`/api/coordinator/volunteers/${id}`);
  return response.data;
}

export async function getMyTasks(params = {}) {
  const response = await axiosInstance.get('/api/volunteer/tasks', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getMyTaskById(id) {
  const response = await axiosInstance.get(`/api/volunteer/tasks/${id}`);
  return response.data;
}

export async function acceptTask(id) {
  const response = await axiosInstance.patch(`/api/volunteer/tasks/${id}/accept`);
  return response.data;
}

export async function declineTask(id, reason) {
  const response = await axiosInstance.patch(`/api/volunteer/tasks/${id}/decline`, {
    reason
  });
  return response.data;
}
