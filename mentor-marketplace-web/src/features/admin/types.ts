/** Shared admin control-center types. Backend may omit fields — treat null/undefined as unavailable. */

export type AdminTimeRange = "today" | "7d" | "30d" | "90d" | "custom";

export interface AdminPageParams {
  page?: number;
  pageSize?: number;
  q?: string;
  status?: string;
  [key: string]: string | number | boolean | undefined | null;
}

export interface AdminPaged<T> {
  items: T[];
  page: number;
  pageSize: number;
  total: number;
  totalPages: number;
}

export interface AdminKpiValue {
  key: string;
  label: string;
  value: number | string | null;
  delta?: number | null;
  href?: string;
  unavailable?: boolean;
}

export interface AdminAlertItem {
  id: string;
  severity: "info" | "warn" | "critical";
  title: string;
  detail?: string | null;
  href?: string | null;
  count?: number | null;
}

export interface AdminChartPoint {
  label: string;
  value: number | null;
}

export interface AdminChartSeries {
  key: string;
  label: string;
  points: AdminChartPoint[];
}

export interface AdminOverviewResponse {
  range?: string;
  kpis?: AdminKpiValue[] | Record<string, number | string | null>;
  alerts?: AdminAlertItem[];
  trends?: AdminChartSeries[];
  generatedAt?: string | null;
}

export interface AdminMentorListItem {
  id: string;
  name?: string | null;
  email?: string | null;
  phone?: string | null;
  status?: string | null;
  verificationStatus?: string | null;
  onboardingStatus?: string | null;
  hourlyRate?: number | null;
  sessionsCompleted?: number | null;
  createdAt?: string | null;
  [key: string]: unknown;
}

export interface AdminMentorDetail extends AdminMentorListItem {
  bio?: string | null;
  categories?: string[] | null;
  suspended?: boolean | null;
  timeline?: AdminTimelineEvent[] | null;
  notes?: string | null;
  teachingMode?: string | null;
  modalities?: string[] | null;
  teachingExperienceYears?: number | null;
  city?: string | null;
  gender?: string | null;
  expertise?: { category?: string | null; subcategory?: string | null }[] | null;
}

export interface AdminMenteeListItem {
  id: string;
  name?: string | null;
  email?: string | null;
  phone?: string | null;
  status?: string | null;
  kycStatus?: string | null;
  age?: number | null;
  createdAt?: string | null;
  [key: string]: unknown;
}

export interface AdminMenteeInterest {
  categoryId?: string | null;
  subcategoryId?: string | null;
  language?: string | null;
}

export interface AdminMenteeDetail extends AdminMenteeListItem {
  suspended?: boolean | null;
  timeline?: AdminTimelineEvent[] | null;
  guardianName?: string | null;
  guardianPhone?: string | null;
  preferredLearningMode?: string | null;
  preferredSchedule?: string | null;
  interests?: AdminMenteeInterest[] | null;
}

export interface AdminBookingListItem {
  id: string;
  mentorName?: string | null;
  menteeName?: string | null;
  mentorId?: string | null;
  menteeId?: string | null;
  status?: string | null;
  scheduledAt?: string | null;
  amount?: number | null;
  mode?: string | null;
  createdAt?: string | null;
  [key: string]: unknown;
}

export interface AdminBookingDetail extends AdminBookingListItem {
  timeline?: AdminTimelineEvent[] | null;
  paymentStatus?: string | null;
  notes?: string | null;
}

export interface AdminFinanceSummary {
  gmv?: number | null;
  mentorPayouts?: number | null;
  platformFees?: number | null;
  platformRevenue?: number | null;
  gatewayFees?: number | null;
  paymentGatewayFeesAvailable?: boolean | null;
  netContribution?: number | null;
  netContributionAvailable?: boolean | null;
  refunds?: number | null;
  currency?: string | null;
  [key: string]: number | string | boolean | null | undefined;
}

