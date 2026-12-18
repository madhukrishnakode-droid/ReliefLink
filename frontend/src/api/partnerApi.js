import axiosInstance from './axiosInstance';

export async function registerOrganization(payload) {
  const response = await axiosInstance.post('/api/partners', payload);
  return response.data;
}

export async function getMyOrganization() {
  const response = await axiosInstance.get('/api/partners/me');
  return response.data;
}

export async function updateMyOrganization(payload) {
  const response = await axiosInstance.put('/api/partners/me', payload);
  return response.data;
}

export async function resubmitOrganization() {
  const response = await axiosInstance.post('/api/partners/me/resubmit');
  return response.data;
}

export async function getOrganizations(params = {}) {
  const cleanedParams = Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
  const response = await axiosInstance.get('/api/coordinator/partners', {
    params: cleanedParams
  });
  return response.data;
}

export async function getOrganizationById(id) {
  const response = await axiosInstance.get(`/api/coordinator/partners/${id}`);
  return response.data;
}

export async function approveOrganization(id, remarks = '') {
  const response = await axiosInstance.patch(`/api/coordinator/partners/${id}/approve`, {
    remarks: remarks?.trim() || null
  });
  return response.data;
}

export async function rejectOrganization(id, reason) {
  const response = await axiosInstance.patch(`/api/coordinator/partners/${id}/reject`, {
    reason
  });
  return response.data;
}
