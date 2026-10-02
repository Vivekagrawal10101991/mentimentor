/** Shared domain types aligned with mentor-marketplace-openapi.yaml */

export type OtpPurpose = "login";

/** How the API exposes the OTP after POST /auth/otp/send */
export type OtpDeliveryHint = "sms" | "dev_log" | "none";

export interface SendOtpRequest {
  phoneNumber: string;
  countryCode: string;
  purpose: OtpPurpose;
  deviceId?: string;
}

export interface SendOtpResponse {
  otpRequestId: string;
  expiresAt: string;
  resendAfterSeconds: number;
  deliveryHint: OtpDeliveryHint;
}

export interface VerifyOtpRequest {
  otpRequestId: string;
  otpCode: string;
  deviceId?: string;
}

export type UserRole = "mentee" | "mentor" | "admin" | "super_admin";

export type AdminPortalKind = "SUPER_ADMIN" | "ADMIN";

export interface PortalAdminListItem {
  id: string;
  username: string;
  kind: AdminPortalKind;
  active: boolean;
  createdAt: string;
}

export interface UserSummary {
  id: string;
  phoneNumber: string;
  roles: UserRole[];
}

export interface VerifyOtpResponse {
  accessToken: string;
  refreshToken?: string;
  tokenType: "Bearer";
  expiresIn: number;
  user: UserSummary;
}

export interface Location {
  city: string;
  state?: string;
  country: string;
  lat?: number;
  lng?: number;
  formattedAddress?: string;
  pinCode?: string;
}

export type KycLifecycleStatus =
  | "PENDING"
  | "SUBMITTED"
  | "VERIFIED"
  | "REJECTED";

export interface UserProfile {
  id: string;
  /** Omitted or null when not set in the database (UI may show a friendly placeholder). */
  firstName?: string | null;
  lastName?: string | null;
  age?: number;
  isMinor?: boolean;
  phoneNumber: string;
  countryCode: string;
  avatarUrl?: string;
  timezone: string;
  languages: string[];
  location: Location;
  roles: UserRole[];
  createdAt: string;
  updatedAt: string;
  selfKycStatus?: KycLifecycleStatus | null;
  parentKycStatus?: KycLifecycleStatus | null;
  parentDetailsId?: string | null;
  accountVerificationComplete?: boolean;
}

export interface UserProfileEnvelope {
  data: UserProfile;
}

export type PreferredLearningMode = "online" | "offline" | "both";

export interface UpdateUserProfileRequest {
  firstName?: string;
  lastName?: string;
  age?: number;
  /** 12-digit Aadhaar for users 18+; sent for admin review. */
  aadharReference?: string;
  preferredLearningMode?: PreferredLearningMode;
  preferredSchedule?: string;
  /** E.164 prefix (e.g. +91). Required with phoneNumber when setting phone. */
  countryCode?: string;
  /** National digits only (6–15). Required with countryCode when setting phone. */
  phoneNumber?: string;
}

export interface AddParentDetailsRequest {
  parentName: string;
  parentPhone: string;
  parentAadharNumber: string;
}

export interface ParentDetailsResponse {
  id: string;
  userId: string;
  parentName: string;
  parentPhone: string;
  parentAadharNumber?: string;
  kycStatus: KycLifecycleStatus;
}

export interface ParentSendOtpRequest {
  parentDetailsId: string;
}

export interface ParentOtpResponse {
  otpRequestId: string;
  expiresAt: string;
}

export interface ParentVerifyOtpRequest {
  otpRequestId: string;
  otpCode: string;
}

export interface ParentOtpVerifyResponse {
  parentDetailsId: string;
  kycStatus: KycLifecycleStatus;
}

/** Admin KYC queue (GET /admin/kyc/pending) */
export interface ParentKycQueueItem {
  id: string;
  userId: string;
  userPhoneCountryCode: string;
  userPhoneNational: string;
  userAge: number | null;
  parentName: string;
  parentPhone: string;
  parentAadharMasked: string;
  kycStatus: string;
}

export interface UserSelfKycQueueItem {
  userId: string;
  phoneCountryCode: string;
  phoneNational: string;
  age: number | null;
  firstName: string;
  lastName: string;
  aadharMasked: string;
  kycStatus: string;
}

