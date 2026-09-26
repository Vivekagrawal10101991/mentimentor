import { useCallback, useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { AdminConfirmDialog } from "@/components/admin/AdminConfirmDialog";
import {
  AdminDetailGrid,
  AdminDetailPanel,
  AdminDetailSection,
} from "@/components/admin/AdminDetailPanel";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import { AdminTimeline } from "@/components/admin/AdminTimeline";
import { normalizeApiError } from "@/lib/apiError";
import {
  fetchAdminMentee,
  formatAdminDate,
  reactivateAdminMentee,
  suspendAdminMentee,
  type AdminMenteeDetail,
} from "@/features/admin";

export function AdminMenteeDetailPage() {
  const { id = "" } = useParams<{ id: string }>();
  const [data, setData] = useState<AdminMenteeDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [confirm, setConfirm] = useState<"suspend" | "reactivate" | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    const res = await fetchAdminMentee(id);
    setLoading(false);
    setUnavailable(res.unavailable);
    if (res.error) setError(res.error);
    setData(res.data);
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  async function onConfirm(reason?: string) {
    if (!id || !confirm) return;
    setBusy(true);
    try {
      if (confirm === "suspend") await suspendAdminMentee(id, reason);
      else await reactivateAdminMentee(id);
      setConfirm(null);
      await load();
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <p className="text-sm text-zinc-500">Loading mentee…</p>;

  if (unavailable || !data) {
    return (
      <AdminEmptyState
        title={unavailable ? "Mentee detail not available" : "Mentee not found"}
        description={
          unavailable
            ? "GET /admin/mentees/{id} is not live yet."
            : error || "This mentee could not be loaded."
        }
        action={
          <Link to="/admin/mentees" className="text-sm font-medium underline">
            Back to mentees
          </Link>
        }
      />
    );
  }

  const suspended =
    data.suspended === true ||
    String(data.status || "").toUpperCase() === "SUSPENDED";

  return (
    <>
      <AdminDetailPanel
        title={data.name || data.email || data.id}
        subtitle={`Mentee · ${data.id}`}
        actions={
          <>
            <Link
              to="/admin/mentees"
              className="rounded-md border border-zinc-200 bg-white px-3 py-1.5 text-sm font-medium text-zinc-700"
            >
              Back
            </Link>
            {suspended ? (
              <button
                type="button"
                onClick={() => setConfirm("reactivate")}
                className="rounded-md bg-emerald-700 px-3 py-1.5 text-sm font-medium text-white"
              >
                Reactivate
              </button>
            ) : (
              <button
                type="button"
                onClick={() => setConfirm("suspend")}
                className="rounded-md bg-rose-700 px-3 py-1.5 text-sm font-medium text-white"
              >
                Suspend
              </button>
            )}
          </>
        }
      >
        {error && (
          <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
            {error}
          </div>
        )}
        <AdminDetailSection title="Profile">
          <AdminDetailGrid
            items={[
              { label: "Email", value: data.email || "—" },
              { label: "Phone", value: data.phone || "—" },
              { label: "Status", value: <AdminStatusBadge status={data.status} /> },
              { label: "KYC", value: <AdminStatusBadge status={data.kycStatus} /> },
              { label: "Age", value: data.age != null ? String(data.age) : "—" },
              { label: "Guardian", value: data.guardianName || "—" },
              {
                label: "Guardian phone",
                value: data.guardianPhone || "—",
              },
              { label: "Created", value: formatAdminDate(data.createdAt) },
            ]}
          />
        </AdminDetailSection>
        <AdminDetailSection title="Learning preferences">
          <AdminDetailGrid
            items={[
              {
                label: "Preferred mode",
                value: data.preferredLearningMode || "—",
              },
              {
                label: "Preferred schedule",
                value: data.preferredSchedule || "—",
              },
            ]}
          />
          {data.interests && data.interests.length > 0 ? (
            <ul className="mt-3 space-y-1.5 text-sm text-zinc-700">
              {data.interests.map((interest, i) => (
                <li key={`${interest.categoryId}-${interest.subcategoryId}-${i}`}>
                  {[interest.categoryId, interest.subcategoryId]
                    .filter(Boolean)
                    .join(" · ") || "—"}
                  {interest.language ? (
                    <span className="text-zinc-500"> ({interest.language})</span>
                  ) : null}
                </li>
              ))}
            </ul>
          ) : (
            <p className="mt-3 text-sm text-zinc-500">No learning interests on file.</p>
          )}
        </AdminDetailSection>
        <AdminDetailSection title="Timeline">
          <AdminTimeline events={data.timeline} />
        </AdminDetailSection>
      </AdminDetailPanel>

      <AdminConfirmDialog
        open={confirm === "suspend"}
        title="Suspend mentee"
        message="This mentee will be blocked from creating new bookings."
        confirmLabel="Suspend"
        danger
        requireReason
        busy={busy}
        onClose={() => setConfirm(null)}
        onConfirm={(r) => void onConfirm(r)}
      />
      <AdminConfirmDialog
        open={confirm === "reactivate"}
        title="Reactivate mentee"
        message="Restore booking access for this mentee."
        confirmLabel="Reactivate"
        busy={busy}
        onClose={() => setConfirm(null)}
        onConfirm={() => void onConfirm()}
      />
    </>
  );
}
