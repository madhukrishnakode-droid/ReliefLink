import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function getAdminDashboard(config = {}) {
  const response = await axiosInstance.get('/api/admin/dashboard', config);
  return response.data;
}

export async function getAdminUsers(params = {}) {
  const response = await axiosInstance.get('/api/admin/users', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getAdminUserById(id) {
  const response = await axiosInstance.get(`/api/admin/users/${id}`);
  return response.data;
}

export async function activateUser(id) {
  const response = await axiosInstance.patch(`/api/admin/users/${id}/activate`);
  return response.data;
}

export async function deactivateUser(id) {
  const response = await axiosInstance.patch(`/api/admin/users/${id}/deactivate`);
  return response.data;
}

export async function getAdminCoordinators(params = {}) {
  const response = await axiosInstance.get('/api/admin/coordinators', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function createCoordinator(payload) {
  const response = await axiosInstance.post('/api/admin/coordinators', payload);
  return response.data;
}

export async function updateCoordinatorAreas(id, assignedAreas) {
  const response = await axiosInstance.put(`/api/admin/coordinators/${id}/areas`, {
    assignedAreas
  });
  return response.data;
}

export async function approveCoordinator(id, payload = {}) {
  const response = await axiosInstance.patch(`/api/admin/coordinators/${id}/approve`, {
    remarks: payload?.remarks?.trim() || null,
    assignedAreas: Array.isArray(payload?.assignedAreas) ? payload.assignedAreas : undefined
  });
  return response.data;
}

export async function rejectCoordinator(id, reason) {
  const response = await axiosInstance.patch(`/api/admin/coordinators/${id}/reject`, {
    reason
  });
  return response.data;
}

export async function getAdminOrganizations(params = {}) {
  const response = await axiosInstance.get('/api/admin/partners', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getAdminOrganizationById(id) {
  const response = await axiosInstance.get(`/api/admin/partners/${id}`);
  return response.data;
}

export async function approveAdminOrganization(id, remarks = '') {
  const response = await axiosInstance.patch(`/api/admin/partners/${id}/approve`, {
    remarks: remarks?.trim() || null
  });
  return response.data;
}

export async function rejectAdminOrganization(id, reason) {
  const response = await axiosInstance.patch(`/api/admin/partners/${id}/reject`, {
    reason
  });
  return response.data;
}

export async function fetchAdminPartnerCertificateBlob(id) {
  const response = await axiosInstance.get(`/api/admin/partners/${id}/certificate`, {
    responseType: 'blob'
  });
  return {
    url: URL.createObjectURL(response.data),
    contentType: response.data.type
  };
}
