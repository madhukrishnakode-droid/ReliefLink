import axiosInstance from './axiosInstance';

export async function getCoordinatorDashboard(config = {}) {
  const response = await axiosInstance.get('/api/coordinator/dashboard', config);
  return response.data;
}

export async function getPartnerDashboard(config = {}) {
  const response = await axiosInstance.get('/api/partner/dashboard', config);
  return response.data;
}

export async function getVolunteerDashboard(config = {}) {
  const response = await axiosInstance.get('/api/volunteer/dashboard', config);
  return response.data;
}
