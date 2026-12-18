import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function createOffer(payload) {
  const response = await axiosInstance.post('/api/partner/offers', payload);
  return response.data;
}

export async function getMyOffers(params = {}) {
  const response = await axiosInstance.get('/api/partner/offers', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getMyOfferById(id) {
  const response = await axiosInstance.get(`/api/partner/offers/${id}`);
  return response.data;
}

export async function updateOffer(id, payload) {
  const response = await axiosInstance.put(`/api/partner/offers/${id}`, payload);
  return response.data;
}

export async function withdrawOffer(id, reason) {
  const response = await axiosInstance.patch(`/api/partner/offers/${id}/withdraw`, {
    reason
  });
  return response.data;
}

export async function getCoordinatorOffers(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/offers', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getCoordinatorOfferById(id) {
  const response = await axiosInstance.get(`/api/coordinator/offers/${id}`);
  return response.data;
}
