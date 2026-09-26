import { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { normalizeApiError } from "@/lib/apiError";
import { getStoredRoles } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type {
  MentorKycQueueItem,
  PendingKycResponse,
} from "@/types";
import {
  AssessmentIntegrityAnalyticsPanel,
  MentorAssessmentIntegrityPanel,
} from "@/components/admin/AssessmentIntegrityPanels";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminConfirmDialog } from "@/components/admin/AdminConfirmDialog";

type Tab = "pending" | "approved" | "rejected" | "needs_info";

function AdminDocumentPreview({
  mentorId,
  kind,
  contentType,
  label,
}: {
  mentorId: string;
  kind: "pan" | "aadhaar";
  contentType: string | null;
  label: string;
}) {
  const [url, setUrl] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let objectUrl: string | null = null;
    let cancelled = false;

    async function load() {
      setLoading(true);
      setError(null);
      try {
        const { data } = await httpClient.get<Blob>(
          endpoints.adminKycMentorDocument(mentorId, kind),
          { responseType: "blob" }
        );
        if (cancelled) return;
        objectUrl = URL.createObjectURL(data);
        setUrl(objectUrl);
      } catch (e) {
        if (!cancelled) setError(normalizeApiError(e));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    void load();
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [mentorId, kind]);

  return (
    <div className="rounded-xl border border-zinc-200 bg-zinc-50 p-3">
      <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-zinc-500">
        {label}
      </p>
      {loading && <p className="text-sm text-zinc-500">Loading document…</p>}
      {error && <p className="text-sm text-rose-700">{error}</p>}
      {!loading && !error && url &&
        ((contentType || "").toLowerCase().includes("pdf") ? (
          <a
            href={url}
            target="_blank"
            rel="noreferrer"
            className="text-sm font-medium text-zinc-800 underline"
          >
            Open PDF
          </a>
        ) : (
          <img
            src={url}
            alt={label}
            className="max-h-64 w-full rounded-lg object-contain bg-white"
          />
        ))}
    </div>
  );
}

function formatAadhaar(value: string): string {
  const digits = value.replace(/\D/g, "");
  if (digits.length !== 12) return value;
  return `${digits.slice(0, 4)} ${digits.slice(4, 8)} ${digits.slice(8)}`;
}

function MentorReviewCard({
  row,
  busyId,
  onApprove,
  onReject,
  onRequestInfo,
}: {
  row: MentorKycQueueItem;
  busyId: string | null;
  onApprove: (id: string) => void;
  onReject: (id: string) => void;
  onRequestInfo: (id: string) => void;
}) {
  const panComplete = !!(row.panNumber && row.panNumber.length >= 10);
  const aadhaarComplete = !!(
    row.aadhaarNumber && row.aadhaarNumber.replace(/\D/g, "").length >= 12
  );
  const identityIncomplete = !panComplete || !aadhaarComplete;

  return (
    <li className="rounded-lg border border-zinc-200 bg-white p-4 shadow-sm">
      <div className="grid gap-2 text-sm text-zinc-700 sm:grid-cols-2">
        <p>
          <span className="font-medium text-zinc-900">Name:</span>{" "}
          {[row.firstName, row.lastName].filter(Boolean).join(" ") || "—"}
        </p>
        <p>
          <span className="font-medium text-zinc-900">Email:</span> {row.email || "—"}
        </p>
        <p className="sm:col-span-2">
          <span className="font-medium text-zinc-900">Phone:</span>{" "}
          {row.hasRealPhone
            ? [row.phoneCountryCode, row.phoneNational].filter(Boolean).join(" ")
            : row.email
              ? "Google sign-in — use email above (no phone on file)"
              : "—"}
        </p>
        <p>
          <span className="font-medium text-zinc-900">PAN:</span>{" "}
          <span className="font-mono tracking-wide">
            {panComplete ? row.panNumber : "—"}
          </span>
          {!panComplete && row.panLast4 && (
            <span className="ml-2 text-xs text-amber-700">
              only last 4 on file ({row.panLast4})
            </span>
          )}
        </p>
        <p>
          <span className="font-medium text-zinc-900">Aadhaar:</span>{" "}
          <span className="font-mono tracking-wide">
            {aadhaarComplete && row.aadhaarNumber
              ? formatAadhaar(row.aadhaarNumber)
              : "—"}
          </span>
          {!aadhaarComplete && row.aadhaarLast4 && (
            <span className="ml-2 text-xs text-amber-700">
              only last 4 on file ({row.aadhaarLast4})
            </span>
          )}
        </p>
        <p>
          <span className="font-medium text-zinc-900">Onboarding:</span>{" "}
          {row.onboardingStatus || "—"}
        </p>
        <p>
          <span className="font-medium text-zinc-900">Status:</span>{" "}
          {row.verificationStatus}
        </p>
      </div>

      {identityIncomplete && (
        <p className="mt-3 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-900">
          Full PAN/Aadhaar were not stored for this submission (only last 4 digits). Ask the
          mentor to re-enter full numbers, upload both documents, and submit again.
        </p>
      )}

      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        {row.hasPanDocument ? (
          <AdminDocumentPreview
            mentorId={row.mentorId}
            kind="pan"
            contentType={row.panDocumentContentType}
            label="PAN card"
          />
        ) : (
          <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800">
            PAN document not uploaded
          </p>
        )}
        {row.hasAadhaarDocument ? (
          <AdminDocumentPreview
            mentorId={row.mentorId}
            kind="aadhaar"
            contentType={row.aadhaarDocumentContentType}
            label="Aadhaar card"
          />
        ) : (
          <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-800">
            Aadhaar document not uploaded
          </p>
        )}
      </div>

      <MentorAssessmentIntegrityPanel mentorId={row.mentorId} />

      <div className="mt-4 flex flex-wrap gap-2">
        <button
          type="button"
          disabled={busyId !== null}
          onClick={() => onApprove(row.mentorId)}
          className="rounded-md bg-emerald-700 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-50"
        >
          {busyId === `m-${row.mentorId}` ? "…" : "Approve"}
        </button>
        <button
          type="button"
          disabled={busyId !== null}
          onClick={() => onReject(row.mentorId)}
          className="rounded-md border border-rose-300 bg-white px-3 py-1.5 text-sm font-medium text-rose-800 disabled:opacity-50"
        >
          {busyId === `n-${row.mentorId}` ? "…" : "Reject"}
        </button>
        <button
          type="button"
          disabled={busyId !== null}
          onClick={() => onRequestInfo(row.mentorId)}
          className="rounded-md border border-zinc-300 bg-white px-3 py-1.5 text-sm font-medium text-zinc-800 disabled:opacity-50"
        >
          Request more info
        </button>
      </div>
    </li>
  );
}

const TABS: { id: Tab; label: string }[] = [
  { id: "pending", label: "Pending" },
  { id: "approved", label: "Approved" },
  { id: "rejected", label: "Rejected" },
  { id: "needs_info", label: "Needs info" },
];

export function AdminVerificationPage() {
  const [tab, setTab] = useState<Tab>("pending");
  const [data, setData] = useState<PendingKycResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [rejectTarget, setRejectTarget] = useState<{
    kind: "mentor" | "parent" | "user";
    id: string;
  } | null>(null);
  const [infoTarget, setInfoTarget] = useState<string | null>(null);
  const [infoNote, setInfoNote] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const res = await httpClient.get<PendingKycResponse>(endpoints.adminKycPending);
      setData({
        ...res.data,
        mentorSubmissions: res.data.mentorSubmissions ?? [],
        parentGuardianSubmissions: res.data.parentGuardianSubmissions ?? [],
        adultSelfSubmissions: res.data.adultSelfSubmissions ?? [],
      });
    } catch (e) {
      setErrorMessage(normalizeApiError(e));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function approveParent(id: string) {
    setBusyId(`p-${id}`);
    setErrorMessage(null);
    try {
      await httpClient.post(endpoints.adminKycApproveParent(id));
      await load();
    } catch (e) {
      setErrorMessage(normalizeApiError(e));
    } finally {
      setBusyId(null);
    }
  }

  async function rejectParent(id: string, reason?: string) {
    setBusyId(`r-${id}`);
    setErrorMessage(null);
    try {
      await httpClient.post(endpoints.adminKycRejectParent(id), { reason });
      setRejectTarget(null);
      await load();
    } catch (e) {
      setErrorMessage(normalizeApiError(e));
    } finally {
      setBusyId(null);
    }
  }

  async function approveUser(userId: string) {
    setBusyId(`u-${userId}`);
    setErrorMessage(null);
    try {
      await httpClient.post(endpoints.adminKycApproveUserSelf(userId));
      await load();
    } catch (e) {
      setErrorMessage(normalizeApiError(e));
    } finally {
      setBusyId(null);
    }
  }

  async function rejectUser(userId: string, reason?: string) {
    setBusyId(`v-${userId}`);
    setErrorMessage(null);
    try {
      await httpClient.post(endpoints.adminKycRejectUserSelf(userId), { reason });
      setRejectTarget(null);
      await load();
    } catch (e) {
      setErrorMessage(normalizeApiError(e));
    } finally {
      setBusyId(null);
    }
  }

  async function approveMentor(mentorId: string) {
    setBusyId(`m-${mentorId}`);
    setErrorMessage(null);
    try {
      await httpClient.post(endpoints.adminKycApproveMentor(mentorId));
      await load();
    } catch (e) {
      setErrorMessage(normalizeApiError(e));
    } finally {
      setBusyId(null);
    }
  }

  async function rejectMentor(mentorId: string, reason?: string) {
    setBusyId(`n-${mentorId}`);
    setErrorMessage(null);
    try {
      await httpClient.post(endpoints.adminKycRejectMentor(mentorId), { reason });
      setRejectTarget(null);
      await load();
    } catch (e) {
      setErrorMessage(normalizeApiError(e));
    } finally {
      setBusyId(null);
    }
  }

  const mentors = useMemo(() => data?.mentorSubmissions ?? [], [data]);
  const showPendingQueues = tab === "pending";

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-zinc-900">Verification</h1>
          <p className="text-sm text-zinc-500">
            Review mentor identity documents and learner KYC submissions.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link
            to="/admin/assessments"
            className="rounded-md border border-zinc-200 bg-white px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-50"
          >
            Assessment integrity
          </Link>
          <button
            type="button"
            onClick={() => void load()}
            className="rounded-md border border-zinc-200 bg-white px-3 py-1.5 text-sm font-medium text-zinc-700"
          >
            Refresh
          </button>
        </div>
      </div>

      <div className="flex flex-wrap gap-1 border-b border-zinc-200">
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setTab(t.id)}
            className={`border-b-2 px-3 py-2 text-sm font-medium transition ${
              tab === t.id
                ? "border-zinc-900 text-zinc-900"
                : "border-transparent text-zinc-500 hover:text-zinc-800"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {errorMessage && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {errorMessage}
        </div>
      )}

      {loading && <p className="text-sm text-zinc-500">Loading queue…</p>}

      {!loading && tab !== "pending" && (
        <AdminEmptyState
          title={`${TABS.find((t) => t.id === tab)?.label} queue not wired yet`}
          description="Pending items use GET /admin/kyc/pending. Approved / Rejected / Needs info tabs will use GET /admin/verification (or filtered KYC endpoints) when available."
        />
      )}

      {!loading && showPendingQueues && data && (
        <div className="space-y-8">
          <section>
            <h2 className="mb-3 text-sm font-semibold text-zinc-900">
              Mentors (PAN / Aadhaar)
            </h2>
            {mentors.length === 0 ? (
              <p className="text-sm text-zinc-500">No pending mentor verifications.</p>
            ) : (
              <ul className="space-y-3">
                {mentors.map((row) => (
                  <MentorReviewCard
                    key={row.mentorId}
                    row={row}
                    busyId={busyId}
                    onApprove={(id) => void approveMentor(id)}
                    onReject={(id) => setRejectTarget({ kind: "mentor", id })}
                    onRequestInfo={(id) => {
                      setInfoTarget(id);
                      setInfoNote("");
                    }}
                  />
                ))}
              </ul>
            )}
          </section>

          <AssessmentIntegrityAnalyticsPanel />

          <section>
            <h2 className="mb-3 text-sm font-semibold text-zinc-900">
              Parent / guardian (minors)
            </h2>
            {data.parentGuardianSubmissions.length === 0 ? (
              <p className="text-sm text-zinc-500">No pending items.</p>
            ) : (
              <ul className="space-y-3">
                {data.parentGuardianSubmissions.map((row) => (
                  <li
                    key={row.id}
                    className="rounded-lg border border-zinc-200 bg-white p-4 shadow-sm"
                  >
                    <div className="grid gap-2 text-sm text-zinc-700 sm:grid-cols-2">
                      <p>
                        <span className="font-medium text-zinc-900">Learner age:</span>{" "}
                        {row.userAge ?? "—"}
                      </p>
                      <p>
                        <span className="font-medium text-zinc-900">Learner phone:</span>{" "}
                        {row.userPhoneCountryCode} {row.userPhoneNational}
                      </p>
                      <p>
                        <span className="font-medium text-zinc-900">Guardian:</span>{" "}
                        {row.parentName}
                      </p>
                      <p>
                        <span className="font-medium text-zinc-900">Guardian phone:</span>{" "}
                        {row.parentPhone}
                      </p>
                      <p className="sm:col-span-2">
                        <span className="font-medium text-zinc-900">Aadhaar (masked):</span>{" "}
                        {row.parentAadharMasked || "—"}
                      </p>
                    </div>
                    <div className="mt-4 flex flex-wrap gap-2">
                      <button
                        type="button"
                        disabled={busyId !== null}
                        onClick={() => void approveParent(row.id)}
                        className="rounded-md bg-emerald-700 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-50"
                      >
                        {busyId === `p-${row.id}` ? "…" : "Approve"}
                      </button>
                      <button
                        type="button"
                        disabled={busyId !== null}
                        onClick={() => setRejectTarget({ kind: "parent", id: row.id })}
                        className="rounded-md border border-rose-300 bg-white px-3 py-1.5 text-sm font-medium text-rose-800 disabled:opacity-50"
                      >
                        Reject
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section>
            <h2 className="mb-3 text-sm font-semibold text-zinc-900">Adults (self-serve)</h2>
            {data.adultSelfSubmissions.length === 0 ? (
              <p className="text-sm text-zinc-500">No pending items.</p>
            ) : (
              <ul className="space-y-3">
                {data.adultSelfSubmissions.map((row) => (
                  <li
                    key={row.userId}
                    className="rounded-lg border border-zinc-200 bg-white p-4 shadow-sm"
                  >
                    <div className="grid gap-2 text-sm text-zinc-700 sm:grid-cols-2">
                      <p>
                        <span className="font-medium text-zinc-900">Name:</span>{" "}
                        {row.firstName} {row.lastName}
                      </p>
                      <p>
                        <span className="font-medium text-zinc-900">Age:</span>{" "}
                        {row.age ?? "—"}
                      </p>
                      <p>
                        <span className="font-medium text-zinc-900">Phone:</span>{" "}
                        {row.phoneCountryCode} {row.phoneNational}
                      </p>
                      <p>
                        <span className="font-medium text-zinc-900">User id:</span>{" "}
                        <code className="text-xs">{row.userId}</code>
                      </p>
                      <p className="sm:col-span-2">
                        <span className="font-medium text-zinc-900">Aadhaar (masked):</span>{" "}
                        {row.aadharMasked || "—"}
                      </p>
                    </div>
                    <div className="mt-4 flex flex-wrap gap-2">
                      <button
                        type="button"
                        disabled={busyId !== null}
                        onClick={() => void approveUser(row.userId)}
                        className="rounded-md bg-emerald-700 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-50"
                      >
                        {busyId === `u-${row.userId}` ? "…" : "Approve"}
                      </button>
                      <button
                        type="button"
                        disabled={busyId !== null}
                        onClick={() =>
                          setRejectTarget({ kind: "user", id: row.userId })
                        }
                        className="rounded-md border border-rose-300 bg-white px-3 py-1.5 text-sm font-medium text-rose-800 disabled:opacity-50"
                      >
                        Reject
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>

          {getStoredRoles().includes("super_admin") && (
            <p className="text-sm text-zinc-500">
              Staff account management moved to{" "}
              <Link to="/admin/settings" className="font-medium underline">
                Settings
              </Link>
              .
            </p>
          )}
        </div>
      )}

      <AdminConfirmDialog
        open={!!rejectTarget}
        title="Reject verification"
        message="Provide a reason. The applicant may be notified depending on product settings."
        confirmLabel="Reject"
        danger
        requireReason
        busy={busyId !== null}
        onClose={() => setRejectTarget(null)}
        onConfirm={(reason) => {
          if (!rejectTarget) return;
          if (rejectTarget.kind === "mentor") void rejectMentor(rejectTarget.id, reason);
          if (rejectTarget.kind === "parent") void rejectParent(rejectTarget.id, reason);
          if (rejectTarget.kind === "user") void rejectUser(rejectTarget.id, reason);
        }}
      />

      {infoTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
          <button
            type="button"
            className="absolute inset-0 bg-black/40"
            aria-label="Dismiss"
            onClick={() => setInfoTarget(null)}
          />
          <div className="relative z-10 w-full max-w-md rounded-lg border border-zinc-200 bg-white p-5 shadow-xl">
            <h2 className="text-base font-semibold text-zinc-900">Request more info</h2>
            <p className="mt-2 text-sm text-zinc-600">
              Note what the mentor should update (documents, PAN/Aadhaar, etc.). This is
              recorded locally until a dedicated API exists.
            </p>
            <textarea
              value={infoNote}
              onChange={(e) => setInfoNote(e.target.value)}
              rows={3}
              className="mt-3 w-full rounded-md border border-zinc-200 px-3 py-2 text-sm"
              placeholder="What is needed?"
            />
            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setInfoTarget(null)}
                className="rounded-md border border-zinc-200 px-3 py-1.5 text-sm"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={!infoNote.trim()}
                onClick={() => {
                  // No dedicated API yet — acknowledge and close.
                  setInfoTarget(null);
                  setErrorMessage(
                    `Info request noted for mentor ${infoTarget}: “${infoNote.trim()}”. Wire to backend when available.`
                  );
                }}
                className="rounded-md bg-zinc-900 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-50"
              >
                Save note
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
