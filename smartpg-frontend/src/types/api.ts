export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp?: string;
  errors?: Record<string, string>;
}

export type Role = 'ROLE_ADMIN' | 'ROLE_WARDEN' | 'ROLE_TENANT';

export type GenderType = 'BOYS' | 'GIRLS' | 'CO_LIVING';

export type SharingType = 'SINGLE' | 'DOUBLE' | 'TRIPLE' | 'FOUR_SHARING';

export type BedStatus = 'AVAILABLE' | 'OCCUPIED' | 'RESERVED' | 'MAINTENANCE';

export type KycStatus = 'PENDING' | 'VERIFIED' | 'REJECTED';

export type AllocationStatus = 'ACTIVE' | 'NOTICE_PERIOD' | 'VACATED';

export type RefundStatus = 'PENDING_REFUND' | 'REFUNDED' | 'NO_REFUND_DUE';

export type NotificationType =
  | 'BILL_GENERATED'
  | 'FEE_UPCOMING'
  | 'FEE_DUE_TODAY'
  | 'FEE_OVERDUE'
  | 'OVERDUE_ESCALATION'
  | 'PAYMENT_RECEIPT';

export type InvoiceStatus = 'PENDING' | 'PARTIAL' | 'PAID' | 'OVERDUE';

export type PaymentMode = 'UPI' | 'CASH' | 'BANK_TRANSFER' | 'CARD';

export type ComplaintCategory =
  | 'ELECTRICAL'
  | 'PLUMBING'
  | 'WIFI_INTERNET'
  | 'FOOD_MESS'
  | 'HOUSEKEEPING'
  | 'SECURITY'
  | 'OTHER';

export type ComplaintPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';

export type ComplaintStatus = 'OPEN' | 'IN_PROGRESS' | 'RESOLVED' | 'CLOSED';

export interface AuthResponse {
  token: string | null;
  userId: number;
  fullName: string;
  email: string;
  phone: string;
  role: Role;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  role: Role;
}

export interface PropertyRequest {
  name: string;
  address: string;
  city: string;
  genderType: GenderType;
  amenities?: string;
}

export interface PropertyResponse {
  id: number;
  name: string;
  address: string;
  city: string;
  genderType: GenderType | string;
  amenities: string | null;
  active: boolean;
  totalRooms: number;
  totalBeds: number;
  availableBeds: number;
  createdAt: string;
}

export interface BedResponse {
  id: number;
  bedCode: string;
  status: BedStatus;
}

export interface RoomRequest {
  roomNumber: string;
  floorNumber: number;
  sharingType: SharingType;
  monthlyRentPerBed: number;
  securityDeposit: number;
  acAvailable: boolean;
}

export interface RoomResponse {
  id: number;
  propertyId: number;
  roomNumber: string;
  floorNumber: number;
  sharingType: SharingType;
  monthlyRentPerBed: number;
  securityDeposit: number;
  acAvailable: boolean;
  totalBeds: number;
  availableBeds: number;
  beds: BedResponse[];
}

export interface TenantOnboardRequest {
  fullName: string;
  email: string;
  phone: string;
  password: string;
  idProofType: string;
  idProofNumber: string;
  emergencyContactName: string;
  emergencyContactPhone: string;
  occupationOrCollege?: string;
  joiningDate: string;
}

export interface TenantResponse {
  tenantId: number;
  userId: number;
  fullName: string;
  email: string;
  phone: string;
  idProofType: string;
  idProofNumber: string;
  kycStatus: KycStatus;
  emergencyContactName: string;
  emergencyContactPhone: string;
  occupationOrCollege: string | null;
  joiningDate: string;
  activeAllocationId: number | null;
  propertyId: number | null;
  propertyName: string | null;
  roomNumber: string | null;
  bedCode: string | null;
  monthlyRent: number | null;
  allocationStatus?: AllocationStatus | null;
  noticeDate?: string | null;
  expectedVacateDate?: string | null;
}

export interface BedAllocationRequest {
  tenantId: number;
  bedId: number;
  checkInDate: string;
  customMonthlyRent?: number;
  securityDepositPaid?: number;
}

export interface GenerateInvoicesRequest {
  billingMonth: string;
  dueDate: string;
  defaultElectricityCharges: number;
}

export interface PaymentResponse {
  id: number;
  receiptNumber: string;
  amount: number;
  paymentMode: PaymentMode;
  transactionReference: string | null;
  remarks: string | null;
  paidAt: string;
  receiptDeliveryStatus?: string;
  whatsappShareUrl?: string;
}

export interface RazorpayOrderResponse {
  orderId: string;
  amountInPaise: number;
  currency: string;
  razorpayKeyId: string;
  invoiceId: number;
  invoiceNumber: string;
  billingMonth: string;
  tenantName: string;
  tenantEmail: string;
  tenantPhone: string;
}

export interface RazorpayVerifyRequest {
  invoiceId: number;
  razorpayOrderId: string;
  razorpayPaymentId: string;
  razorpaySignature: string;
}

export interface RentInvoiceResponse {
  id: number;
  invoiceNumber: string;
  billingMonth: string;
  tenantId: number;
  tenantName: string;
  propertyName: string;
  roomNumber: string;
  bedCode: string;
  baseRent: number;
  electricityCharges: number;
  lateFee: number;
  totalAmount: number;
  amountPaid: number;
  balanceDue: number;
  dueDate: string;
  status: InvoiceStatus;
  reminderCount?: number;
  lastReminderSentAt?: string | null;
  payments: PaymentResponse[];
}

export interface RecordPaymentRequest {
  invoiceId: number;
  amount: number;
  paymentMode: PaymentMode;
  transactionReference?: string;
  remarks?: string;
}

