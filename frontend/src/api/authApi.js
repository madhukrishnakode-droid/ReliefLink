import apiClient from './axiosConfig';

export const authApi = {
  login: (payload) => apiClient.post('/api/auth/login', payload).then((res) => res.data),
  registerPartner: (payload, certificateFile) => {
    if (certificateFile) {
      const formData = new FormData();
      formData.append(
        'data',
        new Blob([JSON.stringify(payload)], { type: 'application/json' })
      );
      formData.append('certificate', certificateFile);
      return apiClient
        .post('/api/partners', formData, {
          headers: { 'Content-Type': 'multipart/form-data' }
        })
        .then((res) => res.data);
    }
    return apiClient.post('/api/partners', payload).then((res) => res.data);
  },
  getMe: () => apiClient.get('/api/auth/me').then((res) => res.data)
};
