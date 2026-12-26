/** Central place for API path segments (OpenAPI v1). */
export const endpoints = {
  sendOtp: "/auth/otp/send",
  verifyOtp: "/auth/otp/verify",
  adminPortalLogin: "/auth/admin/login",
  googleAuth: "/auth/google",
  refreshSession: "/auth/refresh",
  usersMe: "/users/me",
  usersMeInterests: "/users/me/interests",
  userDashboard: "/user/dashboard",
  notifications: "/notifications",
  notificationsUnreadCount: "/notifications/unread-count",
  notificationRead: (id: string) => `/notifications/${id}/read`,
  notificationsReadAll: "/notifications/read-all",
  parentAddDetails: "/parent/add-details",
  parentSendOtp: "/parent/send-otp",
  parentVerifyOtp: "/parent/verify-otp",
  requestCreate: "/requests/create",
  requestsMe: "/requests/me",
  requestsMentorIncoming: "/requests/mentor/incoming",
  requestMentorAccept: (requestId: string) => `/requests/${requestId}/mentor/accept`,
  requestMentorReject: (requestId: string) => `/requests/${requestId}/mentor/reject`,
  mentorsMeProfile: "/mentors/me/profile",
  mentorsMeOnboarding: "/mentors/me/onboarding",
  mentorAssessmentSummary: (type: "KNOWLEDGE" | "PEDAGOGY") =>
    `/mentors/me/assessments/${type}`,
  mentorAssessmentAttempts: (type: "KNOWLEDGE" | "PEDAGOGY") =>
    `/mentors/me/assessments/${type}/attempts`,
  mentorAssessmentCurrent: (type: "KNOWLEDGE" | "PEDAGOGY") =>
    `/mentors/me/assessments/${type}/attempt/current`,
  mentorAssessmentSubmit: (attemptId: string) =>
    `/mentors/me/assessments/attempts/${attemptId}/submit`,
  mentorAssessmentTerminate: (attemptId: string) =>
    `/mentors/me/assessments/attempts/${attemptId}/terminate`,
  mentorAssessmentAnswers: (attemptId: string) =>
    `/mentors/me/assessments/attempts/${attemptId}/answers`,
  mentorAssessmentEnter: (attemptId: string) =>
    `/mentors/me/assessments/attempts/${attemptId}/enter`,
  mentorAssessmentIntegrityEvents: (attemptId: string) =>
    `/mentors/me/assessments/attempts/${attemptId}/integrity-events`,
  adminMentorAssessmentIntegrity: (mentorId: string) =>
    `/admin/mentors/${mentorId}/assessment-integrity`,
  adminAssessmentIntegrityAnalytics: "/admin/assessment-integrity/analytics",
  mentorsMeIntroVideo: "/mentors/me/intro-video",
  mentorsMeIntroVideoContent: "/mentors/me/intro-video/content",
  mentorsMeWork: "/mentors/me/work",
  mentorsMeWorkOrder: "/mentors/me/work/order",
  mentorsMeWorkItem: (workItemId: string) => `/mentors/me/work/${workItemId}`,
  mentorsMeWorkItemContent: (workItemId: string) => `/mentors/me/work/${workItemId}/content`,
  mentorsMeResume: "/mentors/me/resume",
  mentorsMeResumeContent: "/mentors/me/resume/content",
  mentorsMeLearningPackages: "/mentors/me/learning-packages",
  mentorsMeLearningPackageRelationships: "/mentors/me/learning-packages/relationships",
  mentorLearningPackages: (mentorId: string) =>
    `/mentors/${mentorId}/learning-packages`,
  learningPackagesPurchase: "/learning-packages/purchase",
  learningPackagesMy: "/learning-packages/my",
  learningPackageById: (purchaseId: string) => `/learning-packages/${purchaseId}`,
  paymentConfirm: "/payment/confirm",
  paymentCheckout: (paymentId: string) => `/payments/${paymentId}/checkout`,
  paymentVerify: (paymentId: string) => `/payments/${paymentId}/verify`,
  mentorsMePayouts: "/mentors/me/payouts",
  mentorsMePayoutsRefresh: "/mentors/me/payouts/refresh",
  mentorsSearch: "/mentors/search",
  mentorById: (mentorId: string) => `/mentors/${mentorId}`,
  mentorIntroVideo: (mentorId: string) => `/mentors/${mentorId}/intro-video`,
  mentorShowcase: (mentorId: string) => `/mentors/${mentorId}/showcase`,
  mentorWorkContent: (mentorId: string, workItemId: string) =>
    `/mentors/${mentorId}/work/${workItemId}/content`,
  mentorResumeContent: (mentorId: string) => `/mentors/${mentorId}/resume/content`,
  bookings: "/bookings",
  bookingById: (bookingId: string) => `/bookings/${bookingId}`,
  bookingMeetingLink: (bookingId: string) => `/bookings/${bookingId}/meeting-link`,
  bookingJoin: (bookingId: string) => `/bookings/${bookingId}/join`,
  bookingComplete: (bookingId: string) => `/bookings/${bookingId}/complete`,
  bookingReport: (bookingId: string) => `/bookings/${bookingId}/report`,
  bookingSessionStartOtp: (bookingId: string) =>
    `/bookings/${bookingId}/session-start-otp`,
  bookingEnd: (bookingId: string) => `/bookings/${bookingId}/end`,
  payments: "/payments",
  paymentById: (paymentId: string) => `/payments/${paymentId}`,
  requestMentorConfirm: (requestId: string) =>
    `/requests/${requestId}/mentor/confirm`,
  adminPortalAdmins: "/admin/admins",
  adminQuestionBankStatus: "/admin/question-bank/status",
  adminQuestionBankPlaces: "/admin/question-bank/places",
  adminQuestionBankMaterials: "/admin/question-bank/materials",
  adminQuestionBankStartAll: "/admin/question-bank/materials/start-all",
  adminQuestionBankMaterial: (id: number) => `/admin/question-bank/materials/${id}`,
  adminQuestionBankMaterialAction: (id: number, action: "start" | "stop" | "file") =>
    `/admin/question-bank/materials/${id}/${action}`,
  adminQuestionBankQuestions: "/admin/question-bank/questions",
  adminQuestionBankQuestion: (id: number) => `/admin/question-bank/questions/${id}`,
  adminQuestionBankImport: "/admin/question-bank/questions/import",
  adminQuestionBankReview: "/admin/question-bank/questions/review",
  adminOverview: "/admin/overview",
  adminSearch: "/admin/search",
  adminMentors: "/admin/mentors",
  adminMentorById: (id: string) => `/admin/mentors/${id}`,
  adminMentorSuspend: (id: string) => `/admin/mentors/${id}/suspend`,
  adminMentorReactivate: (id: string) => `/admin/mentors/${id}/reactivate`,
  adminMentees: "/admin/mentees",
  adminMenteeById: (id: string) => `/admin/mentees/${id}`,
  adminMenteeSuspend: (id: string) => `/admin/mentees/${id}/suspend`,
  adminMenteeReactivate: (id: string) => `/admin/mentees/${id}/reactivate`,
  adminBookings: "/admin/bookings",
  adminBookingById: (id: string) => `/admin/bookings/${id}`,
  adminFinanceSummary: "/admin/finance/summary",
  adminFinanceTransactions: "/admin/finance/transactions",
  adminVerification: "/admin/verification",
  adminKycPending: "/admin/kyc/pending",
  adminKycApproveParent: (parentDetailsId: string) =>
    `/admin/kyc/parent/${parentDetailsId}/approve`,
  adminKycRejectParent: (parentDetailsId: string) =>
    `/admin/kyc/parent/${parentDetailsId}/reject`,
  adminKycApproveUserSelf: (userId: string) =>
    `/admin/kyc/user-self/${userId}/approve`,
  adminKycRejectUserSelf: (userId: string) =>
    `/admin/kyc/user-self/${userId}/reject`,
  adminKycApproveMentor: (mentorId: string) =>
    `/admin/kyc/mentors/${mentorId}/approve`,
  adminKycRejectMentor: (mentorId: string) =>
    `/admin/kyc/mentors/${mentorId}/reject`,
  adminKycMentorDocument: (mentorId: string, kind: "pan" | "aadhaar") =>
    `/admin/kyc/mentors/${mentorId}/documents/${kind}`,
  adminKycMentorRequestInfo: (mentorId: string) =>
    `/admin/kyc/mentors/${mentorId}/request-info`,
  adminAssessments: "/admin/assessments",
  adminReports: "/admin/reports",
  adminReportById: (id: string) => `/admin/reports/${id}`,
  adminPackagesSummary: "/admin/packages/summary",
  adminPackages: "/admin/packages",
  adminCategories: "/admin/categories",
  adminCalendar: "/admin/calendar",
  adminCalendarRetrySync: (bookingId: string) =>
    `/admin/calendar/bookings/${bookingId}/retry-sync`,
  adminCalendarResolveIssue: (bookingId: string) =>
    `/admin/calendar/issues/${bookingId}/resolve`,
  adminNotifications: "/admin/notifications",
  adminNotificationRead: (id: string) => `/admin/notifications/${id}/read`,
  adminNotificationDeliveries: "/admin/notification-deliveries",
  adminNotificationDeliveryRetry: (id: string) =>
    `/admin/notification-deliveries/${id}/retry`,
  adminNotificationPreview: "/admin/notification-deliveries/preview",
  adminAuditLog: "/admin/audit-log",
  adminSettings: "/admin/settings",
  quizzes: "/quizzes",
  quizAccess: "/quizzes/access",
  quizById: (id: string | number) => `/quizzes/${id}`,
  quizFinish: (id: string | number) => `/quizzes/${id}/finish`,
  tutorAccess: "/tutor/access",
  tutorMessages: "/tutor/messages",
  mentorsMeIdentityDocuments: "/mentors/me/identity-documents",
  mentorsMeIdentityDocument: (kind: "pan" | "aadhaar") =>
    `/mentors/me/identity-documents/${kind}`,
  mentorsMeIdentityDocumentContent: (kind: "pan" | "aadhaar") =>
    `/mentors/me/identity-documents/${kind}/content`,
  mentorsMeGoogleCalendar: "/mentors/me/google-calendar",
  mentorsMeGoogleCalendarConnect: "/mentors/me/google-calendar/connect",
  mentorsMeWeeklyAvailability: "/mentors/me/weekly-availability",
  mentorWeeklyAvailability: (mentorId: string) =>
    `/mentors/${mentorId}/weekly-availability`,
  mentorBookableSlots: (mentorId: string) =>
    `/mentors/${mentorId}/bookable-slots`,
  bookingReschedule: (bookingId: string) => `/bookings/${bookingId}/reschedule`,
  bookingCancel: (bookingId: string) => `/bookings/${bookingId}/cancel`,
  bookingCalendarSync: (bookingId: string) =>
    `/bookings/${bookingId}/calendar-sync`,
} as const;
