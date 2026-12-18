import axiosClient from './axiosClient';

export async function fetchHealthStatus() {
  const response = await axiosClient.get('/api/health');
  return response.data;
}
