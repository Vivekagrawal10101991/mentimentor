import { createBrowserRouter, Navigate, useParams } from "react-router-dom";
import { AppLayout } from "@/layouts/AppLayout";
import { AdminLayout } from "@/components/admin/AdminLayout";
import { BookingPage } from "@/pages/BookingPage";
import { HomePage } from "@/pages/HomePage";
import { AdminLoginPage, LoginPage, ParentLoginPage, SignupPage } from "@/pages/AuthPage";
import { AccountDetailsPage } from "@/pages/AccountDetailsPage";
import { AccountVerificationPage } from "@/pages/AccountVerificationPage";
import { AdminKycPage } from "@/pages/AdminKycPage";
import { RouteErrorPage } from "@/pages/RouteErrorPage";
import { ParentPage } from "@/pages/ParentPage";
import { ProgressPage } from "@/pages/ProgressPage";
import { RateStudentsPage } from "@/pages/RateStudentsPage";
import { ReceiptPage } from "@/pages/ReceiptPage";
import { NotFoundPage } from "@/pages/NotFoundPage";
import { OnboardingPage } from "@/pages/OnboardingPage";
import { ParentVerificationPage } from "@/pages/ParentVerificationPage";
import { MenteeProfilePage } from "@/pages/MenteeProfilePage";
import { MentorOnboardingPage } from "@/pages/MentorOnboardingPage";
import { MentorShowcasePage } from "@/pages/MentorShowcasePage";
import { PaymentPage } from "@/pages/PaymentPage";
import { PackagePaymentPage } from "@/pages/PackagePaymentPage";
import { PaymentCallbackPage } from "@/pages/PaymentCallbackPage";
import { PostLoginHubPage } from "@/pages/PostLoginHubPage";
import { DashboardPage } from "@/pages/DashboardPage";
import { SessionStartPage } from "@/pages/SessionStartPage";
import { MapSearchPage } from "@/pages/MapSearchPage";
import { SearchPage } from "@/pages/SearchPage";
import { FindMentorFlowPage } from "@/pages/FindMentorFlowPage";
import { SessionConfirmationPage } from "@/pages/SessionConfirmationPage";
import { SessionRequestPage } from "@/pages/SessionRequestPage";
import { AiTutorPage } from "@/pages/AiTutorPage";
import { QuizPage } from "@/pages/QuizPage";
import { QuizzesPage } from "@/pages/QuizzesPage";
import { StudyPartnerPage } from "@/pages/StudyPartnerPage";
import { OnlineClassSessionPage } from "@/pages/OnlineClassSessionPage";
import { VideoSessionPage } from "@/pages/VideoSessionPage";
import { AdminOverviewPage } from "@/pages/admin/AdminOverviewPage";
import { AdminMentorsPage } from "@/pages/admin/AdminMentorsPage";
import { AdminMentorDetailPage } from "@/pages/admin/AdminMentorDetailPage";
import { AdminMenteesPage } from "@/pages/admin/AdminMenteesPage";
import { AdminMenteeDetailPage } from "@/pages/admin/AdminMenteeDetailPage";
import { AdminBookingsPage } from "@/pages/admin/AdminBookingsPage";
import { AdminBookingDetailPage } from "@/pages/admin/AdminBookingDetailPage";
import { AdminFinancePage } from "@/pages/admin/AdminFinancePage";
import { AdminPackagesPage } from "@/pages/admin/AdminPackagesPage";
import { AdminQuestionBankPage } from "@/pages/admin/AdminQuestionBankPage";
import { AdminPricingPage } from "@/pages/admin/AdminPricingPage";
import { AdminVerificationPage } from "@/pages/admin/AdminVerificationPage";
import { AdminAssessmentsPage } from "@/pages/admin/AdminAssessmentsPage";
import { AdminReportsPage } from "@/pages/admin/AdminReportsPage";
import { AdminCategoriesPage } from "@/pages/admin/AdminCategoriesPage";
import { AdminCalendarPage } from "@/pages/admin/AdminCalendarPage";
import { AdminNotificationsPage } from "@/pages/admin/AdminNotificationsPage";
import { AdminAuditLogPage } from "@/pages/admin/AdminAuditLogPage";
import { AdminSettingsPage } from "@/pages/admin/AdminSettingsPage";

function SessionStartLegacyRedirect() {
  const { bookingId } = useParams<{ bookingId: string }>();
  if (!bookingId) {
    return <Navigate to="/" replace />;
  }
  return <Navigate to={`/bookings/${bookingId}/start-session`} replace />;
}

function SessionPageRedirect() {
  const { bookingId } = useParams<{ bookingId: string }>();
  if (!bookingId) {
    return <Navigate to="/" replace />;
  }
  return <Navigate to={`/bookings/${bookingId}/session`} replace />;
}

