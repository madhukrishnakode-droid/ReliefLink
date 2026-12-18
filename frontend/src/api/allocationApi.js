import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function createAllocation(payload) {
  const response = await axiosInstance.post('/api/coordinator/allocations', payload);
  return response.data;
}

export async function getCoordinatorAllocations(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/allocations', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getCoordinatorAllocationById(id) {
  const response = await axiosInstance.get(`/api/coordinator/allocations/${id}`);
  return response.data;
}

export async function cancelAllocation(id, reason) {
  const response = await axiosInstance.patch(`/api/coordinator/allocations/${id}/cancel`, {
    reason
  });
  return response.data;
}

export async function getPartnerAllocations(params = {}) {
  const response = await axiosInstance.get('/api/partner/allocations', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getPartnerAllocationById(id) {
  const response = await axiosInstance.get(`/api/partner/allocations/${id}`);
  return response.data;
}
