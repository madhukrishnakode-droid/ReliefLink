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
import CoordinatorOfferDetails from '../pages/coordinator/offers/CoordinatorOfferDetails';
import CoordinatorOffersList from '../pages/coordinator/offers/CoordinatorOffersList';
import CoordinatorAllocationDetails from '../pages/coordinator/allocations/CoordinatorAllocationDetails';
import CoordinatorAllocationsList from '../pages/coordinator/allocations/CoordinatorAllocationsList';
import CoordinatorDeliveriesList from '../pages/coordinator/deliveries/CoordinatorDeliveriesList';
import CoordinatorDeliveryDetails from '../pages/coordinator/deliveries/CoordinatorDeliveryDetails';
import CoordinatorDispatchCreate from '../pages/coordinator/dispatch/CoordinatorDispatchCreate';
import CoordinatorDispatchDetails from '../pages/coordinator/dispatch/CoordinatorDispatchDetails';
import CoordinatorDispatchList from '../pages/coordinator/dispatch/CoordinatorDispatchList';
import CoordinatorMatchingNeeds from '../pages/coordinator/matching/CoordinatorMatchingNeeds';
import CoordinatorMatchingOffers from '../pages/coordinator/matching/CoordinatorMatchingOffers';
import CoordinatorVolunteersList from '../pages/coordinator/volunteers/CoordinatorVolunteersList';
import RoleDashboardPlaceholder from '../pages/dashboards/RoleDashboardPlaceholder';
import PartnerOrganizationProfile from '../pages/partner/PartnerOrganizationProfile';
import PartnerOrganizationRegister from '../pages/partner/PartnerOrganizationRegister';
import PartnerAllocationDetails from '../pages/partner/allocations/PartnerAllocationDetails';
import PartnerAllocationsList from '../pages/partner/allocations/PartnerAllocationsList';
import PartnerContributionsList from '../pages/partner/contributions/PartnerContributionsList';
import PartnerOfferCreate from '../pages/partner/offers/PartnerOfferCreate';
import PartnerOfferDetails from '../pages/partner/offers/PartnerOfferDetails';
import PartnerOfferEdit from '../pages/partner/offers/PartnerOfferEdit';
import PartnerOffersList from '../pages/partner/offers/PartnerOffersList';
import VolunteerTaskDetails from '../pages/volunteer/VolunteerTaskDetails';
import VolunteerTasksList from '../pages/volunteer/VolunteerTasksList';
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
            <Route path="/partner/offers" element={<PartnerOffersList />} />
            <Route path="/partner/offers/create" element={<PartnerOfferCreate />} />
            <Route path="/partner/offers/:id" element={<PartnerOfferDetails />} />
            <Route path="/partner/offers/:id/edit" element={<PartnerOfferEdit />} />
            <Route path="/partner/allocations" element={<PartnerAllocationsList />} />
            <Route path="/partner/allocations/:id" element={<PartnerAllocationDetails />} />
            <Route path="/partner/contributions" element={<PartnerContributionsList />} />
          </Route>

          <Route element={<RoleBasedRoute allowedRoles={[ROLES.VOLUNTEER]} />}>
            <Route
              path="/volunteer/dashboard"
              element={<RoleDashboardPlaceholder expectedRole={ROLES.VOLUNTEER} />}
            />
            <Route path="/volunteer/tasks" element={<VolunteerTasksList />} />
            <Route path="/volunteer/tasks/:id" element={<VolunteerTaskDetails />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </MainLayout>
  );
}
