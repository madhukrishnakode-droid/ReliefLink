import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import LandingPage from './pages/LandingPage';
import Login from './pages/Login';
import PartnerRegister from './pages/PartnerRegister';
import PartnerDashboard from './pages/PartnerDashboard';
import MyResources from './pages/MyResources';
import AddResource from './pages/AddResource';
import ResourceDetails from './pages/ResourceDetails';
import PartnerProfile from './pages/PartnerProfile';
import VerificationStatus from './pages/VerificationStatus';
import ReviewerDashboard from './pages/ReviewerDashboard';
import AidRequests from './pages/AidRequests';
import MyDonationsProofs from './pages/MyDonationsProofs';
import CoordinatorDashboard from './pages/CoordinatorDashboard';

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<PartnerRegister />} />

          <Route
            path="/partner/dashboard"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <PartnerDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/partner/requests"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <AidRequests />
              </ProtectedRoute>
            }
          />
          <Route
            path="/partner/donations"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <MyDonationsProofs />
              </ProtectedRoute>
            }
          />
          <Route
            path="/partner/resources"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <MyResources />
              </ProtectedRoute>
            }
          />
          <Route
            path="/partner/resources/new"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <AddResource />
              </ProtectedRoute>
            }
          />
          <Route
            path="/partner/resources/:id"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <ResourceDetails />
              </ProtectedRoute>
            }
          />
          <Route
            path="/partner/profile"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <PartnerProfile />
              </ProtectedRoute>
            }
          />
          <Route
            path="/partner/verification"
            element={
              <ProtectedRoute allowedRoles={['PARTNER']}>
                <VerificationStatus />
              </ProtectedRoute>
            }
          />

          <Route
            path="/reviewer/dashboard"
            element={
              <ProtectedRoute allowedRoles={['REVIEWER']}>
                <ReviewerDashboard />
              </ProtectedRoute>
            }
          />

          <Route
            path="/coordinator/dashboard"
            element={
              <ProtectedRoute allowedRoles={['COORDINATOR']}>
                <CoordinatorDashboard />
              </ProtectedRoute>
            }
          />

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
