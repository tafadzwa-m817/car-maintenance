import type { ReactElement } from 'react';
import HomeIcon from '@mui/icons-material/Home';
import DashboardIcon from '@mui/icons-material/Dashboard';
import PaidIcon from '@mui/icons-material/Paid';
import BuildIcon from '@mui/icons-material/Build';
import CalendarMonthIcon from '@mui/icons-material/CalendarMonth';
import EventAvailableIcon from '@mui/icons-material/EventAvailable';
import ForumIcon from '@mui/icons-material/Forum';
import NotificationsIcon from '@mui/icons-material/Notifications';
import DirectionsCarIcon from '@mui/icons-material/DirectionsCar';
import PrecisionManufacturingIcon from '@mui/icons-material/PrecisionManufacturing';
import Inventory2Icon from '@mui/icons-material/Inventory2';
import AssessmentIcon from '@mui/icons-material/Assessment';
import InsightsIcon from '@mui/icons-material/Insights';
import DeviceHubIcon from '@mui/icons-material/DeviceHub';
import ScheduleIcon from '@mui/icons-material/Schedule';
import TimelineIcon from '@mui/icons-material/Timeline';
import PhoneIphoneIcon from '@mui/icons-material/PhoneIphone';
import BarChartIcon from '@mui/icons-material/BarChart';
import GpsFixedIcon from '@mui/icons-material/GpsFixed';
import PieChartIcon from '@mui/icons-material/PieChart';
import TrendingUpIcon from '@mui/icons-material/TrendingUp';
import ReceiptIcon from '@mui/icons-material/Receipt';
import RequestQuoteIcon from '@mui/icons-material/RequestQuote';
import EngineeringIcon from '@mui/icons-material/Engineering';
import GroupsIcon from '@mui/icons-material/Groups';
import DescriptionIcon from '@mui/icons-material/Description';
import WorkspacePremiumIcon from '@mui/icons-material/WorkspacePremium';
import SupervisorAccountIcon from '@mui/icons-material/SupervisorAccount';
import PeopleIcon from '@mui/icons-material/People';
import PersonAddIcon from '@mui/icons-material/PersonAdd';
import LocalShippingIcon from '@mui/icons-material/LocalShipping';
import ShoppingCartIcon from '@mui/icons-material/ShoppingCart';
import HistoryIcon from '@mui/icons-material/History';
import VerifiedIcon from '@mui/icons-material/Verified';
import StorefrontIcon from '@mui/icons-material/Storefront';
import FactCheckIcon from '@mui/icons-material/FactCheck';
import EventNoteIcon from '@mui/icons-material/EventNote';
import ChecklistIcon from '@mui/icons-material/Checklist';
import Inventory2OutlinedIcon from '@mui/icons-material/Inventory2Outlined';
import CurrencyExchangeIcon from '@mui/icons-material/CurrencyExchange';
import ReceiptLongIcon from '@mui/icons-material/ReceiptLong';
import GavelIcon from '@mui/icons-material/Gavel';
import type { Role } from './types';

export interface NavItem {
  label: string;
  path: string;
  icon: ReactElement;
  roles?: Role[]; // if omitted, visible to all authenticated users
}

export interface NavGroup {
  heading: string;
  items: NavItem[];
}

const STAFF: Role[] = ['ADMIN', 'MANAGER'];

