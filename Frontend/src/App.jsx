import { Navigate, Route, Routes } from 'react-router-dom';
import AppLayout from './components/AppLayout';
import ProtectedRoute from './components/ProtectedRoute';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import DashboardPage from './pages/DashboardPage';
import PartnersPage from './pages/PartnersPage';
import NeedsPage from './pages/NeedsPage';
import OffersPage from './pages/OffersPage';
import AllocationsPage from './pages/AllocationsPage';
import DispatchesPage from './pages/DispatchesPage';
import FulfilmentReportPage from './pages/FulfilmentReportPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />

      <Route
        element={
          <ProtectedRoute>
            <AppLayout />
          </ProtectedRoute>
        }
      >
        <Route index element={<DashboardPage />} />
        <Route path="/partners" element={<PartnersPage />} />
        <Route path="/needs" element={<NeedsPage />} />
        <Route path="/offers" element={<OffersPage />} />
        <Route path="/allocations" element={<AllocationsPage />} />
        <Route path="/dispatches" element={<DispatchesPage />} />
        <Route path="/reports/fulfilment" element={<FulfilmentReportPage />} />
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