export interface MentorKycQueueItem {
  mentorId: string;
  userId: string | null;
  firstName: string | null;
  lastName: string | null;
  email: string | null;
  phoneCountryCode: string | null;
  phoneNational: string | null;
  hasRealPhone: boolean;
  panNumber: string | null;
  aadhaarNumber: string | null;
  panLast4: string | null;
  aadhaarLast4: string | null;
  hasPanDocument: boolean;
  hasAadhaarDocument: boolean;
  panDocumentContentType: string | null;
  aadhaarDocumentContentType: string | null;
  panDocumentUrl: string | null;
  aadhaarDocumentUrl: string | null;
  verificationStatus: string;
  onboardingStatus: string | null;
}

export interface PendingKycResponse {
  parentGuardianSubmissions: ParentKycQueueItem[];
  adultSelfSubmissions: UserSelfKycQueueItem[];
  mentorSubmissions: MentorKycQueueItem[];
}

export interface CreateLearningRequestPayload {
  category: string;
  subcategory: string;
  mode: "online" | "offline";
  scheduleType: "now" | "later";
  preferredSchedule?: string;
  locationPreference?: string;
  offlineVenueType?: "AT_MENTOR" | "INVITE_MENTOR";
  /** academic | non-academic — drives validation & matching signals */
  requestTrack?: "academic" | "non-academic";
  goals?: string[];
  currentLevel?: string;
  learningPreferences?: string[];
  additionalSkills?: string[];
  otherDescription?: string;
}

export interface LearningRequestResponse {
  id: string;
  menteeId: string;
  category: string;
  subcategory: string;
  mode: "online" | "offline";
  scheduleType: "now" | "later";
  preferredSchedule?: string | null;
  locationPreference?: string | null;
  offlineVenueType?: string | null;
  status: string;
  matchingNote: string;
  confirmationExpiresAt?: string | null;
  confirmationRemainingSeconds?: number | null;
  requestTrack?: string | null;
  goals?: string[] | null;
  currentLevel?: string | null;
  learningPreferences?: string[] | null;
  additionalSkills?: string[] | null;
  otherDescription?: string | null;
}

export interface DashboardLearningRequestSummary {
  id: string;
  category: string;
  subcategory: string;
  mode: string;
  scheduleType: string;
  status: string;
  createdAt: string;
}

export interface UserDashboardResponse {
  mentor: {
    mentorId: string;
    hourlyRate: number;
    experienceDetails?: string;
    linkedinProfile?: string;
    testStatus: string;
    skillSummaries: string[];
    requestsReceivedCount: number;
    mentimentorRating?: number | null;
    knowledgeRating?: number | null;
    pedagogyRating?: number | null;
    verificationStatus?: string;
    profileCompletenessPercent?: number;
    onboardingStatus?: string;
  } | null;
  mentee: {
    userId: string;
    age?: number;
    isMinor: boolean;
    preferredLearningMode?: PreferredLearningMode;
    preferredSchedule?: string;
    learningRequests: DashboardLearningRequestSummary[];
  } | null;
  recommendedPrice: number;
  learningHistory: string[];
}

export interface InterestInput {
  categoryId: string;
  subcategoryId: string;
  language: string;
}

export interface Interest extends InterestInput {
  id: string;
}

export interface UpsertInterestsRequest {
  interests: InterestInput[];
}

export interface InterestsEnvelope {
  data: Interest[];
}

export interface Expertise {
  categoryId: string;
  subcategoryId: string;
  language: string;
  categoryName?: string;
  subcategoryName?: string;
}

export type SessionMode = "video" | "voice" | "chat";

export interface PricingPackage {
  packageId: string;
  durationMinutes: number;
  priceAmount: number;
  currency: "INR";
  isActive: boolean;
}

export type LearningPackageType =
  | "SINGLE"
  | "STARTER"
  | "PROGRESS"
  | "COMMITMENT";

export interface PublicLearningPackage {
  packageType: LearningPackageType;
  displayName: string;
  learnerLabel: string;
  classCount: number;
  discountPercent: number;
  learnerPaidAmount: number;
  learnerPricePerClass: number;
  savingsAmount: number;
  validityDays: number;
  currency: "INR" | string;
}

export interface MentorPackageOffering {
  packageType: LearningPackageType;
  displayName: string;
  classCount: number;
  discountPercent: number;
  enabled: boolean;
  baseHourlyRate: number;
  basePackageValue?: number;
  learnerPaidAmount: number;
  learnerPricePerClass: number;
  platformCommissionAmount?: number;
  mentorPayoutAmount: number;
  mentorPayoutPerClass: number;
  savingsAmount: number;
  validityDays: number;
}

