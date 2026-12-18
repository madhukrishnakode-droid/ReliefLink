import axiosClient from './axiosClient';

export async function loginUser({ email, password }) {
  const response = await axiosClient.post('/api/auth/login', { email, password });
  return response.data;
}

export async function registerUser({ name, email, password, role }) {
  const response = await axiosClient.post('/api/auth/register', {
    name,
    email,
    password,
    role,
  });
  return response.data;
}
