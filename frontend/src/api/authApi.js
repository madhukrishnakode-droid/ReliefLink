import axiosInstance from './axiosInstance';

export async function registerUser(payload) {
  const response = await axiosInstance.post('/api/auth/register', payload);
  return response.data;
}

export async function loginUser(credentials) {
  const response = await axiosInstance.post('/api/auth/login', credentials);
  return response.data;
}

export async function getCurrentUser() {
  const response = await axiosInstance.get('/api/auth/me');
  return response.data;
}

export async function getCoordinatorRegistrationStatus() {
  const response = await axiosInstance.get('/api/coordinator/registration/status');
  return response.data;
}

export async function resubmitCoordinatorRegistration(payload) {
  const response = await axiosInstance.post('/api/coordinator/registration/resubmit', payload);
  return response.data;
}
