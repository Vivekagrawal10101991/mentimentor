import { FormEvent, useMemo, useState } from "react";
import { useLocation, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { normalizeApiError } from "@/lib/apiError";
import { openCashfreeCheckout } from "@/lib/cashfreeCheckout";
import { formatInrRupees } from "@/lib/money";
import { navigateBack } from "@/lib/navigateBack";
import { endpoints, httpClient } from "@/services/api";
import type { CheckoutSession } from "@/types";

const UUID_RE =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

/**
 * Package checkout: amounts come from the backend order; Cashfree hosted checkout when configured.
 */
export function PackagePaymentPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { purchaseId } = useParams<{ purchaseId: string }>();
  const [searchParams] = useSearchParams();
  const validId = purchaseId && UUID_RE.test(purchaseId);

  const paymentId = searchParams.get("paymentId");
  const mentorId = searchParams.get("mentorId");
  const displayName = searchParams.get("name") ?? "Learning package";
  const classCount = Number(searchParams.get("classes") ?? "0");
  const perClass = Number(searchParams.get("perClass") ?? "0");
  const savings = Number(searchParams.get("savings") ?? "0");
  const validityDays = Number(searchParams.get("validity") ?? "0");
  const amountRupees = useMemo(() => {
    const raw = searchParams.get("amount");
    const n = Number(raw);
    return Number.isFinite(n) && n >= 0 ? Math.round(n) : 0;
  }, [searchParams]);

  const [paying, setPaying] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const bookingFallback = mentorId ? `/mentors/${mentorId}/book` : "/";

  function goBack() {
    navigateBack(navigate, {
      fallback: bookingFallback,
      locationKey: location.key,
    });
  }

  async function handlePay(event: FormEvent) {
    event.preventDefault();
    if (paying || !paymentId) return;
    setPaying(true);
    setError(null);
    try {
      const { data } = await httpClient.post<CheckoutSession>(
        endpoints.paymentCheckout(paymentId)
      );

      if (data.cashfreeEnabled && data.paymentSessionId) {
        await openCashfreeCheckout(data.paymentSessionId, data.cashfreeMode);
        return;
      }

      // Local/dev without Cashfree keys: keep mock confirm path.
      await httpClient.post(endpoints.paymentConfirm, {
        paymentId,
        providerTransactionId: `mock_pkg_${crypto.randomUUID().replace(/-/g, "").slice(0, 16)}`,
      });
      navigate(
        `/payment/callback?payment_id=${paymentId}&purchase_id=${purchaseId}&mentor_id=${mentorId ?? ""}`,
        { replace: true }
      );
    } catch (err) {
      setError(normalizeApiError(err));
      setPaying(false);
    }
  }

  if (!validId || !paymentId || !UUID_RE.test(paymentId)) {
    return (
      <div className="mx-auto max-w-lg px-4 py-6">
        <div className="alert-error">
          <p className="font-semibold text-rose-900">Invalid package payment link.</p>
          <button type="button" onClick={goBack} className="link-subtle mt-3 inline-block text-sm">
            Go back
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-lg space-y-8 px-4 py-6">
      <button type="button" onClick={goBack} className="link-back">
        <span aria-hidden>←</span> Back
      </button>

      <section className="card-surface p-6 sm:p-8">
        <p className="text-xs font-semibold uppercase tracking-wider text-primary-600">
          Checkout
        </p>
        <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
          {displayName}
        </h1>
        <p className="mt-2 text-sm text-slate-600">
          {classCount > 0
            ? `${classCount} ${classCount === 1 ? "class" : "classes"}`
            : "Learning package"}
          {validityDays > 0 ? ` · Expires in ${validityDays} days` : null}
        </p>

        <dl className="mt-8 space-y-4 rounded-2xl border border-slate-100 bg-slate-50/80 p-5">
          {perClass > 0 ? (
            <div className="flex items-baseline justify-between gap-4">
              <dt className="text-sm text-slate-600">Price per session</dt>
              <dd className="font-semibold tabular-nums text-slate-900">
                {formatInrRupees(perClass)}
              </dd>
            </div>
          ) : null}
          {savings > 0 ? (
            <div className="flex items-baseline justify-between gap-4">
              <dt className="text-sm text-slate-600">You save</dt>
              <dd className="font-semibold tabular-nums text-emerald-700">
                {formatInrRupees(savings)}
              </dd>
            </div>
          ) : null}
          <div className="flex items-baseline justify-between gap-4 border-t border-slate-200/80 pt-4">
            <dt className="text-sm font-semibold text-slate-800">Package total</dt>
            <dd className="text-3xl font-bold tabular-nums text-slate-900">
              {formatInrRupees(amountRupees)}
            </dd>
          </div>
        </dl>

        {error ? <div className="alert-error mt-6 text-sm">{error}</div> : null}

        <form onSubmit={handlePay} className="mt-8">
          <button type="submit" className="btn-primary w-full" disabled={paying}>
            {paying ? "Opening checkout…" : "Continue to payment"}
          </button>
        </form>
      </section>
    </div>
  );
}
