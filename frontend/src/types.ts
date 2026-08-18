// Shared types mirroring the backend DTOs.

export type Role = 'ADMIN' | 'MANAGER' | 'MECHANIC' | 'CUSTOMER';

export type JobStatus = 'REQUESTED' | 'ASSIGNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';
export type WorkOrderPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type WorkOrderType = 'CORRECTIVE' | 'PREVENTIVE' | 'INSPECTION';
export type EquipmentStatus = 'OPERATIONAL' | 'UNDER_MAINTENANCE' | 'OUT_OF_SERVICE' | 'RETIRED';
export type ScheduleTrigger = 'TIME' | 'MILEAGE' | 'RUN_HOURS';

export type TokenPurpose = 'INVITATION' | 'RESET';

export interface TokenInfo {
  valid: boolean;
  purpose?: TokenPurpose;
  fullName?: string;
}

export interface CreateUserRequest {
  username: string;
  email: string;
  fullName: string;
  role: Role;
  branchId?: number;
}

export interface AuthResponse {
  token: string | null;
  refreshToken: string | null;
  expiresInSeconds: number;
  username: string;
  fullName: string | null;
  roles: Role[];
  mustChangePassword: boolean;
  /** True when the password was accepted but a second factor is still needed. */
  mfaRequired: boolean;
  mfaToken: string | null;
}

export interface TotpSetup {
  secret: string;
  provisioningUri: string;
  qrCodeDataUri: string;
}

/** Envelope returned by every paged endpoint. */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface UserResponse {
  id: number;
  username: string;
  email: string;
  fullName: string;
  roles: Role[];
  enabled: boolean;
  phone?: string;
  emailNotifications: boolean;
  smsNotifications: boolean;
  mustChangePassword: boolean;
  totpEnabled: boolean;
  locked: boolean;
  branchId?: number;
  lastLoginAt?: string;
}

export interface Vehicle {
  id: number;
  make: string;
  model: string;
  year: number;
  licensePlate: string;
  vin?: string;
  mileage?: number;
  ownerId: number;
  ownerName: string;
}

export interface Equipment {
  id: number;
  name: string;
  category?: string;
  serialNumber?: string;
  manufacturer?: string;
  model?: string;
  status: EquipmentStatus;
  location?: string;
  purchaseDate?: string;
  runHours?: number;
  notes?: string;
  branchId?: number;
}

export interface SparePart {
  id: number;
  partNumber: string;
  name: string;
  category?: string;
  description?: string;
  unitPrice: number;
  quantityInStock: number;
  reorderLevel: number;
  belowReorder: boolean;
  location?: string;
  preferredSupplierId?: number;
  warrantyMonths?: number;
}

export interface WorkOrderPartLine {
  sparePartId: number;
  partName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
  warrantyMonths?: number;
  warrantyUntil?: string;
  underWarranty: boolean;
}

export interface WorkOrder {
  id: number;
  assetType: 'VEHICLE' | 'EQUIPMENT' | 'UNASSIGNED';
  vehicleId?: number;
  equipmentId?: number;
  assetLabel: string;
  description: string;
  status: JobStatus;
  priority: WorkOrderPriority;
  type: WorkOrderType;
  dueDate?: string;
  mechanicId?: number;
  mechanicName?: string;
  workNotes?: string;
  laborHours?: number;
  cost?: number;
  partsCost?: number;
  parts: WorkOrderPartLine[];
  createdAt: string;
  updatedAt?: string;
  completedAt?: string;
  clockedHours?: number;
  turnaroundHours?: number;
  onTime?: boolean | null;
  warrantyUntilDate?: string;
  warrantyUntilMileage?: number;
  underLabourWarranty: boolean;
  warrantyClaim: boolean;
  branchId?: number;
}

export interface MaintenanceSchedule {
  id: number;
  name: string;
  vehicleId?: number;
  equipmentId?: number;
  trigger: ScheduleTrigger;
  intervalValue: number;
  taskDescription?: string;
  active: boolean;
  lastServiceDate?: string;
  lastServiceMileage?: number;
  lastServiceRunHours?: number;
}

export interface CalendarEvent {
  kind: 'WORK_ORDER' | 'AVAILABILITY';
  id: number;
  title: string;
  detail?: string;
  date: string;
  startTime?: string;
  endTime?: string;
  status?: string;
  assignee?: string;
}

