import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function confirmPickup(taskId, remarks) {
  const response = await axiosInstance.patch(`/api/volunteer/tasks/${taskId}/pickup`, {
    remarks: remarks || null
  });
  return response.data;
}

export async function recordDelivery(taskId, payload) {
  const response = await axiosInstance.patch(`/api/volunteer/tasks/${taskId}/deliver`, payload);
  return response.data;
}

export async function reportDeliveryDiscrepancy(taskId, payload) {
  const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/discrepancy`, payload);
  return response.data;
}

export async function submitAcknowledgement(taskId, acknowledgementCode) {
  const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/acknowledge`, {
    acknowledgementCode
  });
  return response.data;
}

export async function submitDeliveryProof(taskId, payload, file = null) {
  if (file) {
    const formData = new FormData();
    if (payload.remarks) formData.append('remarks', payload.remarks);
    if (payload.acknowledgementNotes) formData.append('acknowledgementNotes', payload.acknowledgementNotes);
    if (payload.proofUrl) formData.append('proofUrl', payload.proofUrl);
    formData.append('file', file);
    const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/proof`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    });
    return response.data;
  }
  const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/proof`, payload);
  return response.data;
}

export async function requestCoordinatorReview(taskId, reason) {
  const response = await axiosInstance.post(`/api/volunteer/tasks/${taskId}/request-review`, {
    reason
  });
  return response.data;
}

export async function getPendingDeliveries(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/deliveries/pending', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getCoordinatorDeliveries(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/deliveries', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getDeliveryDetails(dispatchId) {
  const response = await axiosInstance.get(`/api/coordinator/deliveries/${dispatchId}`);
  return response.data;
}

export async function generateAcknowledgementCode(dispatchId) {
  const response = await axiosInstance.post(`/api/coordinator/dispatch/${dispatchId}/acknowledgement-code`);
  return response.data;
}

export async function confirmDelivery(dispatchId, reviewRemarks) {
  const response = await axiosInstance.patch(`/api/coordinator/deliveries/${dispatchId}/confirm`, {
    reviewRemarks
  });
  return response.data;
}

export async function rejectDeliveryEvidence(dispatchId, reason) {
  const response = await axiosInstance.patch(`/api/coordinator/deliveries/${dispatchId}/reject`, {
    reason
  });
  return response.data;
}

export async function getPartnerContributions(params = {}) {
  const response = await axiosInstance.get('/api/partner/contributions', {
    params: cleanParams(params)
  });
  return response.data;
}
