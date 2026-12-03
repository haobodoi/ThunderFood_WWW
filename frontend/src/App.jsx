import { lazy, Suspense } from 'react';
import { Route, Routes } from 'react-router-dom';
import PublicLayout from './layouts/PublicLayout.jsx';
import DashboardLayout from './layouts/DashboardLayout.jsx';
import ScrollToTop from './components/ScrollToTop.jsx';
import ProtectedRoute from './routes/ProtectedRoute.jsx';
import GuestRoute from './routes/GuestRoute.jsx';
import HomePage from './pages/HomePage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import ForbiddenPage from './pages/ForbiddenPage.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import CustomerHomePage from './pages/customer/CustomerHomePage.jsx';
import CustomerProfilePage from './pages/customer/CustomerProfilePage.jsx';
import AccountSettingsPage from './pages/AccountSettingsPage.jsx';
import MyRestaurantsPage from './pages/partner/MyRestaurantsPage.jsx';
import RestaurantRegisterPage from './pages/partner/RestaurantRegisterPage.jsx';
import RestaurantProfileUpdatePage from './pages/partner/RestaurantProfileUpdatePage.jsx';
import RestaurantDetailPage from './pages/customer/RestaurantDetailPage.jsx';
import RestaurantMenuPage from './pages/partner/RestaurantMenuPage.jsx';
import AdminOrdersPage, { AdminOrderDetailPage } from './pages/admin/AdminOrdersPage.jsx';
import AdminCatalogPage from './pages/admin/AdminCatalogPage.jsx';
import AdminUsersPage, { AdminUserDetailPage } from './pages/admin/AdminUsersPage.jsx';
import { AdminActivityPage, AdminStoresPage, AdminComplaintsPage } from './pages/admin/AdminOperationsPage.jsx';
import RestaurantReviewListPage from './pages/admin/RestaurantReviewListPage.jsx';
import RestaurantReviewDetailPage from './pages/admin/RestaurantReviewDetailPage.jsx';
import AdminProfileUpdatesPage, { AdminProfileUpdateDetailPage } from './pages/admin/AdminProfileUpdatesPage.jsx';
import CartPage from './pages/customer/CartPage.jsx';
import ReviewManagementPage from './pages/ReviewManagementPage.jsx';
import CheckoutPage from './pages/customer/CheckoutPage.jsx';
import MultiCheckoutPage from './pages/customer/MultiCheckoutPage.jsx';
import OrdersPage from './pages/customer/OrdersPage.jsx';
import OrderDetailPage from './pages/customer/OrderDetailPage.jsx';
import OrderReviewPage from './pages/customer/OrderReviewPage.jsx';
import PolicyChatPage from './pages/customer/PolicyChatPage.jsx';
import PartnerOrdersPage from './pages/partner/PartnerOrdersPage.jsx';
import { ROLES } from './utils/roleUtils.js';

const AdminHomePage = lazy(() => import('./pages/admin/AdminHomePage.jsx'));
const AdminReviewReportsPage = lazy(() => import('./pages/admin/AdminReviewReportsPage.jsx'));
const loading = <p role="status">Đang tải trang…</p>;

export default function App() {
  return (
    <>
      <ScrollToTop />
      <Routes>
        <Route element={<PublicLayout />}>
          <Route path="/" element={<HomePage />} />
          <Route path="/restaurants/:id" element={<RestaurantDetailPage />} />

          <Route element={<GuestRoute />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
          </Route>

          <Route element={<ProtectedRoute roles={[ROLES.CUSTOMER]} />}>
            <Route path="/customer" element={<CustomerHomePage />} />
            <Route path="/customer/profile" element={<CustomerProfilePage />} />
            <Route path="/customer/cart" element={<CartPage />} />
            <Route path="/customer/checkout/all" element={<MultiCheckoutPage />} />
            <Route path="/customer/checkout/:cartId" element={<CheckoutPage />} />
            <Route path="/customer/orders" element={<OrdersPage />} />
            <Route path="/customer/orders/:id" element={<OrderDetailPage />} />
            <Route path="/customer/orders/:id/review" element={<OrderReviewPage />} />
            <Route path="/customer/reviews" element={<ReviewManagementPage />} />
            <Route path="/customer/assistant" element={<PolicyChatPage />} />
          </Route>

          <Route path="/403" element={<ForbiddenPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>

        <Route element={<ProtectedRoute roles={[ROLES.RESTAURANT_PARTNER]} />}>
          <Route element={<DashboardLayout area="partner" />}>
            <Route path="/partner" element={<MyRestaurantsPage />} />
            <Route
              path="/partner/statistics"
              element={
                <Suspense fallback={loading}>
                  <AdminHomePage area="partner" />
                </Suspense>
              }
            />
            <Route path="/partner/orders" element={<PartnerOrdersPage />} />
            <Route path="/partner/reviews" element={<ReviewManagementPage area="partner" />} />
            <Route path="/partner/restaurants/:restaurantId/menu" element={<RestaurantMenuPage />} />
            <Route path="/partner/restaurants/:restaurantId/profile-update" element={<RestaurantProfileUpdatePage />} />
            <Route path="/partner/register" element={<RestaurantRegisterPage />} />
            <Route path="/partner/register/:id" element={<RestaurantRegisterPage />} />
            <Route path="/partner/account" element={<AccountSettingsPage />} />
          </Route>
        </Route>

        <Route element={<ProtectedRoute roles={[ROLES.ADMIN, ROLES.STAFF]} />}>
          <Route element={<DashboardLayout area="admin" />}>
            <Route
              path="/admin"
              element={
                <Suspense fallback={loading}>
                  <AdminHomePage />
                </Suspense>
              }
            />
            <Route
              path="/admin/analytics"
              element={
                <Suspense fallback={loading}>
                  <AdminHomePage analytics />
                </Suspense>
              }
            />
            <Route path="/admin/orders" element={<AdminOrdersPage />} />
            <Route path="/admin/orders/:id" element={<AdminOrderDetailPage />} />
            <Route path="/admin/catalog" element={<AdminCatalogPage />} />
            <Route element={<ProtectedRoute roles={[ROLES.ADMIN]} />}>
              <Route path="/admin/users" element={<AdminUsersPage />} />
              <Route path="/admin/users/:id" element={<AdminUserDetailPage />} />
              <Route path="/admin/activity" element={<AdminActivityPage />} />
              <Route path="/admin/stores" element={<AdminStoresPage />} />
              <Route path="/admin/complaints" element={<AdminComplaintsPage />} />
              <Route
                path="/admin/review-reports"
                element={
                  <Suspense fallback={loading}>
                    <AdminReviewReportsPage />
                  </Suspense>
                }
              />
              <Route path="/admin/restaurants" element={<RestaurantReviewListPage />} />
              <Route path="/admin/restaurants/:id" element={<RestaurantReviewDetailPage />} />
              <Route path="/admin/restaurant-profile-updates" element={<AdminProfileUpdatesPage />} />
              <Route path="/admin/restaurant-profile-updates/:id" element={<AdminProfileUpdateDetailPage />} />
            </Route>
          </Route>
        </Route>
      </Routes>
    </>
  );
}