export type AvailabilityStatus = 'AVAILABLE' | 'UNAVAILABLE' | 'TIME_OFF' | 'ON_CALL';

export interface Availability {
  id: number;
  technicianUserId: number;
  date: string;
  startTime?: string;
  endTime?: string;
  status: AvailabilityStatus;
  note?: string;
}

export interface Notification {
  id: number;
  recipientUserId: number;
  title: string;
  message: string;
  type: string;
  relatedEntityId?: number;
  read: boolean;
  createdAt: string;
}

export interface ChatChannel {
  id: number;
  name: string;
  description?: string;
  createdAt: string;
}

export interface ChatMessage {
  id: number;
  channelId: number;
  senderUserId: number;
  senderName: string;
  content: string;
  createdAt: string;
}

export interface LineItem {
  description: string;
  quantity: number;
  unitPrice: number;
  lineTotal?: number;
}

export type QuotationStatus = 'DRAFT' | 'SENT' | 'ACCEPTED' | 'REJECTED' | 'CONVERTED';

export interface Quotation {
  id: number;
  customerUserId: number;
  vehicleId?: number;
  title?: string;
  lines: LineItem[];
  taxRate: number;
  subtotal: number;
  taxAmount: number;
  total: number;
  status: QuotationStatus;
  validUntil?: string;
  workOrderId?: number;
  rejectionReason?: string;
  decidedAt?: string;
  createdAt: string;
  currency: string;
  exchangeRateToBase: number;
  baseTotal: number;
}

export type InvoiceStatus = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID' | 'CANCELLED';

export interface Invoice {
  id: number;
  customerUserId: number;
  workOrderId?: number;
  quotationId?: number;
  lines: LineItem[];
  taxRate: number;
  subtotal: number;
  taxAmount: number;
  total: number;
  status: InvoiceStatus;
  issuedAt: string;
  dueDate?: string;
  paidAt?: string;
  amountPaid: number;
  balance: number;
  currency: string;
  exchangeRateToBase: number;
  baseTotal: number;
}

export type PaymentMethod =
  | 'CASH'
  | 'BANK_TRANSFER'
  | 'CARD'
  | 'MOBILE_MONEY'
  | 'CHEQUE'
  | 'CREDIT_NOTE'
  | 'OTHER';

export interface Payment {
  id: number;
  invoiceId: number;
  amount: number;
  method: PaymentMethod;
  reference?: string;
  note?: string;
  receivedAt: string;
  receivedByUserId?: number;
  receivedByUsername?: string;
}

export interface TechnicianStat {
  technicianUserId: number;
  name: string;
  assigned: number;
  completed: number;
  inProgress: number;
  onTime: number;
  late: number;
  onTimeRate?: number;
  averageTurnaroundHours?: number;
}

export interface Sla {
  completed: number;
  measured: number;
  onTime: number;
  late: number;
  onTimeRate?: number;
  averageTurnaroundHours?: number;
  warrantyClaims: number;
}

export interface PerformanceReport {
  generatedAt: string;
  totalWorkOrders: number;
  workOrdersByStatus: Record<string, number>;
  workOrdersByPriority: Record<string, number>;
  revenuePaid: number;
  revenueOutstanding: number;
  sla: Sla;
  technicians: TechnicianStat[];
}

export interface PredictiveAlert {
  category: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  assetType?: string;
  assetId?: number;
  assetLabel?: string;
  scheduleId?: number;
  message: string;
  percentOfInterval?: number;
}

export interface TimelineEvent {
  at: string;
  type: string;
  workOrderId: number;
  title: string;
  status: string;
}

export interface ChartSeries {
  name: string;
  points: { label: string; value: number }[];
}

export interface GpsPing {
  id: number;
  vehicleId: number;
  latitude: number;
  longitude: number;
  speedKph?: number;
  heading?: number;
  deviceId?: string;
  recordedAt: string;
}

export interface TwinSnapshot {
  assetType: string;
  assetId: number;
  metrics: Record<string, { value: number; unit?: string; recordedAt: string }>;
}

export interface TwinReading {
  id: number;
  assetType: string;
  assetId: number;
  metric: string;
  value: number;
  unit?: string;
  recordedAt: string;
}

export interface Technician {
  userId: number;
  username: string;
  fullName: string;
  email: string;
  enabled: boolean;
  specialization?: string;
  skills?: string;
  certifications?: string;
  phone?: string;
  hourlyRate?: number;
  bio?: string;
}

