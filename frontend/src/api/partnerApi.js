import apiClient from './axiosConfig';

export const partnerApi = {
  getMyProfile: () => apiClient.get('/api/partners/me').then((res) => res.data),
  updateMyProfile: (payload) => apiClient.patch('/api/partners/me', payload).then((res) => res.data),
  getMyVerification: () => apiClient.get('/api/partners/me/verification').then((res) => res.data),
  resubmitVerification: () => apiClient.post('/api/partners/me/resubmit').then((res) => res.data),
  getDashboard: () => apiClient.get('/api/partners/me/dashboard').then((res) => res.data),

  uploadMyCertificate: (file, certificateNumber) => {
    const formData = new FormData();
    formData.append('certificate', file);
    if (certificateNumber) formData.append('certificateNumber', certificateNumber);
    return apiClient
      .post('/api/partners/me/certificate', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      })
      .then((res) => res.data);
  },

  fetchMyCertificateBlob: async () => {
    const res = await apiClient.get('/api/partners/me/certificate', { responseType: 'blob' });
    return { url: URL.createObjectURL(res.data), type: res.data.type };
  },

  fetchPartnerCertificateBlob: async (partnerId) => {
    const res = await apiClient.get(`/api/partners/${partnerId}/certificate`, { responseType: 'blob' });
    return { url: URL.createObjectURL(res.data), type: res.data.type };
  },

  // Reviewer APIs
  listPartners: (params = {}) =>
    apiClient.get('/api/partners', { params }).then((res) => res.data),
  getPartnerById: (id) => apiClient.get(`/api/partners/${id}`).then((res) => res.data),
  verifyPartner: (id, payload) =>
    apiClient.patch(`/api/partners/${id}/verification`, payload).then((res) => res.data)
};