export interface FinancialSummaryResponse {
  billingMonth: string;
  totalInvoices: number;
  paidInvoices: number;
  pendingOrPartialInvoices: number;
  totalBilledAmount: number;
  totalCollectedAmount: number;
  totalPendingAmount: number;
  totalBeds: number;
  occupiedBeds: number;
  occupancyPercentage: number;
}

export interface CreateComplaintRequest {
  category: ComplaintCategory;
  priority: ComplaintPriority;
  title: string;
  description: string;
}

export interface UpdateComplaintStatusRequest {
  status: ComplaintStatus;
  adminRemarks?: string;
}

export interface ComplaintResponse {
  id: number;
  ticketNumber: string;
  tenantId: number;
  tenantName: string;
  propertyId: number | null;
  propertyName: string | null;
  roomNumber: string | null;
  category: ComplaintCategory;
  priority: ComplaintPriority;
  title: string;
  description: string;
  status: ComplaintStatus;
  adminRemarks: string | null;
  resolvedAt: string | null;
  createdAt: string;
}

export interface CreateNoticeRequest {
  title: string;
  content: string;
  noticeType: string;
  propertyId?: number | null;
}

export interface NoticeResponse {
  id: number;
  title: string;
  content: string;
  noticeType: string;
  propertyId: number | null;
  propertyName: string | null;
  postedByName: string;
  active: boolean;
  createdAt: string;
}

export interface InitiateNoticeRequest {
  expectedVacateDate: string;
  reason?: string;
}

export interface CompleteExitSettlementRequest {
  actualCheckOutDate: string;
  damageDeductions: number;
  waiveShortNoticePenalty: boolean;
  deductionNotes?: string;
  markBedForMaintenance: boolean;
}

export interface MarkRefundPaidRequest {
  transactionReference: string;
}

export interface ExitSettlementResponse {
  id: number | null;
  allocationId: number;
  tenantName: string;
  propertyName: string;
  roomNumber: string;
  bedCode: string;
  noticeDate: string | null;
  actualCheckOutDate: string;
  noticeDaysServed: number;
  securityDepositPaid: number;
  unpaidInvoiceDues: number;
  shortNoticePenalty: number;
  damageDeductions: number;
  netRefundAmount: number;
  additionalAmountPayable: number;
  deductionNotes: string | null;
  settlementDate: string;
  settledBy: string;
  refundStatus: RefundStatus;
  refundTransactionReference: string | null;
  refundedAt: string | null;
}

export interface UpcomingVacancyResponse {
  allocationId: number;
  tenantId: number;
  tenantName: string;
  propertyName: string;
  roomNumber: string;
  bedCode: string;
  noticeDate: string;
  expectedVacateDate: string;
  noticeReason: string | null;
  daysRemaining: number;
}

export interface CreateWardenRequest {
  fullName: string;
  email: string;
  phone: string;
  password: string;
}

export interface WardenResponse {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  active: boolean;
  createdAt: string;
}

export interface ReminderRunSummaryResponse {
  invoicesScanned: number;
  markedOverdueCount: number;
  remindersSentCount: number;
  escalationsSentCount: number;
  skippedAlreadyRemindedCount: number;
  executedAt: string;
}

export interface NotificationResponse {
  id: number;
  relatedInvoiceId: number | null;
  type: NotificationType;
  title: string;
  message: string;
  actionUrl: string | null;
  whatsappShareUrl: string | null;
  readFlag: boolean;
  createdAt: string;
}

export interface MyNotificationsResponse {
  notifications: NotificationResponse[];
  unreadCount: number;
}

export type MealType = 'BREAKFAST' | 'LUNCH' | 'DINNER';

export type DietaryTag = 'VEG' | 'NON_VEG' | 'SPECIAL';

export type DayOfWeek =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';

export interface UpsertMessMenuRequest {
  propertyId: number;
  dayOfWeek: DayOfWeek;
  mealType: MealType;
  items: string;
  dietaryTag: DietaryTag;
  servingWindow?: string;
}

export interface MessMenuResponse {
  id: number;
  propertyId: number;
  propertyName: string;
  dayOfWeek: DayOfWeek;
  mealType: MealType;
  items: string;
  dietaryTag: DietaryTag;
  servingWindow: string;
}

export interface ToggleMealOptOutRequest {
  mealDate: string;
  mealType: MealType;
  skipped: boolean;
  reason?: string;
}

export interface DateRangeOptOutRequest {
  startDate: string;
  endDate: string;
  reason?: string;
}

export interface DateRangeOptOutResponse {
  skippedCount: number;
  lockedPastCutoffCount: number;
  skippedDates: string[];
}

export interface TenantMealStatusResponse {
  mealDate: string;
  mealType: MealType;
  menuItems: string;
  dietaryTag: DietaryTag;
  servingWindow: string;
  cutoffDateTime: string;
  cutoffPassed: boolean;
  skipped: boolean;
  reason: string | null;
}

export interface MealHeadcountItem {
  mealType: MealType;
  menuItems: string;
  dietaryTag: DietaryTag;
  servingWindow: string;
  cutoffDateTime: string;
  cutoffPassed: boolean;
  totalActiveResidents: number;
  optedOutCount: number;
  platesToCook: number;
  optOutPercentage: number;
  skippedTenants: string[];
}

export interface KitchenHeadcountResponse {
  propertyId: number;
  propertyName: string;
  date: string;
  dayOfWeek: DayOfWeek;
  totalActiveResidents: number;
  meals: MealHeadcountItem[];
}

export interface MessRebateSummaryResponse {
  yearMonth: string;
  minConsecutiveDaysRequired: number;
  dailyRebateRate: number;
  fullSkippedDaysCount: number;
  longestConsecutiveStreak: number;
  eligible: boolean;
  estimatedRebateAmount: number;
  qualifyingDates: string[];
}
