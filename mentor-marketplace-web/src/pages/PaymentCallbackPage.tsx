import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { normalizeApiError } from "@/lib/apiError";
import { isParentSession } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type { PaymentVerifyResult } from "@/types";

/**
 * Return URL target after Cashfree hosted checkout.
 * Always re-verifies with the backend — never trusts the redirect alone.
 */
export function PaymentCallbackPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const paymentId = searchParams.get("payment_id") ?? searchParams.get("paymentId");
  const mentorId = searchParams.get("mentor_id") ?? searchParams.get("mentorId");

  const [result, setResult] = useState<PaymentVerifyResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!paymentId) {
      setError("Missing payment reference.");
      setLoading(false);
      return;
    }
    let cancelled = false;
    (async () => {
      try {
        const { data } = await httpClient.post<PaymentVerifyResult>(
          isParentSession()
            ? endpoints.parentVerifyPayment(paymentId)
            : endpoints.paymentVerify(paymentId)
        );
        if (!cancelled) setResult(data);
      } catch (err) {
        if (!cancelled) setError(normalizeApiError(err));
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [paymentId]);

  const paid =
    result?.status === "PAID" ||
    result?.status === "SUCCESS" ||
    result?.status === "COMPLETED";

  return (
    <div className="mx-auto max-w-lg px-4 py-10">
      <section className="card-surface p-6 sm:p-8">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">
          Payment status
        </h1>

        {loading ? (
          <p className="mt-4 text-sm text-slate-600">Verifying your payment…</p>
        ) : null}

        {error ? <div className="alert-error mt-6 text-sm">{error}</div> : null}

        {!loading && paid ? (
          <div className="alert-success mt-6" role="status">
            <p className="font-semibold">Payment successful</p>
            {result?.purchaseId ? (
              <p className="mt-1 text-emerald-800/95">
                {isParentSession() ? "The package is ready." : "Your package is ready."}
              </p>
            ) : null}
            {result?.remainingClassCount != null ? (
              <p className="mt-2 text-sm text-emerald-900">
                {result.remainingClassCount} sessions remaining
              </p>
            ) : null}
            <button
              type="button"
              className="btn-primary mt-4"
              onClick={() => {
                if (isParentSession()) {
                  navigate("/parent?tab=payments");
                } else if (result?.purchaseId) {
                  navigate(mentorId ? `/mentors/${mentorId}/book` : "/");
                } else {
                  navigate("/progress?tab=payments");
                }
              }}
            >
              {isParentSession() || !result?.purchaseId ? "See payments" : "Schedule your first session"}
            </button>
          </div>
        ) : null}

        {!loading && result && !paid ? (
          <div className="mt-6 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
            <p className="font-semibold">{result.message || "Payment not completed yet"}</p>
            <p className="mt-1">Status: {result.status}</p>
            <button
              type="button"
              className="btn-secondary mt-4"
              onClick={() => window.location.reload()}
            >
              Check again
            </button>
          </div>
        ) : null}
      </section>
    </div>
  );
}
