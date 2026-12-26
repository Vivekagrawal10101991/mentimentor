import { useEffect, useState, type FormEvent } from "react";
import { COUNTRY_CODES } from "@/constants/countryCodes";
import { normalizeApiError } from "@/lib/apiError";
import { endpoints, httpClient } from "@/services/api";
import type { SendOtpResponse } from "@/types";
import type { LinkedParents } from "@/types/progress";
import { alertClass, cardClass, cardTitle, fieldClass, plainButton, primaryButton } from "./shared";

/** Lets a student add a parent, who confirms with a code sent to their own phone. */
export function ParentAccessView() {
  const [linked, setLinked] = useState<LinkedParents | null>(null);
  const [name, setName] = useState("");
  const [countryCode, setCountryCode] = useState("+91");
  const [phoneNumber, setPhoneNumber] = useState("");
  const [requestId, setRequestId] = useState<string | null>(null);
  const [texted, setTexted] = useState(true);
  const [otpCode, setOtpCode] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    httpClient
      .get<LinkedParents>(endpoints.parentAccess)
      .then((res) => {
        if (!cancelled) setLinked(res.data);
      })
      .catch((e) => {
        if (!cancelled) setError(normalizeApiError(e));
      });
    return () => {
      cancelled = true;
    };
  }, []);

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError(null);
    try {
      await action();
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      setBusy(false);
    }
  }

  function sendCode(event: FormEvent) {
    event.preventDefault();
    void run(async () => {
      const { data } = await httpClient.post<SendOtpResponse>(endpoints.parentAccessCode, {
        countryCode,
        phoneNumber,
      });
      setOtpCode("");
      setTexted(data.deliveryHint === "sms");
      setRequestId(data.otpRequestId);
    });
  }

  function confirm(event: FormEvent) {
    event.preventDefault();
    void run(async () => {
      const { data } = await httpClient.post<LinkedParents>(endpoints.parentAccess, {
        name,
        code: { otpRequestId: requestId, otpCode },
      });
      setLinked(data);
      setRequestId(null);
      setName("");
      setPhoneNumber("");
    });
  }

  function remove(id: number, parentName: string) {
    if (!window.confirm(`Stop ${parentName} from seeing your dashboard and payments?`)) return;
    void run(async () => {
      const { data } = await httpClient.delete<LinkedParents>(endpoints.parentAccessById(id));
      setLinked(data);
    });
  }

  return (
    <div className="space-y-4">
      <section className={cardClass}>
        <h2 className={cardTitle}>Parent login</h2>
        <p className="mt-1 text-sm text-slate-600">
          A parent signs in with their own phone number, using &quot;Parent&quot; on the sign-in page. They can see
          your quiz results, the questions you ask the AI tutor, mentor feedback, payments and receipts, and they can
          pay for your classes. They can&apos;t take quizzes, use the tutor or book classes.
        </p>
        {linked && linked.parents.length > 0 ? (
          <ul className="mt-3 divide-y divide-slate-100">
            {linked.parents.map((p) => (
              <li key={p.id} className="flex items-center justify-between gap-3 py-3 text-sm">
                <span>
                  <span className="block font-medium text-slate-900">{p.name}</span>
                  <span className="text-slate-600">{p.phone}</span>
                </span>
                {linked.canRemove ? (
                  <button
                    type="button"
                    className={plainButton}
                    disabled={busy}
                    aria-label={`Remove ${p.name}`}
                    onClick={() => remove(p.id, p.name)}
                  >
                    Remove
                  </button>
                ) : null}
              </li>
            ))}
          </ul>
        ) : null}
      </section>

      {error ? (
        <p role="alert" className={alertClass}>
          {error}
        </p>
      ) : null}

      {linked && linked.parents.length < linked.limit ? (
        requestId ? (
          <form onSubmit={confirm} className={`${cardClass} space-y-4`}>
            <h2 className={cardTitle}>Enter the code</h2>
            <p className="text-sm text-slate-600">
              {texted
                ? `We sent a code to ${countryCode} ${phoneNumber}. Ask your parent for it.`
                : "Text messages are switched off on this copy of the site, so the code is in the server log."}
            </p>
            <label className="block">
              <span className="mb-1 block text-sm font-medium text-slate-700">Code</span>
              <input
                className={fieldClass}
                inputMode="numeric"
                autoComplete="off"
                maxLength={6}
                value={otpCode}
                onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, ""))}
              />
            </label>
            <div className="flex gap-3">
              <button type="submit" className={primaryButton} disabled={busy || otpCode.length < 4}>
                Add parent
              </button>
              <button type="button" className={plainButton} disabled={busy} onClick={() => setRequestId(null)}>
                Change number
              </button>
            </div>
          </form>
        ) : (
          <form onSubmit={sendCode} className={`${cardClass} space-y-4`}>
            <h2 className={cardTitle}>Add a parent</h2>
            <label className="block">
              <span className="mb-1 block text-sm font-medium text-slate-700">Name, such as Mother</span>
              <input className={fieldClass} maxLength={64} value={name} onChange={(e) => setName(e.target.value)} />
            </label>
            <div className="flex gap-3">
              <label className="block w-32 shrink-0">
                <span className="mb-1 block text-sm font-medium text-slate-700">Country</span>
                <select className={fieldClass} value={countryCode} onChange={(e) => setCountryCode(e.target.value)}>
                  {COUNTRY_CODES.map((c) => (
                    <option key={c.iso2} value={c.code} aria-label={`${c.label} ${c.code}`}>
                      {c.flag} {c.code}
                    </option>
                  ))}
                </select>
              </label>
              <label className="block min-w-0 flex-1">
                <span className="mb-1 block text-sm font-medium text-slate-700">Parent&apos;s phone number</span>
                <input
                  className={fieldClass}
                  type="tel"
                  autoComplete="off"
                  maxLength={15}
                  value={phoneNumber}
                  onChange={(e) => setPhoneNumber(e.target.value.replace(/\D/g, ""))}
                />
              </label>
            </div>
            <button type="submit" className={primaryButton} disabled={busy || !name.trim() || phoneNumber.length < 6}>
              {busy ? "Sending…" : "Send code to parent"}
            </button>
          </form>
        )
      ) : null}
    </div>
  );
}
