import { FormEvent, useEffect, useState } from "react";
import { normalizeApiError } from "@/lib/apiError";
import { endpoints, httpClient } from "@/services/api";
import type { MentorPayoutProfile } from "@/types";

type Envelope = { data: MentorPayoutProfile };

export function MentorPayoutPanel({ onBack }: { onBack?: () => void }) {
  const [profile, setProfile] = useState<MentorPayoutProfile | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [accountHolderName, setAccountHolderName] = useState("");
  const [bankAccountNumber, setBankAccountNumber] = useState("");
  const [bankIfsc, setBankIfsc] = useState("");
  const [upiVpa, setUpiVpa] = useState("");
  const [pan, setPan] = useState("");

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const { data } = await httpClient.get<Envelope>(endpoints.mentorsMePayouts);
      setProfile(data.data);
      setAccountHolderName(data.data.accountHolderName ?? "");
      setBankIfsc(data.data.bankIfsc ?? "");
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, []);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const { data } = await httpClient.put<Envelope>(endpoints.mentorsMePayouts, {
        accountHolderName,
        bankAccountNumber: bankAccountNumber || undefined,
        bankIfsc: bankIfsc || undefined,
        upiVpa: upiVpa || undefined,
        pan: pan || undefined,
      });
      setProfile(data.data);
      setBankAccountNumber("");
      setUpiVpa("");
      setPan("");
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setSaving(false);
    }
  }

  async function refresh() {
    setSaving(true);
    setError(null);
    try {
      const { data } = await httpClient.post<Envelope>(endpoints.mentorsMePayoutsRefresh);
      setProfile(data.data);
    } catch (err) {
      setError(normalizeApiError(err));
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return <div className="skeleton-line h-48 rounded-2xl" />;
  }

  return (
    <div className="space-y-6">
      {onBack ? (
        <button type="button" onClick={onBack} className="link-back">
          <span aria-hidden>←</span> Back
        </button>
      ) : null}
      <div>
        <h1
          className="text-3xl font-bold text-foreground"
          style={{ fontFamily: "var(--font-display)" }}
        >
          Payouts
        </h1>
        <p className="mt-2 text-muted-foreground">
          Add bank or UPI details so MentiMentor can settle your package and session
          earnings through Cashfree Easy Split. These details are never shown on your
          public profile.
        </p>
      </div>

      {error ? <div className="alert-error text-sm">{error}</div> : null}

      {profile ? (
        <div className="rounded-2xl border border-slate-200 bg-slate-50 px-5 py-4 text-sm">
          <p>
            Status: <strong>{profile.vendorStatus}</strong>
            {profile.settlementReady ? " · Settlement ready" : ""}
          </p>
          {profile.bankAccountMasked ? (
            <p className="mt-1">Account: {profile.bankAccountMasked}</p>
          ) : null}
          {profile.bankIfsc ? <p className="mt-1">IFSC: {profile.bankIfsc}</p> : null}
          {profile.upiVpaMasked ? <p className="mt-1">UPI: {profile.upiVpaMasked}</p> : null}
          {profile.failureReason ? (
            <p className="mt-2 text-amber-800">{profile.failureReason}</p>
          ) : null}
          <button
            type="button"
            className="btn-secondary mt-3"
            disabled={saving}
            onClick={() => void refresh()}
          >
            Refresh vendor status
          </button>
        </div>
      ) : null}

      <form onSubmit={handleSubmit} className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5">
        <label className="block text-sm">
          <span className="font-medium text-slate-800">Account holder name</span>
          <input
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
            value={accountHolderName}
            onChange={(e) => setAccountHolderName(e.target.value)}
            required
            minLength={3}
          />
        </label>
        <label className="block text-sm">
          <span className="font-medium text-slate-800">Bank account number</span>
          <input
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
            value={bankAccountNumber}
            onChange={(e) => setBankAccountNumber(e.target.value)}
            autoComplete="off"
            inputMode="numeric"
            placeholder={profile?.bankAccountMasked ? "Enter to update" : undefined}
          />
        </label>
        <label className="block text-sm">
          <span className="font-medium text-slate-800">IFSC</span>
          <input
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2 uppercase"
            value={bankIfsc}
            onChange={(e) => setBankIfsc(e.target.value.toUpperCase())}
            maxLength={11}
          />
        </label>
        <label className="block text-sm">
          <span className="font-medium text-slate-800">UPI VPA (optional)</span>
          <input
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2"
            value={upiVpa}
            onChange={(e) => setUpiVpa(e.target.value)}
            placeholder="name@upi"
          />
        </label>
        <label className="block text-sm">
          <span className="font-medium text-slate-800">PAN (for vendor KYC)</span>
          <input
            className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2 uppercase"
            value={pan}
            onChange={(e) => setPan(e.target.value.toUpperCase())}
            maxLength={10}
            autoComplete="off"
          />
        </label>
        <button type="submit" className="btn-primary" disabled={saving}>
          {saving ? "Saving…" : "Save & link Cashfree vendor"}
        </button>
      </form>
    </div>
  );
}
