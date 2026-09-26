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
import { MentorAssessmentIntegrityPanel } from "@/components/admin/AssessmentIntegrityPanels";
import { normalizeApiError } from "@/lib/apiError";
import {
  fetchAdminMentor,
  formatAdminDate,
  formatAdminMoney,
  reactivateAdminMentor,
  suspendAdminMentor,
  type AdminMentorDetail,
} from "@/features/admin";

export function AdminMentorDetailPage() {
  const { id = "" } = useParams<{ id: string }>();
  const [data, setData] = useState<AdminMentorDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [confirm, setConfirm] = useState<"suspend" | "reactivate" | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    const res = await fetchAdminMentor(id);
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
      if (confirm === "suspend") {
        await suspendAdminMentor(id, reason);
      } else {
        await reactivateAdminMentor(id);
      }
      setConfirm(null);
      await load();
    } catch (e) {
      setError(normalizeApiError(e));
    } finally {
      setBusy(false);
    }
  }

  if (loading) {
    return <p className="text-sm text-zinc-500">Loading mentor…</p>;
  }

  if (unavailable || !data) {
    return (
      <AdminEmptyState
        title={
          unavailable
            ? "Mentor detail not available"
            : error === "Mentor not found"
              ? "Mentor not found"
              : "Could not load mentor"
        }
        description={
          unavailable
            ? "GET /admin/mentors/{id} is not live yet."
            : error || "This mentor could not be loaded. Open Mentors and pick a row from the current list."
        }
        action={
          <Link to="/admin/mentors" className="text-sm font-medium text-zinc-800 underline">
            Back to mentors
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
        subtitle={`Mentor · ${data.id}`}
        actions={
          <>
            <Link
              to="/admin/mentors"
              className="rounded-md border border-zinc-200 bg-white px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-50"
            >
              Back
            </Link>
            {suspended ? (
              <button
                type="button"
                onClick={() => setConfirm("reactivate")}
                className="rounded-md bg-emerald-700 px-3 py-1.5 text-sm font-medium text-white hover:bg-emerald-800"
              >
                Reactivate
              </button>
            ) : (
              <button
                type="button"
                onClick={() => setConfirm("suspend")}
                className="rounded-md bg-rose-700 px-3 py-1.5 text-sm font-medium text-white hover:bg-rose-800"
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
              {
                label: "Verification",
                value: <AdminStatusBadge status={data.verificationStatus} />,
              },
              {
                label: "Onboarding",
                value: <AdminStatusBadge status={data.onboardingStatus} />,
              },
              { label: "City", value: data.city || "—" },
              { label: "Gender", value: data.gender || "—" },
              {
                label: "Hourly rate",
                value: formatAdminMoney(data.hourlyRate) ?? "—",
              },
              {
                label: "Sessions completed",
                value:
                  data.sessionsCompleted != null
                    ? String(data.sessionsCompleted)
                    : "—",
              },
              { label: "Created", value: formatAdminDate(data.createdAt) },
            ]}
          />
          {data.bio && (
            <p className="mt-3 text-sm text-zinc-700 whitespace-pre-wrap">{data.bio}</p>
          )}
        </AdminDetailSection>

        <AdminDetailSection title="Teaching preferences">
          <AdminDetailGrid
            items={[
              {
                label: "Teaching mode",
                value: data.teachingMode || "—",
              },
              {
                label: "Modalities",
                value:
                  data.modalities && data.modalities.length > 0
                    ? data.modalities.join(", ")
                    : "—",
              },
              {
                label: "Teaching experience",
                value:
                  data.teachingExperienceYears != null
                    ? `${data.teachingExperienceYears} year${data.teachingExperienceYears === 1 ? "" : "s"}`
                    : "—",
              },
            ]}
          />
          {data.expertise && data.expertise.length > 0 ? (
            <ul className="mt-3 space-y-1.5 text-sm text-zinc-700">
              {data.expertise.map((item, i) => (
                <li key={`${item.category}-${item.subcategory}-${i}`}>
                  {[item.category, item.subcategory].filter(Boolean).join(" · ") ||
                    "—"}
                </li>
              ))}
            </ul>
          ) : data.categories && data.categories.length > 0 ? (
            <p className="mt-3 text-sm text-zinc-600">
              Categories: {data.categories.join(", ")}
            </p>
          ) : (
            <p className="mt-3 text-sm text-zinc-500">No teaching subjects on file.</p>
          )}
        </AdminDetailSection>

        <AdminDetailSection title="Assessment integrity">
          <MentorAssessmentIntegrityPanel mentorId={data.id} />
        </AdminDetailSection>

        <AdminDetailSection title="Timeline">
          <AdminTimeline events={data.timeline} />
        </AdminDetailSection>
      </AdminDetailPanel>

      <AdminConfirmDialog
        open={confirm === "suspend"}
        title="Suspend mentor"
        message="This mentor will be blocked from accepting new sessions. Provide a reason for the audit log."
        confirmLabel="Suspend"
        danger
        requireReason
        busy={busy}
        onClose={() => setConfirm(null)}
        onConfirm={(reason) => void onConfirm(reason)}
      />
      <AdminConfirmDialog
        open={confirm === "reactivate"}
        title="Reactivate mentor"
        message="Restore this mentor's ability to appear in search and accept bookings."
        confirmLabel="Reactivate"
        busy={busy}
        onClose={() => setConfirm(null)}
        onConfirm={() => void onConfirm()}
      />
    </>
  );
}