export interface MentorPayoutProfile {
  mentorId: string;
  vendorStatus: string;
  cashfreeVendorId: string | null;
  accountHolderName: string | null;
  bankAccountMasked: string | null;
  bankIfsc: string | null;
  upiVpaMasked: string | null;
  panLast4: string | null;
  settlementReady: boolean;
  failureReason: string | null;
  updatedAt: string | null;
}

export interface CheckoutSession {
  paymentId: string;
  paymentReference: string;
  providerOrderId: string | null;
  paymentSessionId: string | null;
  amount: number;
  currency: string;
  status: string;
  cashfreeMode: "sandbox" | "production" | string;
  cashfreeEnabled: boolean;
  returnUrl: string;
}

export interface PaymentVerifyResult {
  paymentId: string;
  paymentReference: string;
  status: string;
  amount: number;
  currency: string;
  confirmedAt: string | null;
  purchaseId: string | null;
  remainingClassCount: number | null;
  message: string;
}

export interface PurchasedLearningPackage {
  id: string;
  mentorId: string;
  mentorName: string;
  menteeId: string;
  menteeName: string;
  packageType: LearningPackageType;
  displayName: string;
  purchasedClassCount: number;
  remainingClassCount: number;
  completedClassCount: number;
  status: string;
  purchasedAt: string | null;
  expiresAt: string | null;
  learnerPaidAmount: number;
  savingsAmount: number;
  mentorPayoutAmount?: number | null;
  baseHourlyRateSnapshot?: number | null;
}

export interface PackagePurchaseOrder {
  purchaseId: string;
  paymentId: string;
  paymentReference: string;
  mentorId: string;
  packageType: LearningPackageType;
  displayName: string;
  classCount: number;
  learnerPaidAmount: number;
  savingsAmount: number;
  validityDays: number;
  status: string;
  expiresAtPreview: string | null;
  currency: string;
}

export interface Availability {
  slotId: string;
  startTime: string;
  endTime: string;
  timezone: string;
  recurrenceRule?: string;
}

export interface MentorSearchItem {
  mentorId: string;
  fullName: string;
  headline: string;
  rating: number;
  totalSessions: number;
  expertise: Expertise[];
  pricingPackages: PricingPackage[];
  isAvailableNow: boolean;
  nextAvailableAt?: string;
  location: Location;
  /** True when non-academic showcase is publicly viewable (onboarding + verification submitted). */
  hasShowcase?: boolean;
  /** Explainable relevance tier from backend recommendation ranking. */
  matchType?: string | null;
  matchReason?: string | null;
  teachingMode?: string | null;
  supportedAcademicLevels?: string[];
  specializations?: string[];
}

export interface Pagination {
  page: number;
  pageSize: number;
  total: number;
  totalPages: number;
}

export interface MentorSearchResponse {
  data: MentorSearchItem[];
  pagination: Pagination;
}

export type MentorDetailData = MentorSearchItem & {
  bio: string;
  modalities: SessionMode[];
  availability: Availability[];
  college?: string | null;
  highestQualification?: string | null;
  teachingExperienceYears?: number | null;
  verificationStatus?: string | null;
  recommendedHourlyRate?: number | null;
  knowledgeRating?: number | null;
  pedagogyRating?: number | null;
  whyThisMentor?: string | null;
  teachingMode?: string | null;
  nonAcademicTrack?: boolean;
  hasShowcase?: boolean;
  learningPackages?: PublicLearningPackage[];
};

export interface MentorDetailResponse {
  data: MentorDetailData;
}

export type BookingType = "instant" | "scheduled";

export type BookingStatus =
  | "created"
  | "payment_pending"
  | "confirmed"
  | "started"
  | "completed"
  | "cancelled"
  | "failed"
  | "mentor_no_show"
  | "mentee_no_show";

export interface PricingBreakdown {
  grossAmount: number;
  discountAmount: number;
  payableAmount: number;
  currency: "INR";
}

export type MeetingProvider = "GOOGLE_MEET";

export type SessionReportCategory =
  | "inappropriate_behaviour"
  | "harassment"
  | "safety_concern"
  | "off_platform_communication"
  | "technical_issue"
  | "other";