export const navGroups: NavGroup[] = [
  {
    heading: 'General',
    items: [
      { label: 'Home', path: '/', icon: <HomeIcon /> },
      { label: 'Dashboard', path: '/dashboard', icon: <DashboardIcon />, roles: STAFF },
      { label: 'Income Dashboard', path: '/income', icon: <PaidIcon />, roles: STAFF },
    ],
  },
  {
    heading: 'Operations',
    items: [
      { label: 'Work Orders', path: '/work-orders', icon: <BuildIcon /> },
      { label: 'Bookings', path: '/appointments', icon: <EventNoteIcon /> },
      { label: 'Inspection Templates', path: '/inspection-templates', icon: <ChecklistIcon />, roles: STAFF },
      { label: 'Service Packages', path: '/service-packages', icon: <Inventory2OutlinedIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Schedule Calendar', path: '/calendar', icon: <CalendarMonthIcon /> },
      { label: 'Availability', path: '/availability', icon: <EventAvailableIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Team Chat', path: '/chat', icon: <ForumIcon /> },
      { label: 'Notifications', path: '/notifications', icon: <NotificationsIcon /> },
    ],
  },
  {
    heading: 'Assets & Equipment',
    items: [
      { label: 'Vehicles', path: '/vehicles', icon: <DirectionsCarIcon /> },
      { label: 'Equipment', path: '/equipment', icon: <PrecisionManufacturingIcon /> },
      { label: 'Spare Parts', path: '/spare-parts', icon: <Inventory2Icon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Service History', path: '/vehicle-history', icon: <HistoryIcon /> },
      { label: 'Warranty', path: '/warranty', icon: <VerifiedIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
    ],
  },
  {
    heading: 'Purchasing',
    items: [
      { label: 'Suppliers', path: '/suppliers', icon: <StorefrontIcon />, roles: STAFF },
      { label: 'Purchase Orders', path: '/purchase-orders', icon: <ShoppingCartIcon />, roles: STAFF },
      { label: 'Supplier Claims', path: '/supplier-claims', icon: <GavelIcon />, roles: STAFF },
    ],
  },
  {
    heading: 'Intelligence',
    items: [
      { label: 'Reports', path: '/reports', icon: <AssessmentIcon />, roles: STAFF },
      { label: 'Predictive Maintenance', path: '/predictive', icon: <InsightsIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Digital Twin', path: '/twin', icon: <DeviceHubIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Maintenance Schedule', path: '/schedules', icon: <ScheduleIcon />, roles: STAFF },
      { label: 'Equipment Timeline', path: '/timeline', icon: <TimelineIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Mobile Workflow', path: '/mobile', icon: <PhoneIphoneIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Power BI', path: '/powerbi', icon: <BarChartIcon />, roles: STAFF },
      { label: 'GPS Tracking', path: '/gps', icon: <GpsFixedIcon />, roles: ['ADMIN', 'MANAGER', 'MECHANIC'] },
      { label: 'Charts', path: '/charts', icon: <PieChartIcon />, roles: STAFF },
    ],
  },
  {
    heading: 'Management',
    items: [
      { label: 'Performance Analysis', path: '/performance', icon: <TrendingUpIcon />, roles: STAFF },
      { label: 'Invoices', path: '/invoices', icon: <ReceiptIcon /> },
      { label: 'Quotations', path: '/quotations', icon: <RequestQuoteIcon /> },
      { label: 'Currencies', path: '/currencies', icon: <CurrencyExchangeIcon />, roles: STAFF },
      { label: 'Fiscalisation', path: '/fiscal', icon: <ReceiptLongIcon />, roles: STAFF },
    ],
  },
  {
    heading: 'User Management',
    items: [
      { label: 'Technicians', path: '/technicians', icon: <EngineeringIcon />, roles: STAFF },
      { label: 'Groups', path: '/groups', icon: <GroupsIcon />, roles: STAFF },
      { label: 'Client Reports', path: '/client-reports', icon: <DescriptionIcon /> },
      { label: 'Premium Maintenance', path: '/premium', icon: <WorkspacePremiumIcon /> },
      { label: 'Manage Managers', path: '/managers', icon: <SupervisorAccountIcon />, roles: ['ADMIN'] },
      { label: 'Manage Users', path: '/users', icon: <PeopleIcon />, roles: ['ADMIN'] },
      { label: 'Register User', path: '/register-user', icon: <PersonAddIcon />, roles: ['ADMIN'] },
      { label: 'Branches', path: '/branches', icon: <LocalShippingIcon />, roles: STAFF },
      { label: 'Audit Trail', path: '/audit', icon: <FactCheckIcon />, roles: ['ADMIN'] },
    ],
  },
];
