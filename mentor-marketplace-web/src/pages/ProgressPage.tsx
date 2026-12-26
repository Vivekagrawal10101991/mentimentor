import { MobileHeader } from "@/components/ui/mobile-header";
import { ParentAccessView } from "@/components/progress/ParentAccessView";
import { PaymentsView } from "@/components/progress/PaymentsView";
import { PerformanceView } from "@/components/progress/PerformanceView";
import { ProgressTabs } from "@/components/progress/ProgressTabs";
import { useRequireAuth } from "@/hooks/useRequireAuth";
import { endpoints } from "@/services/api";

/** The student's own performance, payments and parent logins. */
export function ProgressPage() {
  const allowed = useRequireAuth();
  if (!allowed) return null;
  return (
    <div className="min-h-screen bg-slate-50">
      <MobileHeader title="My performance" showBack />
      <main className="mx-auto w-full max-w-2xl space-y-4 px-4 py-5">
        <ProgressTabs
          tabs={[
            {
              id: "performance",
              label: "Performance",
              content: <PerformanceView url={endpoints.progress} forParent={false} />,
            },
            {
              id: "payments",
              label: "Payments",
              content: (
                <PaymentsView
                  url={endpoints.progressPayments}
                  checkoutUrl={endpoints.paymentCheckout}
                  confirmUrl={endpoints.paymentConfirm}
                  receiptPath={(id) => `/progress/receipts/${id}`}
                />
              ),
            },
            { id: "parents", label: "Parent login", content: <ParentAccessView /> },
          ]}
        />
      </main>
    </div>
  );
}