export interface SessionJoinWindow {
  serverNow: string;
  scheduledStart: string;
  scheduledEnd: string;
  opensAt: string;
  closesAt: string;
  durationMinutes: number;
  canJoinByTime: boolean;
  reason: string;
}

export interface Booking {
  bookingId: string;
  menteeId: string;
  mentorId: string;
  packageId: string | null;
  purchasedLearningPackageId?: string | null;
  bookingType: BookingType;
  sessionMode: SessionMode;
  status: BookingStatus;
  startTime: string | null;
  endTime: string | null;
  scheduledStartTime?: string | null;
  pricing: PricingBreakdown;
  sessionStartOtpIssuedAt?: string | null;
  sessionStartOtpExpiresAt?: string | null;
  createdAt: string;
  updatedAt: string;
  meetingProvider?: MeetingProvider | string | null;
  meetingUrl?: string | null;
  hasMeetingLink?: boolean;
  mentorJoinedAt?: string | null;
  menteeJoinedAt?: string | null;
  mentorDisplayName?: string | null;
  menteeDisplayName?: string | null;
  topic?: string | null;
  viewerRole?: SessionActorRole | null;
  joinWindow?: SessionJoinWindow | null;
  canJoinClass?: boolean;
  joinBlockedReason?: string | null;
  canManageMeetingLink?: boolean;
  canMarkComplete?: boolean;
  recordingsNote?: string | null;
  calendarSyncStatus?: string | null;
  calendarSyncError?: string | null;
  calendarSynced?: boolean;
  meetReady?: boolean;
  googleCalendarHtmlLink?: string | null;
  canViewGoogleCalendar?: boolean;
  canRetryCalendarSync?: boolean;
  classFullyReady?: boolean;
}

export interface BookingEnvelope {
  data: Booking;
}

export interface MeetingLinkRequest {
  meetingUrl: string;
}

export interface JoinSessionData {
  bookingId: string;
  status: string;
  canJoin: boolean;
  joinBlockedReason?: string | null;
  meetingUrl?: string | null;
  joinedAt?: string | null;
  serverNow: string;
}

export interface JoinSessionEnvelope {
  data: JoinSessionData;
}

export interface CompleteSessionRequest {
  actorRole: SessionActorRole;
}

export interface SessionReportRequest {
  category: SessionReportCategory | string;
  details?: string;
}

export interface SessionReportData {
  reportId: string;
  bookingId: string;
  category: string;
  status: string;
}

export interface SessionReportEnvelope {
  data: SessionReportData;
}

export interface CreateBookingRequest {
  mentorId: string;
  packageId?: string;
  purchasedLearningPackageId?: string;
  bookingType: BookingType;
  sessionMode: SessionMode;
  scheduledStartTime?: string;
  notes?: string;
}

export type SessionActorRole = "mentor" | "mentee";

export interface StartSessionOtpRequest {
  otpCode: string;
  actorRole: SessionActorRole;
}

export interface SessionStartData {
  bookingId: string;
  status: "confirmed" | "started";
  otpValidatedBy: SessionActorRole[];
  sessionStarted: boolean;
  startedAt?: string;
}

export interface SessionStartEnvelope {
  data: SessionStartData;
}

export interface GoogleCalendarConnection {
  status: string;
  googleEmail?: string | null;
  selectedCalendarId?: string | null;
  scopesGranted?: string | null;
  connectedAt?: string | null;
  lastError?: string | null;
  connected: boolean;
  requiresReauth: boolean;
}

export interface GoogleCalendarConnectionEnvelope {
  data: GoogleCalendarConnection;
}

export interface GoogleCalendarConnectUrlData {
  authorizationUrl: string;
  state: string;
}

export interface GoogleCalendarConnectUrlEnvelope {
  data: GoogleCalendarConnectUrlData;
}

export interface WeeklyAvailabilityWindow {
  id: string;
  dayOfWeek: number;
  startTime: string;
  endTime: string;
  timezone: string;
  sessionDurationMinutes: number;
  bufferMinutes: number;
  active: boolean;
}

export interface WeeklyAvailabilityData {
  timezone: string;
  windows: WeeklyAvailabilityWindow[];
}

export interface WeeklyAvailabilityEnvelope {
  data: WeeklyAvailabilityData;
}

export interface BookableSlot {
  startTime: string;
  endTime: string;
}

export interface BookableSlotsData {
  mentorId: string;
  from: string;
  to: string;
  sessionDurationMinutes: number;
  slots: BookableSlot[];
}
