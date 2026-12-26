import { useEffect, useState } from "react";
import { useLocation, useNavigate, useParams } from "react-router-dom";
import { Printer } from "lucide-react";
import { Logo } from "@/components/Logo";
import { alertClass, formatDate, paymentTitle, plainButton, primaryButton, rupees } from "@/components/progress/shared";
import { normalizeApiError } from "@/lib/apiError";
import { navigateBack } from "@/lib/navigateBack";
import { isParentSession } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type { Receipt } from "@/types/progress";

/** One receipt, laid out to print or save as a PDF. For students and parents. */
export function ReceiptPage() {
  const { paymentId = "" } = useParams<{ paymentId: string }>();
  const navigate = useNavigate();
  const location = useLocation();
  const [receipt, setReceipt] = useState<Receipt | null>(null);
  const [error, setError] = useState<string | null>(null);
  const parent = isParentSession();

  useEffect(() => {
    let cancelled = false;
    httpClient
      .get<Receipt>(parent ? endpoints.parentReceipt(paymentId) : endpoints.progressReceipt(paymentId))
      .then((res) => {
        if (!cancelled) setReceipt(res.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      });
    return () => {
      cancelled = true;
    };
  }, [parent, paymentId]);

  const payment = receipt?.payment;
  return (
    <div className="min-h-screen bg-slate-50 print:bg-white">
      <main className="mx-auto w-full max-w-xl space-y-4 px-4 py-6">
        <div className="flex justify-between print:hidden">
          <button
            type="button"
            className={plainButton}
            onClick={() =>
              navigateBack(navigate, {
                fallback: parent ? "/parent?tab=payments" : "/progress?tab=payments",
                locationKey: location.key,
              })
            }
          >
            Back
          </button>
          {receipt ? (
            <button type="button" className={primaryButton} onClick={() => window.print()}>
              <Printer className="h-4 w-4" aria-hidden />
              Print or save as PDF
            </button>
          ) : null}
        </div>
        {error ? (
          <p role="alert" className={alertClass}>
            {error}
          </p>
        ) : null}
        {receipt && payment ? (
          <article className="rounded-2xl border border-slate-200 bg-white p-6 sm:p-8">
            <Logo className="h-12 w-auto" />
            <h1 className="mt-6 text-2xl font-bold text-[#101A5C]">Payment receipt</h1>
            <dl className="mt-4 divide-y divide-slate-100 text-sm">
              <Row label="Receipt number" value={receipt.number} />
              <Row label="Date" value={formatDate(payment.date)} />
              <Row label="Student" value={receipt.studentName} />
              <Row label="Mentor" value={payment.mentorName} />
              <Row label="For" value={paymentTitle(payment)} />
              {receipt.transactionId ? <Row label="Transaction" value={receipt.transactionId} /> : null}
              <Row label="Amount paid" value={rupees(payment.amount)} strong />
              {payment.refunded > 0 ? <Row label="Refunded" value={rupees(payment.refunded)} strong /> : null}
            </dl>
            <p className="mt-6 text-xs text-slate-500">This is a payment receipt, not a tax invoice.</p>
          </article>
        ) : null}
      </main>
    </div>
  );
}

function Row({ label, value, strong }: { label: string; value: string; strong?: boolean }) {
  return (
    <div className="flex justify-between gap-6 py-2.5">
      <dt className="shrink-0 text-slate-600">{label}</dt>
      <dd className={`min-w-0 break-all text-right text-slate-900 ${strong ? "text-base font-semibold" : ""}`}>
        {value}
      </dd>
    </div>
  );
}