export interface WorkGroup {
  id: number;
  name: string;
  description?: string;
  leaderUserId?: number;
  memberUserIds: number[];
}

export interface PremiumPlan {
  id: number;
  name: string;
  tier?: string;
  monthlyPrice: number;
  benefits?: string;
  active: boolean;
}

export interface PremiumSubscription {
  id: number;
  customerUserId: number;
  planId: number;
  startDate: string;
  endDate?: string;
  active: boolean;
}

export interface ClientReport {
  customerUserId: number;
  customerName: string;
  vehicleCount: number;
  workOrdersTotal: number;
  workOrdersOpen: number;
  workOrdersCompleted: number;
  outstandingInvoiceTotal: number;
  recentWorkOrders: WorkOrder[];
}

export interface MobileTask {
  id: number;
  assetLabel: string;
  description: string;
  status: JobStatus;
  priority: WorkOrderPriority;
  dueDate?: string;
}

// --- purchasing -------------------------------------------------------------

export interface Supplier {
  id: number;
  name: string;
  contactName?: string;
  email?: string;
  phone?: string;
  address?: string;
  paymentTerms?: string;
  leadTimeDays?: number;
  notes?: string;
  active: boolean;
}

export type PurchaseOrderStatus =
  | 'DRAFT'
  | 'SENT'
  | 'PARTIALLY_RECEIVED'
  | 'RECEIVED'
  | 'CANCELLED';

export interface PurchaseOrderLine {
  id: number;
  sparePartId: number;
  partNumber: string;
  partName: string;
  quantityOrdered: number;
  quantityReceived: number;
  quantityOutstanding: number;
  unitCost: number;
  lineTotal: number;
}

export interface PurchaseOrder {
  id: number;
  reference?: string;
  supplierId: number;
  supplierName: string;
  status: PurchaseOrderStatus;
  lines: PurchaseOrderLine[];
  total: number;
  expectedDate?: string;
  notes?: string;
  createdByUserId?: number;
  createdAt: string;
  sentAt?: string;
  receivedAt?: string;
}

// --- attachments ------------------------------------------------------------

export type AttachmentOwnerType =
  | 'WORK_ORDER'
  | 'VEHICLE'
  | 'EQUIPMENT'
  | 'INVOICE'
  | 'QUOTATION';

export interface Attachment {
  id: number;
  ownerType: AttachmentOwnerType;
  ownerId: number;
  fileName: string;
  contentType?: string;
  sizeBytes: number;
  image: boolean;
  caption?: string;
  uploadedByUserId?: number;
  uploadedByUsername?: string;
  uploadedAt: string;
  downloadUrl: string;
}

// --- governance -------------------------------------------------------------

export interface AuditLog {
  id: number;
  actorUserId?: number;
  actorUsername?: string;
  action: string;
  entityType: string;
  entityId?: number;
  detail?: string;
  createdAt: string;
}

export interface Branch {
  id: number;
  name: string;
  code?: string;
  address?: string;
  phone?: string;
  email?: string;
  managerUserId?: number;
  active: boolean;
  staffCount: number;
  openWorkOrders: number;
}

// --- warranty and history ---------------------------------------------------

export interface WarrantyItem {
  kind: 'LABOUR' | 'PART';
  workOrderId: number;
  description: string;
  warrantyUntil: string;
  warrantyUntilMileage?: number;
  daysRemaining: number;
  mileageExceeded: boolean;
  active: boolean;
}

export interface WarrantyCoverage {
  vehicleId: number;
  vehicleLabel: string;
  currentMileage?: number;
  items: WarrantyItem[];
}

export interface VehicleHistoryEntry {
  at: string;
  kind: 'WORK_ORDER' | 'INVOICE' | 'PAYMENT';
  referenceId: number;
  title: string;
  detail?: string;
  status?: string;
  amount?: number;
}

export interface VehicleHistory {
  vehicleId: number;
  vehicleLabel: string;
  ownerName?: string;
  currentMileage?: number;
  totalWorkOrders: number;
  completedWorkOrders: number;
  openWorkOrders: number;
  totalBilled: number;
  totalPaid: number;
  totalOutstanding: number;
  lastServiceDate?: string;
  entries: VehicleHistoryEntry[];
}

// --- measured labour --------------------------------------------------------

export interface TimeEntry {
  id: number;
  workOrderId: number;
  technicianUserId: number;
  technicianName?: string;
  startedAt: string;
  endedAt?: string;
  open: boolean;
  hours: number;
  note?: string;
}

