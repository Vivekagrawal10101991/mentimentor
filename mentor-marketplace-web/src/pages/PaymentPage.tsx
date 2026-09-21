import { FormEvent, useMemo, useState } from "react";
import { useLocation, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { normalizeApiError } from "@/lib/apiError";
import { openCashfreeCheckout } from "@/lib/cashfreeCheckout";
import { navigateBack } from "@/lib/navigateBack";
import { endpoints, httpClient } from "@/services/api";
import type { CheckoutSession } from "@/types";

const UUID_RE =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function formatInrFromPaise(amountPaise: number): string {
  const rupees = amountPaise / 100;
  return `₹${rupees.toLocaleString(undefined, {
    maximumFractionDigits: 0,
  })}`;
}

/** Legacy query: whole rupees (no minor units). */
function parseRupees(raw: string | null): number {
  if (raw == null || raw.trim() === "") {
    return 0;
  }
  const n = Number.parseFloat(raw.replace(/,/g, ""));
  if (!Number.isFinite(n) || n < 0) {
    return 0;
  }
  return Math.round(n);
}

/**
 * Session payment checkout. Uses Cashfree when a paymentId is provided and Cashfree is configured.
 */
export function PaymentPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { bookingId } = useParams<{ bookingId: string }>();
  const [searchParams] = useSearchParams();
  const validId = bookingId && UUID_RE.test(bookingId);
  const paymentId = searchParams.get("paymentId");

  function goBack() {
    navigateBack(navigate, { fallback: "/", locationKey: location.key });
  }

  const amountPaise = useMemo(() => {
    const paiseRaw = searchParams.get("amountPaise");
    if (paiseRaw != null && paiseRaw.trim() !== "") {
      const n = Number.parseInt(paiseRaw, 10);
      if (Number.isFinite(n) && n >= 0) {
        return n;
      }
    }
    const rupees = parseRupees(searchParams.get("amount"));
    return rupees * 100;
  }, [searchParams]);

  const sessionStartPath = bookingId
    ? `/bookings/${bookingId}/session`
    : null;

  const [paying, setPaying] = useState(false);
  const [success, setSuccess] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handlePay(event: FormEvent) {
    event.preventDefault();
    if (paying || success) {
      return;
    }
    setPaying(true);
    setError(null);
    try {
      if (paymentId && UUID_RE.test(paymentId)) {
        const { data } = await httpClient.post<CheckoutSession>(
          endpoints.paymentCheckout(paymentId)
        );
        if (data.cashfreeEnabled && data.paymentSessionId) {
          await openCashfreeCheckout(data.paymentSessionId, data.cashfreeMode);
          return;
        }
        await httpClient.post(endpoints.paymentConfirm, {
          paymentId,
          providerTransactionId: `mock_session_${crypto.randomUUID().replace(/-/g, "").slice(0, 16)}`,
        });
        navigate(`/payment/callback?payment_id=${paymentId}`, { replace: true });
        return;
      }
      // Legacy demo path without a payment id.
      await new Promise((r) => window.setTimeout(r, 600));
      setSuccess(true);
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setPaying(false);
    }
  }

  if (!validId) {
    return (
      <div className="mx-auto max-w-lg">
        <div className="alert-error">
          <p className="font-semibold text-rose-900">Invalid booking link.</p>
          <button type="button" onClick={goBack} className="link-subtle mt-3 inline-block text-sm">
            Go back
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-lg space-y-8">
      <div>
        <button type="button" onClick={goBack} className="link-back">
          <span aria-hidden>←</span> Back
        </button>
      </div>

      <section className="card-surface relative overflow-hidden p-6 sm:p-8">
        <div className="relative">
          <p className="text-xs font-semibold uppercase tracking-wider text-primary-600">
            Checkout
          </p>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
            Session payment
          </h1>
          <p className="mt-2 text-sm text-slate-600">
            Amount is calculated by MentiMentor from the completed session.
          </p>

          <dl className="mt-8 space-y-4 rounded-2xl border border-slate-100 bg-slate-50/80 p-5">
            <div className="flex items-baseline justify-between gap-4">
              <dt className="text-sm font-semibold text-slate-800">Total due</dt>
              <dd className="text-3xl font-bold tabular-nums text-slate-900">
                {formatInrFromPaise(amountPaise)}
              </dd>
            </div>
          </dl>

          {error ? <div className="alert-error mt-6 text-sm">{error}</div> : null}

          {success ? (
            <div className="alert-success mt-8" role="status">
              <p className="font-semibold">Payment recorded</p>
              {sessionStartPath ? (
                <button
                  type="button"
                  className="btn-primary mt-4"
                  onClick={() => navigate(sessionStartPath)}
                >
                  Continue
                </button>
              ) : null}
            </div>
          ) : (
            <form onSubmit={handlePay} className="mt-8">
              <button type="submit" className="btn-primary w-full" disabled={paying}>
                {paying ? "Opening checkout…" : "Continue to payment"}
              </button>
            </form>
          )}
        </div>
      </section>
    </div>
  );
}
