import { Navigate, Route, Routes } from 'react-router-dom';
import MainLayout from '../layouts/MainLayout';
import HomePage from '../pages/HomePage';
import Login from '../pages/auth/Login';
import Register from '../pages/auth/Register';
import Unauthorized from '../pages/auth/Unauthorized';
import CoordinatorPartnerReview from '../pages/coordinator/CoordinatorPartnerReview';
import CoordinatorPartnersList from '../pages/coordinator/CoordinatorPartnersList';
import CoordinatorNeedCreate from '../pages/coordinator/needs/CoordinatorNeedCreate';
import CoordinatorNeedDetails from '../pages/coordinator/needs/CoordinatorNeedDetails';
import CoordinatorNeedEdit from '../pages/coordinator/needs/CoordinatorNeedEdit';
import CoordinatorNeedsList from '../pages/coordinator/needs/CoordinatorNeedsList';
import RoleDashboardPlaceholder from '../pages/dashboards/RoleDashboardPlaceholder';
import PartnerOrganizationProfile from '../pages/partner/PartnerOrganizationProfile';
import PartnerOrganizationRegister from '../pages/partner/PartnerOrganizationRegister';
import { ROLES } from '../utils/constants';
import ProtectedRoute from './ProtectedRoute';
import RoleBasedRoute from './RoleBasedRoute';

export default function AppRoutes() {
  return (
    <MainLayout>
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/unauthorized" element={<Unauthorized />} />

        <Route element={<ProtectedRoute />}>
          <Route element={<RoleBasedRoute allowedRoles={[ROLES.COORDINATOR]} />}>
            <Route
              path="/coordinator/dashboard"
              element={<RoleDashboardPlaceholder expectedRole={ROLES.COORDINATOR} />}
            />
            <Route path="/coordinator/partners" element={<CoordinatorPartnersList />} />
            <Route path="/coordinator/partners/:id" element={<CoordinatorPartnerReview />} />
            <Route path="/coordinator/needs" element={<CoordinatorNeedsList />} />
            <Route path="/coordinator/needs/create" element={<CoordinatorNeedCreate />} />
            <Route path="/coordinator/needs/:id" element={<CoordinatorNeedDetails />} />
            <Route path="/coordinator/needs/:id/edit" element={<CoordinatorNeedEdit />} />
          </Route>

          <Route element={<RoleBasedRoute allowedRoles={[ROLES.PARTNER]} />}>
            <Route
              path="/partner/dashboard"
              element={<RoleDashboardPlaceholder expectedRole={ROLES.PARTNER} />}
            />
            <Route path="/partner/organization" element={<PartnerOrganizationProfile />} />
            <Route
              path="/partner/organization/register"
              element={<PartnerOrganizationRegister />}
            />
          </Route>

          <Route element={<RoleBasedRoute allowedRoles={[ROLES.VOLUNTEER]} />}>
            <Route
              path="/volunteer/dashboard"
              element={<RoleDashboardPlaceholder expectedRole={ROLES.VOLUNTEER} />}
            />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </MainLayout>
  );
}
