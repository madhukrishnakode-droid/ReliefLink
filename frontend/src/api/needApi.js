import axiosInstance from './axiosInstance';

export async function createNeed(payload) {
  const response = await axiosInstance.post('/api/coordinator/needs', payload);
  return response.data;
}

export async function getNeeds(params = {}) {
  const cleanedParams = Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
  const response = await axiosInstance.get('/api/coordinator/needs', {
    params: cleanedParams
  });
  return response.data;
}

export async function getNeedById(id) {
  const response = await axiosInstance.get(`/api/coordinator/needs/${id}`);
  return response.data;
}

export async function updateNeed(id, payload) {
  const response = await axiosInstance.put(`/api/coordinator/needs/${id}`, payload);
  return response.data;
}

export async function verifyNeed(id, remarks = '') {
  const response = await axiosInstance.patch(`/api/coordinator/needs/${id}/verify`, {
    remarks: remarks?.trim() || null
  });
  return response.data;
}

export async function rejectNeed(id, reason) {
  const response = await axiosInstance.patch(`/api/coordinator/needs/${id}/reject`, {
    reason
  });
  return response.data;
}

export async function cancelNeed(id, reason) {
  const response = await axiosInstance.patch(`/api/coordinator/needs/${id}/cancel`, {
    reason
  });
  return response.data;
}
