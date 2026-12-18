import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function getEligibleAllocations(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/dispatch/eligible-allocations', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function createDispatch(payload) {
  const response = await axiosInstance.post('/api/coordinator/dispatch', payload);
  return response.data;
}

export async function getCoordinatorDispatches(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/dispatch', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getCoordinatorDispatchById(id) {
  const response = await axiosInstance.get(`/api/coordinator/dispatch/${id}`);
  return response.data;
}

export async function reassignVolunteer(id, payload) {
  const response = await axiosInstance.patch(`/api/coordinator/dispatch/${id}/reassign`, payload);
  return response.data;
}

export async function rescheduleDispatch(id, payload) {
  const response = await axiosInstance.patch(`/api/coordinator/dispatch/${id}/reschedule`, payload);
  return response.data;
}

export async function cancelDispatch(id, reason) {
  const response = await axiosInstance.patch(`/api/coordinator/dispatch/${id}/cancel`, {
    reason
  });
  return response.data;
}

export async function replanDispatch(id, payload) {
  const response = await axiosInstance.patch(`/api/coordinator/dispatch/${id}/replan`, payload);
  return response.data;
}
