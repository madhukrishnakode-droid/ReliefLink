import axiosClient from './axiosClient';

/**
 * POST /api/partners — Partner applicant registers partner profile (201, 400)
 */
export async function registerPartner(payload) {
  const response = await axiosClient.post('/api/partners', payload);
  return response.data;
}

/**
 * POST /api/needs — Coordinator creates a community need (201, 403)
 */
export async function createNeed(payload) {
  const response = await axiosClient.post('/api/needs', payload);
  return response.data;
}

/**
 * GET /api/needs?status=OPEN&area=&page=0 — Coordinator searches needs (200)
 */
export async function searchNeeds({ status = 'OPEN', area = '', page = 0 } = {}) {
  const params = {
    status: status ?? '',
    area: area ?? '',
    page: Number.isFinite(Number(page)) ? Number(page) : 0,
  };
  const response = await axiosClient.get('/api/needs', { params });
  return response.data;
}

/**
 * POST /api/offers — Verified partner publishes a resource offer (201, 403)
 */
export async function publishOffer(payload) {
  const response = await axiosClient.post('/api/offers', payload);
  return response.data;
}

/**
 * POST /api/needs/{id}/allocations — Coordinator allocates offer quantity to a need (201, 409, 422)
 */
export async function allocateOfferToNeed(needId, payload) {
  const response = await axiosClient.post(`/api/needs/${encodeURIComponent(needId)}/allocations`, payload);
  return response.data;
}

/**
 * POST /api/dispatches — Coordinator creates a volunteer dispatch task (201, 403)
 */
export async function createDispatch(payload) {
  const response = await axiosClient.post('/api/dispatches', payload);
  return response.data;
}

/**
 * PATCH /api/dispatches/{id}/status — Assigned volunteer updates pickup/delivery status (200, 403, 409)
 */
export async function updateDispatchStatus(dispatchId, payload) {
  const response = await axiosClient.patch(`/api/dispatches/${encodeURIComponent(dispatchId)}/status`, payload);
  return response.data;
}

/**
 * POST /api/dispatches/{id}/confirm-delivery — Volunteer/Coordinator records delivery acknowledgement (201, 422)
 */
export async function confirmDelivery(dispatchId, payload) {
  const response = await axiosClient.post(
    `/api/dispatches/${encodeURIComponent(dispatchId)}/confirm-delivery`,
    payload
  );
  return response.data;
}

/**
 * GET /api/reports/fulfilment — Coordinator views verified fulfilment report (200, 403)
 */
export async function getFulfilmentReport() {
  const response = await axiosClient.get('/api/reports/fulfilment');
  return response.data;
}