// --- job cards --------------------------------------------------------------

export type InspectionOutcome = 'PASS' | 'ATTENTION' | 'FAIL' | 'NOT_APPLICABLE';

export interface InspectionTemplateItem {
  id: number;
  section: string;
  label: string;
  orderIndex: number;
  suggestedSparePartId?: number;
  suggestedLabourHours?: number;
}

export interface InspectionTemplate {
  id: number;
  name: string;
  description?: string;
  active: boolean;
  items: InspectionTemplateItem[];
}

export interface InspectionResult {
  id: number;
  section: string;
  label: string;
  orderIndex: number;
  outcome: InspectionOutcome;
  note?: string;
  recommendedAction?: string;
  suggestedSparePartId?: number;
  suggestedLabourHours?: number;
  advisory: boolean;
}

export interface Inspection {
  id: number;
  workOrderId: number;
  templateId?: number;
  templateName: string;
  status: 'IN_PROGRESS' | 'COMPLETED';
  performedByUserId?: number;
  performedByName?: string;
  mileage?: number;
  summary?: string;
  passCount: number;
  attentionCount: number;
  failCount: number;
  results: InspectionResult[];
  createdAt: string;
  completedAt?: string;
}

// --- service packages -------------------------------------------------------

export interface ServicePackageItem {
  id: number;
  sparePartId: number;
  partNumber: string;
  partName: string;
  quantity: number;
  unitPrice: number;
  quantityInStock: number;
}

export interface ServicePackage {
  id: number;
  code: string;
  name: string;
  description?: string;
  labourHours: number;
  fixedPrice?: number;
  appliesTo?: string;
  active: boolean;
  partsTotal: number;
  indicativePrice: number;
  items: ServicePackageItem[];
}

// --- bookings ---------------------------------------------------------------

export type AppointmentStatus =
  | 'REQUESTED'
  | 'CONFIRMED'
  | 'COMPLETED'
  | 'CANCELLED'
  | 'NO_SHOW';

export interface Appointment {
  id: number;
  customerUserId: number;
  customerName?: string;
  vehicleId?: number;
  vehicleLabel?: string;
  branchId?: number;
  scheduledDate: string;
  scheduledTime?: string;
  durationMinutes: number;
  description: string;
  servicePackageId?: number;
  status: AppointmentStatus;
  assignedTechnicianUserId?: number;
  assignedTechnicianName?: string;
  workOrderId?: number;
  staffNotes?: string;
  createdAt: string;
  confirmedAt?: string;
}

export interface CapacityDay {
  date: string;
  techniciansAvailable: number;
  capacityMinutes: number;
  bookedMinutes: number;
  remainingMinutes: number;
  appointmentCount: number;
  overbooked: boolean;
}

// --- supplier claims --------------------------------------------------------

export type SupplierClaimStatus =
  | 'DRAFT'
  | 'SUBMITTED'
  | 'APPROVED'
  | 'REJECTED'
  | 'CREDITED';

export interface SupplierClaim {
  id: number;
  reference?: string;
  supplierId: number;
  supplierName: string;
  sparePartId: number;
  partNumber: string;
  partName: string;
  originalWorkOrderId?: number;
  reworkWorkOrderId?: number;
  purchaseOrderId?: number;
  quantity: number;
  claimedAmount: number;
  creditedAmount?: number;
  status: SupplierClaimStatus;
  faultDescription: string;
  supplierReference?: string;
  notes?: string;
  partFittedOn?: string;
  createdAt: string;
  submittedAt?: string;
  settledAt?: string;
}

// --- currency and compliance ------------------------------------------------

export interface ExchangeRate {
  id: number;
  currency: string;
  rate: number;
  effectiveFrom: string;
  source?: string;
  createdAt: string;
}

export interface CurrencyConfig {
  base: string;
  supported: string[];
}

export interface FiscalReceipt {
  id: number;
  invoiceId: number;
  status: 'PENDING' | 'SUBMITTED' | 'FAILED';
  deviceId?: string;
  fiscalDayNumber?: number;
  receiptNumber?: number;
  receiptGlobalNumber?: number;
  verificationCode?: string;
  verificationUrl?: string;
  currency: string;
  total: number;
  taxAmount: number;
  errorMessage?: string;
  attempts: number;
  createdAt: string;
  submittedAt?: string;
}