export interface AdminTransaction {
  id: string;
  type?: string | null;
  status?: string | null;
  amount?: number | null;
  currency?: string | null;
  mentorName?: string | null;
  menteeName?: string | null;
  bookingId?: string | null;
  createdAt?: string | null;
  gatewayFee?: number | null;
  net?: number | null;
  [key: string]: unknown;
}

export interface AdminReportItem {
  id: string;
  status?: string | null;
  reason?: string | null;
  reporterName?: string | null;
  subjectType?: string | null;
  subjectId?: string | null;
  subjectName?: string | null;
  createdAt?: string | null;
  resolution?: string | null;
  [key: string]: unknown;
}

export interface AdminPackageItem {
  id: string;
  title?: string | null;
  mentorName?: string | null;
  status?: string | null;
  price?: number | null;
  purchases?: number | null;
  createdAt?: string | null;
  [key: string]: unknown;
}

export interface AdminPackageTypeSummary {
  packageType?: string | null;
  unitsSold?: number | null;
  gmv?: number | null;
  revenue?: number | null;
  completionPercent?: number | null;
  expiryPercent?: number | null;
  refundPercent?: number | null;
}

export interface AdminPackagesSummary {
  byType?: AdminPackageTypeSummary[];
  activePackages?: number | null;
  totalPurchases?: number | null;
  revenue?: number | null;
  [key: string]: number | AdminPackageTypeSummary[] | null | undefined;
}

export interface AdminCategoryItem {
  id: string;
  name?: string | null;
  parentName?: string | null;
  mentorCount?: number | null;
  active?: boolean | null;
  [key: string]: unknown;
}

export interface AdminCalendarEvent {
  id: string;
  title?: string | null;
  startsAt?: string | null;
  endsAt?: string | null;
  status?: string | null;
  mentorName?: string | null;
  menteeName?: string | null;
  mentorId?: string | null;
  kind?: "reauth" | "sync_failure" | "no_meet" | string | null;
  [key: string]: unknown;
}

export interface AdminCalendarOps {
  requiresReauth?: {
    connectionId?: string;
    mentorId?: string;
    mentorName?: string | null;
    googleEmail?: string | null;
    lastError?: string | null;
    updatedAt?: string | null;
  }[];
  syncFailures?: {
    bookingId?: string;
    mentorId?: string;
    mentorName?: string | null;
    error?: string | null;
    scheduledTime?: string | null;
  }[];
  sessionsWithoutMeet?: {
    bookingId?: string;
    mentorId?: string;
    mentorName?: string | null;
    status?: string | null;
    scheduledTime?: string | null;
  }[];
}

export interface AdminNotificationItem {
  id: string;
  channel?: string | null;
  template?: string | null;
  status?: string | null;
  recipient?: string | null;
  sentAt?: string | null;
  [key: string]: unknown;
}

export interface AdminAuditLogItem {
  id: string;
  actor?: string | null;
  action?: string | null;
  targetType?: string | null;
  targetId?: string | null;
  detail?: string | null;
  createdAt?: string | null;
  [key: string]: unknown;
}

export interface AdminTimelineEvent {
  id?: string;
  at?: string | null;
  label: string;
  detail?: string | null;
  tone?: "neutral" | "success" | "warn" | "danger";
}

export interface AdminSearchResult {
  mentors?: AdminMentorListItem[];
  mentees?: AdminMenteeListItem[];
  bookings?: AdminBookingListItem[];
  reports?: AdminReportItem[];
  payments?: AdminTransaction[];
}

export interface AdminSettingsResponse {
  featureFlags?: Record<string, boolean | null>;
  supportEmail?: string | null;
  timezone?: string | null;
  [key: string]: unknown;
}

export interface AdminAssessmentListItem {
  id?: string;
  mentorId?: string | null;
  mentorName?: string | null;
  assessmentType?: string | null;
  status?: string | null;
  warnings?: number | null;
  reviewFlag?: string | null;
  updatedAt?: string | null;
  [key: string]: unknown;
}
