import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { normalizeApiError } from "@/lib/apiError";
import { openCashfreeCheckout } from "@/lib/cashfreeCheckout";
import { httpClient } from "@/services/api";
import type { CheckoutSession } from "@/types";
import type { PaymentRow } from "@/types/progress";
import { alertClass, cardClass, cardTitle, formatDate, paymentTitle, plainButton, primaryButton, rupees } from "./shared";

const STATE_LABEL: Record<PaymentRow["state"], string> = {
  DUE: "To pay",
  PAID: "Paid",
  PARTLY_REFUNDED: "Partly refunded",
  REFUNDED: "Refunded",
};

export function PaymentsView({
  url,
  checkoutUrl,
  confirmUrl,
  receiptPath,
}: {
  url: string;
  checkoutUrl: (paymentId: string) => string;
  confirmUrl: string;
  receiptPath: (paymentId: string) => string;
}) {
  const navigate = useNavigate();
  const [payments, setPayments] = useState<PaymentRow[] | null>(null);
  const [paying, setPaying] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setPayments(null);
    setError(null);
    httpClient
      .get<PaymentRow[]>(url)
      .then((res) => {
        if (!cancelled) setPayments(res.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      });
    return () => {
      cancelled = true;
    };
  }, [url]);

  async function pay(paymentId: string) {
    setPaying(paymentId);
    setError(null);
    try {
      const { data } = await httpClient.post<CheckoutSession>(checkoutUrl(paymentId));
      if (data.cashfreeEnabled && data.paymentSessionId) {
        await openCashfreeCheckout(data.paymentSessionId, data.cashfreeMode);
        return;
      }
      // Test copies without Cashfree. The live server refuses this call.
      await httpClient.post(confirmUrl, {
        paymentId,
        providerTransactionId: `mock_${crypto.randomUUID().replace(/-/g, "").slice(0, 16)}`,
      });
      navigate(`/payment/callback?payment_id=${paymentId}`);
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      setPaying(null);
    }
  }

  const due = payments?.filter((p) => p.state === "DUE") ?? [];
  const done = payments?.filter((p) => p.state !== "DUE") ?? [];

  return (
    <div className="space-y-4">
      {error ? (
        <p role="alert" className={alertClass}>
          {error}
        </p>
      ) : null}
      {!payments && !error ? <p className="text-sm text-slate-500">Loading payments…</p> : null}
      {due.length > 0 ? (
        <section className={cardClass}>
          <h2 className={cardTitle}>To pay</h2>
          <ul className="divide-y divide-slate-100">
            {due.map((p) => (
              <li key={p.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                <PaymentText payment={p} />
                <button
                  type="button"
                  className={primaryButton}
                  disabled={paying !== null}
                  onClick={() => void pay(p.id)}
                >
                  {paying === p.id ? "Opening…" : `Pay ${rupees(p.amount)}`}
                </button>
              </li>
            ))}
          </ul>
        </section>
      ) : null}
      {payments ? (
        <section className={cardClass}>
          <h2 className={cardTitle}>Payments and receipts</h2>
          {done.length === 0 ? (
            <p className="mt-1 text-sm text-slate-600">No payments yet.</p>
          ) : (
            <ul className="divide-y divide-slate-100">
              {done.map((p) => (
                <li key={p.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <PaymentText payment={p} />
                  <span className="flex items-center gap-4">
                    <span className="text-right text-sm">
                      <span className="block font-semibold tabular-nums text-slate-900">{rupees(p.amount)}</span>
                      <span className="text-xs text-slate-600">{STATE_LABEL[p.state]}</span>
                    </span>
                    <Link to={receiptPath(p.id)} className={plainButton}>
                      Receipt
                    </Link>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>
      ) : null}
    </div>
  );
}

function PaymentText({ payment }: { payment: PaymentRow }) {
  return (
    <span className="min-w-0 text-sm">
      <span className="block font-medium text-slate-900">{paymentTitle(payment)}</span>
      <span className="text-xs text-slate-500">
        With {payment.mentorName}
        {payment.state === "DUE" ? "" : `, paid ${formatDate(payment.date)}`}
      </span>
    </span>
  );
}
