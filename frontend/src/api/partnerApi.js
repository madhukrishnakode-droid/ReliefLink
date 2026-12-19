import axiosInstance from './axiosInstance';

export async function registerOrganization(payload, certificateFile = null) {
  if (certificateFile) {
    const formData = new FormData();
    formData.append(
      'data',
      new Blob([JSON.stringify(payload)], { type: 'application/json' })
    );
    formData.append('certificate', certificateFile);
    const response = await axiosInstance.post('/api/partners', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    });
    return response.data;
  }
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

export async function uploadMyCertificate(certificateFile, certificateNumber = '') {
  const formData = new FormData();
  if (certificateNumber?.trim()) {
    formData.append('certificateNumber', certificateNumber.trim());
  }
  formData.append('certificate', certificateFile);
  const response = await axiosInstance.post('/api/partners/me/certificate', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  });
  return response.data;
}

export async function fetchMyCertificateBlob() {
  const response = await axiosInstance.get('/api/partners/me/certificate', {
    responseType: 'blob'
  });
  return {
    url: URL.createObjectURL(response.data),
    contentType: response.data.type
  };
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
  const response = await axiosInstance.patch(`/api/admin/partners/${id}/approve`, {
    remarks: remarks?.trim() || null
  });
  return response.data;
}

export async function rejectOrganization(id, reason) {
  const response = await axiosInstance.patch(`/api/admin/partners/${id}/reject`, {
    reason
  });
  return response.data;
}