function SessionsAliasRedirect() {
  const { sessionId } = useParams<{ sessionId: string }>();
  if (!sessionId) {
    return <Navigate to="/" replace />;
  }
  return <Navigate to={`/bookings/${sessionId}/session`} replace />;
}

export const router = createBrowserRouter([
  {
    path: "/",
    element: <AppLayout />,
    errorElement: <RouteErrorPage />,
    children: [
      { index: true, element: <HomePage /> },
      { path: "login", element: <LoginPage /> },
      { path: "signup", element: <SignupPage /> },
      { path: "account/verification", element: <AccountVerificationPage /> },
      { path: "account/details", element: <AccountDetailsPage /> },
      { path: "admin/login", element: <AdminLoginPage /> },
      {
        path: "admin",
        element: <AdminLayout />,
        children: [
          { index: true, element: <Navigate to="/admin/overview" replace /> },
          { path: "overview", element: <AdminOverviewPage /> },
          { path: "mentors", element: <AdminMentorsPage /> },
          { path: "mentors/:id", element: <AdminMentorDetailPage /> },
          { path: "mentees", element: <AdminMenteesPage /> },
          { path: "mentees/:id", element: <AdminMenteeDetailPage /> },
          { path: "bookings", element: <AdminBookingsPage /> },
          { path: "bookings/:id", element: <AdminBookingDetailPage /> },
          { path: "finance", element: <AdminFinancePage /> },
          { path: "packages", element: <AdminPackagesPage /> },
          { path: "question-bank", element: <AdminQuestionBankPage /> },
          { path: "pricing", element: <AdminPricingPage /> },
          { path: "verification", element: <AdminVerificationPage /> },
          { path: "assessments", element: <AdminAssessmentsPage /> },
          { path: "reports", element: <AdminReportsPage /> },
          { path: "categories", element: <AdminCategoriesPage /> },
          { path: "calendar", element: <AdminCalendarPage /> },
          { path: "notifications", element: <AdminNotificationsPage /> },
          { path: "audit-log", element: <AdminAuditLogPage /> },
          { path: "settings", element: <AdminSettingsPage /> },
        ],
      },
      { path: "admin/kyc", element: <AdminKycPage /> },
      { path: "onboarding", element: <OnboardingPage /> },
      { path: "parent-verification", element: <ParentVerificationPage /> },
      { path: "profiles", element: <PostLoginHubPage /> },
      { path: "profiles/mentee", element: <MenteeProfilePage /> },
      { path: "profiles/mentor", element: <MentorOnboardingPage /> },
      { path: "mentor-onboarding", element: <MentorOnboardingPage /> },
      { path: "dashboard", element: <DashboardPage /> },
      { path: "progress", element: <ProgressPage /> },
      { path: "progress/receipts/:paymentId", element: <ReceiptPage /> },
      { path: "rate-students", element: <RateStudentsPage /> },
      { path: "parent", element: <ParentPage /> },
      { path: "parent/login", element: <ParentLoginPage /> },
      { path: "parent/receipts/:paymentId", element: <ReceiptPage /> },
      { path: "ai-tutor", element: <AiTutorPage /> },
      { path: "quizzes", element: <QuizzesPage /> },
      { path: "quizzes/:quizId", element: <QuizPage /> },
      { path: "study-partner", element: <StudyPartnerPage /> },
      { path: "video-session", element: <VideoSessionPage /> },
      { path: "requests/create", element: <Navigate to="/find-mentor" replace /> },
      { path: "find-mentor", element: <FindMentorFlowPage /> },
      { path: "search", element: <SearchPage /> },
      { path: "search/offline", element: <MapSearchPage /> },
      { path: "mentors/:mentorId/book", element: <BookingPage /> },
      { path: "mentors/:mentorId/showcase", element: <MentorShowcasePage /> },
      {
        path: "mentors/:mentorId/session-request",
        element: <SessionRequestPage />,
      },
      { path: "bookings/:bookingId/payment", element: <PaymentPage /> },
      {
        path: "learning-packages/:purchaseId/payment",
        element: <PackagePaymentPage />,
      },
      { path: "payment/callback", element: <PaymentCallbackPage /> },
      {
        path: "bookings/:bookingId/confirm",
        element: <SessionConfirmationPage />,
      },
      {
        path: "bookings/:bookingId/start-session",
        element: <SessionStartPage />,
      },
      {
        path: "bookings/:bookingId/session",
        element: <OnlineClassSessionPage />,
      },
      {
        path: "sessions/:sessionId",
        element: <SessionsAliasRedirect />,
      },
      {
        path: "bookings/:bookingId/video-session",
        element: <SessionPageRedirect />,
      },
      {
        path: "bookings/:bookingId/mentors/:mentorId/start",
        element: <SessionStartLegacyRedirect />,
      },
      { path: "*", element: <NotFoundPage /> },
    ],
  },
]);
