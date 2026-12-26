import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Logo } from "@/components/Logo";
import { PaymentsView } from "@/components/progress/PaymentsView";
import { PerformanceView } from "@/components/progress/PerformanceView";
import { ProgressTabs } from "@/components/progress/ProgressTabs";
import { alertClass, fieldClass, plainButton } from "@/components/progress/shared";
import { normalizeApiError } from "@/lib/apiError";
import { clearStoredSession } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type { Child } from "@/types/progress";

/** What a parent sees after signing in: their child's performance and payments, and nothing else. */
export function ParentPage() {
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const [children, setChildren] = useState<Child[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    httpClient
      .get<Child[]>(endpoints.parentChildren)
      .then((res) => {
        if (!cancelled) setChildren(res.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const child = children?.find((c) => c.id === params.get("child")) ?? children?.[0];

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-2xl items-center justify-between px-4 py-3">
          <Logo className="h-10 w-auto" />
          <button
            type="button"
            className={plainButton}
            onClick={() => {
              clearStoredSession();
              navigate("/parent/login", { replace: true });
            }}
          >
            Sign out
          </button>
        </div>
      </header>
      <main className="mx-auto w-full max-w-2xl space-y-4 px-4 py-5">
        <h1 className="text-2xl font-bold text-[#101A5C]">{child ? child.name : "Parent dashboard"}</h1>
        {error ? (
          <p role="alert" className={alertClass}>
            {error}
          </p>
        ) : null}
        {!children && !error ? <p className="text-sm text-slate-500">Loading…</p> : null}
        {children?.length === 0 ? (
          <p className={alertClass}>
            No student is linked to your number now. Ask your child to add you from their performance page.
          </p>
        ) : null}
        {child && children && children.length > 1 ? (
          <label className="block">
            <span className="mb-1 block text-sm font-medium text-slate-700">Child</span>
            <select
              className={fieldClass}
              value={child.id}
              onChange={(e) =>
                setParams(
                  (prev) => {
                    prev.set("child", e.target.value);
                    return prev;
                  },
                  { replace: true }
                )
              }
            >
              {children.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </label>
        ) : null}
        {child ? (
          <ProgressTabs
            key={child.id}
            tabs={[
              {
                id: "performance",
                label: "Performance",
                content: <PerformanceView url={endpoints.parentChildProgress(child.id)} forParent />,
              },
              {
                id: "payments",
                label: "Payments",
                content: (
                  <PaymentsView
                    url={endpoints.parentChildPayments(child.id)}
                    checkoutUrl={endpoints.parentCheckout}
                    confirmUrl={endpoints.parentConfirmPayment}
                    receiptPath={(id) => `/parent/receipts/${id}`}
                  />
                ),
              },
            ]}
          />
        ) : null}
      </main>
    </div>
  );
}
