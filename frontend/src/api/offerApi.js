import apiClient from './axiosConfig';

export const offerApi = {
  createOffer: (payload) => apiClient.post('/api/offers', payload).then((res) => res.data),
  getMyOffers: (params = {}) => apiClient.get('/api/offers/me', { params }).then((res) => res.data),
  getOfferById: (id) => apiClient.get(`/api/offers/${id}`).then((res) => res.data),
  updateQuantity: (id, quantity) =>
    apiClient.patch(`/api/offers/${id}/quantity`, { quantity }).then((res) => res.data),
  cancelOffer: (id) => apiClient.patch(`/api/offers/${id}/cancel`).then((res) => res.data)
};
