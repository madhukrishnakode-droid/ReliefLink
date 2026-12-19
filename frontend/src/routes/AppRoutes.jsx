import { Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { NotificationProvider } from '../context/NotificationContext';
import { TrackingProvider } from '../context/TrackingContext';
import { useAuth } from '../hooks/useAuth';
import MainLayout from '../layouts/MainLayout';
import HomePage from '../pages/HomePage';
import NotFoundPage from '../pages/NotFoundPage';
import Login from '../pages/auth/Login';
import Register from '../pages/auth/Register';
import Unauthorized from '../pages/auth/Unauthorized';
import CoordinatorAccountStatusPage from '../pages/coordinator/CoordinatorAccountStatusPage';
import CoordinatorPartnerReview from '../pages/coordinator/CoordinatorPartnerReview';
import CoordinatorPartnersList from '../pages/coordinator/CoordinatorPartnersList';
import CoordinatorReportsPage from '../pages/coordinator/reports/CoordinatorReportsPage';
import AdminAuditPage from '../pages/admin/AdminAuditPage';
import AdminCoordinatorsPage from '../pages/admin/AdminCoordinatorsPage';
import AdminDashboard from '../pages/admin/AdminDashboard';
import AdminOrganizationsPage from '../pages/admin/AdminOrganizationsPage';
import AdminPartnerReview from '../pages/admin/AdminPartnerReview';
import AdminReportsPage from '../pages/admin/AdminReportsPage';
import AdminUsersPage from '../pages/admin/AdminUsersPage';
import UserProfilePage from '../pages/profile/UserProfilePage';
import VolunteerHistoryPage from '../pages/volunteer/VolunteerHistoryPage';
import NotificationsPage from '../pages/notifications/NotificationsPage';
import CoordinatorNeedCreate from '../pages/coordinator/needs/CoordinatorNeedCreate';
import CoordinatorNeedDetails from '../pages/coordinator/needs/CoordinatorNeedDetails';
import CoordinatorNeedEdit from '../pages/coordinator/needs/CoordinatorNeedEdit';
import CoordinatorNeedsList from '../pages/coordinator/needs/CoordinatorNeedsList';
import CoordinatorOfferDetails from '../pages/coordinator/offers/CoordinatorOfferDetails';
import CoordinatorOffersList from '../pages/coordinator/offers/CoordinatorOffersList';
import CoordinatorAllocationDetails from '../pages/coordinator/allocations/CoordinatorAllocationDetails';
import CoordinatorAllocationsList from '../pages/coordinator/allocations/CoordinatorAllocationsList';
import CoordinatorDashboard from '../pages/coordinator/CoordinatorDashboard';
import CoordinatorDeliveriesList from '../pages/coordinator/deliveries/CoordinatorDeliveriesList';
import CoordinatorDeliveryDetails from '../pages/coordinator/deliveries/CoordinatorDeliveryDetails';
import CoordinatorDispatchCreate from '../pages/coordinator/dispatch/CoordinatorDispatchCreate';
import CoordinatorDispatchDetails from '../pages/coordinator/dispatch/CoordinatorDispatchDetails';
import CoordinatorDispatchList from '../pages/coordinator/dispatch/CoordinatorDispatchList';
import CoordinatorMatchingNeeds from '../pages/coordinator/matching/CoordinatorMatchingNeeds';
import CoordinatorMatchingOffers from '../pages/coordinator/matching/CoordinatorMatchingOffers';
import CoordinatorVolunteersList from '../pages/coordinator/volunteers/CoordinatorVolunteersList';
import PartnerDashboard from '../pages/partner/PartnerDashboard';
import PartnerOrganizationProfile from '../pages/partner/PartnerOrganizationProfile';
import PartnerOrganizationRegister from '../pages/partner/PartnerOrganizationRegister';
import PartnerAllocationDetails from '../pages/partner/allocations/PartnerAllocationDetails';
import PartnerAllocationsList from '../pages/partner/allocations/PartnerAllocationsList';
import PartnerContributionsList from '../pages/partner/contributions/PartnerContributionsList';
import PartnerOfferCreate from '../pages/partner/offers/PartnerOfferCreate';
import PartnerOfferDetails from '../pages/partner/offers/PartnerOfferDetails';
import PartnerOfferEdit from '../pages/partner/offers/PartnerOfferEdit';
import PartnerOffersList from '../pages/partner/offers/PartnerOffersList';
import PartnerReportsPage from '../pages/partner/reports/PartnerReportsPage';
import VolunteerDashboard from '../pages/volunteer/VolunteerDashboard';
import VolunteerTaskDetails from '../pages/volunteer/VolunteerTaskDetails';
import VolunteerTasksList from '../pages/volunteer/VolunteerTasksList';
import DeliveryTrackingPage from '../pages/tracking/DeliveryTrackingPage';
import DeliveryTrackingDetailsPage from '../pages/tracking/DeliveryTrackingDetailsPage';
import { ROLES } from '../utils/constants';
import ProtectedRoute from './ProtectedRoute';
import RoleBasedRoute from './RoleBasedRoute';

function CoordinatorApprovedRoute() {
  const { approvalStatus } = useAuth();
  if (approvalStatus === 'PENDING' || approvalStatus === 'REJECTED') {
    return <Navigate to="/coordinator/status" replace />;
  }
  return <Outlet />;
}

export default function AppRoutes() {
  return (
    <NotificationProvider>
      <TrackingProvider>
        <MainLayout>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/unauthorized" element={<Unauthorized />} />

          <Route element={<ProtectedRoute />}>
            <Route element={<RoleBasedRoute allowedRoles={[ROLES.ADMIN]} />}>
              <Route path="/admin/dashboard" element={<AdminDashboard />} />
              <Route path="/admin/users" element={<AdminUsersPage />} />
              <Route path="/admin/organizations" element={<AdminOrganizationsPage />} />
              <Route path="/admin/organizations/:id" element={<AdminPartnerReview />} />
              <Route path="/admin/coordinators" element={<AdminCoordinatorsPage />} />
              <Route path="/admin/reports" element={<AdminReportsPage />} />
              <Route path="/admin/reports/:reportType" element={<AdminReportsPage />} />
              <Route path="/admin/audit" element={<AdminAuditPage />} />
            </Route>

            <Route element={<RoleBasedRoute allowedRoles={[ROLES.COORDINATOR]} />}>
              <Route path="/coordinator/status" element={<CoordinatorAccountStatusPage />} />
              <Route element={<CoordinatorApprovedRoute />}>
                <Route path="/coordinator/dashboard" element={<CoordinatorDashboard />} />
                <Route path="/coordinator/partners" element={<CoordinatorPartnersList />} />
                <Route path="/coordinator/partners/:id" element={<CoordinatorPartnerReview />} />
                <Route path="/coordinator/needs" element={<CoordinatorNeedsList />} />
                <Route path="/coordinator/needs/create" element={<CoordinatorNeedCreate />} />
                <Route path="/coordinator/needs/:id" element={<CoordinatorNeedDetails />} />
                <Route path="/coordinator/needs/:id/edit" element={<CoordinatorNeedEdit />} />
                <Route path="/coordinator/offers" element={<CoordinatorOffersList />} />
                <Route path="/coordinator/offers/:id" element={<CoordinatorOfferDetails />} />
                <Route path="/coordinator/matching" element={<CoordinatorMatchingNeeds />} />
                <Route path="/coordinator/matching/:needId" element={<CoordinatorMatchingOffers />} />
                <Route path="/coordinator/allocations" element={<CoordinatorAllocationsList />} />
                <Route path="/coordinator/allocations/:id" element={<CoordinatorAllocationDetails />} />
                <Route path="/coordinator/dispatch" element={<CoordinatorDispatchList />} />
                <Route path="/coordinator/dispatch/create" element={<CoordinatorDispatchCreate />} />
                <Route path="/coordinator/dispatch/:id" element={<CoordinatorDispatchDetails />} />
                <Route path="/coordinator/volunteers" element={<CoordinatorVolunteersList />} />
                <Route path="/coordinator/deliveries" element={<CoordinatorDeliveriesList />} />
                <Route path="/coordinator/deliveries/:dispatchId" element={<CoordinatorDeliveryDetails />} />
                <Route path="/coordinator/reports" element={<CoordinatorReportsPage />} />
                <Route path="/coordinator/reports/:reportType" element={<CoordinatorReportsPage />} />
              </Route>
            </Route>

            <Route element={<RoleBasedRoute allowedRoles={[ROLES.PARTNER]} />}>
              <Route path="/partner/dashboard" element={<PartnerDashboard />} />
              <Route path="/partner/organization" element={<PartnerOrganizationProfile />} />
              <Route
                path="/partner/organization/register"
                element={<PartnerOrganizationRegister />}
              />
              <Route path="/partner/offers" element={<PartnerOffersList />} />
              <Route path="/partner/offers/create" element={<PartnerOfferCreate />} />
              <Route path="/partner/offers/:id" element={<PartnerOfferDetails />} />
              <Route path="/partner/offers/:id/edit" element={<PartnerOfferEdit />} />
              <Route path="/partner/allocations" element={<PartnerAllocationsList />} />
              <Route path="/partner/allocations/:id" element={<PartnerAllocationDetails />} />
              <Route path="/partner/contributions" element={<PartnerContributionsList />} />
              <Route path="/partner/reports" element={<PartnerReportsPage />} />
            </Route>

            <Route element={<RoleBasedRoute allowedRoles={[ROLES.VOLUNTEER]} />}>
              <Route path="/volunteer/dashboard" element={<VolunteerDashboard />} />
              <Route path="/volunteer/tasks" element={<VolunteerTasksList />} />
              <Route path="/volunteer/history" element={<VolunteerHistoryPage />} />
              <Route path="/volunteer/tasks/:id" element={<VolunteerTaskDetails />} />
            </Route>

            <Route path="/profile" element={<UserProfilePage />} />
            <Route path="/notifications" element={<NotificationsPage />} />
            <Route path="/tracking" element={<DeliveryTrackingPage />} />
            <Route path="/tracking/:taskId" element={<DeliveryTrackingDetailsPage />} />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </MainLayout>
      </TrackingProvider>
    </NotificationProvider>
  );
}
