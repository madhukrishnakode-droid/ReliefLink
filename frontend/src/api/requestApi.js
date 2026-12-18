import apiClient from './axiosConfig';

export const requestApi = {
  getOpenRequests: (params = {}) =>
    apiClient.get('/api/requests/open', { params }).then((res) => res.data),

  getAllRequests: (params = {}) =>
    apiClient.get('/api/requests', { params }).then((res) => res.data),

  createRequest: (payload) =>
    apiClient.post('/api/requests', payload).then((res) => res.data),

  closeRequest: (id) =>
    apiClient.patch(`/api/requests/${id}/close`).then((res) => res.data),

  donateToRequest: (requestId, payload) =>
    apiClient.post(`/api/requests/${requestId}/donate`, payload).then((res) => res.data),

  getMyDonations: () =>
    apiClient.get('/api/requests/donations/me').then((res) => res.data),

  getAllDonations: () =>
    apiClient.get('/api/requests/donations').then((res) => res.data),

  assignVolunteer: (donationId, volunteerName) =>
    apiClient
      .patch(`/api/requests/donations/${donationId}/dispatch`, { volunteerName })
      .then((res) => res.data),

  uploadProof: (donationId, file, proofNotes) => {
    const formData = new FormData();
    formData.append('proofImage', file);
    if (proofNotes && proofNotes.trim()) {
      formData.append('proofNotes', proofNotes.trim());
    }
    return apiClient
      .post(`/api/requests/donations/${donationId}/proof`, formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      })
      .then((res) => res.data);
  },

  fetchProofImageUrl: async (donationId) => {
    const res = await apiClient.get(`/api/requests/donations/${donationId}/proof-image`, {
      responseType: 'blob'
    });
    return URL.createObjectURL(res.data);
  }
};
