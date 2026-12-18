import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

export async function getEligibleNeedsForMatching(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/matching/needs', {
    params: cleanParams(params)
  });
  return response.data;
}

export async function getMatchingOffersForNeed(needId, params = {}) {
  const response = await axiosInstance.get(`/api/coordinator/matching/needs/${needId}/offers`, {
    params: cleanParams(params)
  });
  return response.data;
}
