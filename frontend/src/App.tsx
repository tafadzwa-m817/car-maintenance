import { Routes, Route, Navigate } from 'react-router-dom';
import Layout from './components/Layout';
import ProtectedRoute from './components/ProtectedRoute';
import LoginPage from './pages/LoginPage';
import HomePage from './pages/HomePage';
import DashboardPage from './pages/DashboardPage';
import IncomePage from './pages/IncomePage';
import WorkOrdersPage from './pages/WorkOrdersPage';
import CalendarPage from './pages/CalendarPage';
import AvailabilityPage from './pages/AvailabilityPage';
import ChatPage from './pages/ChatPage';
import NotificationsPage from './pages/NotificationsPage';
import VehiclesPage from './pages/VehiclesPage';
import EquipmentPage from './pages/EquipmentPage';
import SparePartsPage from './pages/SparePartsPage';
import ReportsPage from './pages/ReportsPage';
import PredictivePage from './pages/PredictivePage';
import DigitalTwinPage from './pages/DigitalTwinPage';
import SchedulesPage from './pages/SchedulesPage';
import TimelinePage from './pages/TimelinePage';
import MobilePage from './pages/MobilePage';
import PowerBiPage from './pages/PowerBiPage';
import GpsPage from './pages/GpsPage';
import ChartsPage from './pages/ChartsPage';
import PerformancePage from './pages/PerformancePage';
import InvoicesPage from './pages/InvoicesPage';
import QuotationsPage from './pages/QuotationsPage';
import TechniciansPage from './pages/TechniciansPage';
import GroupsPage from './pages/GroupsPage';
import ClientReportsPage from './pages/ClientReportsPage';
import PremiumPage from './pages/PremiumPage';
import ManagersPage from './pages/ManagersPage';
import UsersPage from './pages/UsersPage';
import RegisterUserPage from './pages/RegisterUserPage';
import SuppliersPage from './pages/SuppliersPage';
import PurchaseOrdersPage from './pages/PurchaseOrdersPage';
import BranchesPage from './pages/BranchesPage';
import AuditLogPage from './pages/AuditLogPage';
import WarrantyPage from './pages/WarrantyPage';
import VehicleHistoryPage from './pages/VehicleHistoryPage';
import ProfilePage from './pages/ProfilePage';
import ForgotPasswordPage from './pages/ForgotPasswordPage';
import SetPasswordPage from './pages/SetPasswordPage';
import AppointmentsPage from './pages/AppointmentsPage';
import ServicePackagesPage from './pages/ServicePackagesPage';
import InspectionTemplatesPage from './pages/InspectionTemplatesPage';
import SupplierClaimsPage from './pages/SupplierClaimsPage';
import CurrencyPage from './pages/CurrencyPage';
import FiscalPage from './pages/FiscalPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/set-password" element={<SetPasswordPage />} />
      {/* Links from older emails still land somewhere useful. */}
      <Route path="/reset-password" element={<SetPasswordPage />} />
      <Route
        element={
          <ProtectedRoute>
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route path="/" element={<HomePage />} />
        <Route path="/dashboard" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><DashboardPage /></ProtectedRoute>} />
        <Route path="/income" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><IncomePage /></ProtectedRoute>} />

        <Route path="/work-orders" element={<WorkOrdersPage />} />
        <Route path="/appointments" element={<AppointmentsPage />} />
        <Route path="/inspection-templates" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><InspectionTemplatesPage /></ProtectedRoute>} />
        <Route path="/service-packages" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><ServicePackagesPage /></ProtectedRoute>} />
        <Route path="/calendar" element={<CalendarPage />} />
        <Route path="/availability" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><AvailabilityPage /></ProtectedRoute>} />
        <Route path="/chat" element={<ChatPage />} />
        <Route path="/notifications" element={<NotificationsPage />} />

        <Route path="/vehicles" element={<VehiclesPage />} />
        <Route path="/equipment" element={<EquipmentPage />} />
        <Route path="/spare-parts" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><SparePartsPage /></ProtectedRoute>} />
        <Route path="/vehicle-history" element={<VehicleHistoryPage />} />
        <Route path="/warranty" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><WarrantyPage /></ProtectedRoute>} />

        <Route path="/suppliers" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><SuppliersPage /></ProtectedRoute>} />
        <Route path="/purchase-orders" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><PurchaseOrdersPage /></ProtectedRoute>} />
        <Route path="/supplier-claims" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><SupplierClaimsPage /></ProtectedRoute>} />

        <Route path="/reports" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><ReportsPage /></ProtectedRoute>} />
        <Route path="/predictive" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><PredictivePage /></ProtectedRoute>} />
        <Route path="/twin" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><DigitalTwinPage /></ProtectedRoute>} />
        <Route path="/schedules" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><SchedulesPage /></ProtectedRoute>} />
        <Route path="/timeline" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><TimelinePage /></ProtectedRoute>} />
        <Route path="/mobile" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><MobilePage /></ProtectedRoute>} />
        <Route path="/powerbi" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><PowerBiPage /></ProtectedRoute>} />
        <Route path="/gps" element={<ProtectedRoute roles={['ADMIN', 'MANAGER', 'MECHANIC']}><GpsPage /></ProtectedRoute>} />
        <Route path="/charts" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><ChartsPage /></ProtectedRoute>} />

        <Route path="/performance" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><PerformancePage /></ProtectedRoute>} />
        <Route path="/invoices" element={<InvoicesPage />} />
        <Route path="/quotations" element={<QuotationsPage />} />
        <Route path="/currencies" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><CurrencyPage /></ProtectedRoute>} />
        <Route path="/fiscal" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><FiscalPage /></ProtectedRoute>} />

        <Route path="/technicians" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><TechniciansPage /></ProtectedRoute>} />
        <Route path="/groups" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><GroupsPage /></ProtectedRoute>} />
        <Route path="/client-reports" element={<ClientReportsPage />} />
        <Route path="/premium" element={<PremiumPage />} />
        <Route path="/managers" element={<ProtectedRoute roles={['ADMIN']}><ManagersPage /></ProtectedRoute>} />
        <Route path="/users" element={<ProtectedRoute roles={['ADMIN']}><UsersPage /></ProtectedRoute>} />
        <Route path="/register-user" element={<ProtectedRoute roles={['ADMIN']}><RegisterUserPage /></ProtectedRoute>} />
        <Route path="/branches" element={<ProtectedRoute roles={['ADMIN', 'MANAGER']}><BranchesPage /></ProtectedRoute>} />
        <Route path="/audit" element={<ProtectedRoute roles={['ADMIN']}><AuditLogPage /></ProtectedRoute>} />

        <Route path="/profile" element={<ProfilePage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
