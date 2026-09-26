import { useCallback, useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import {
  AdminDetailGrid,
  AdminDetailPanel,
  AdminDetailSection,
} from "@/components/admin/AdminDetailPanel";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminStatusBadge } from "@/components/admin/AdminStatusBadge";
import { AdminTimeline } from "@/components/admin/AdminTimeline";
import {
  fetchAdminBooking,
  formatAdminDate,
  formatAdminMoney,
  type AdminBookingDetail,
} from "@/features/admin";

export function AdminBookingDetailPage() {
  const { id = "" } = useParams<{ id: string }>();
  const [data, setData] = useState<AdminBookingDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [unavailable, setUnavailable] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    const res = await fetchAdminBooking(id);
    setLoading(false);
    setUnavailable(res.unavailable);
    if (res.error) setError(res.error);
    setData(res.data);
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  if (loading) return <p className="text-sm text-zinc-500">Loading booking…</p>;

  if (unavailable || !data) {
    return (
      <AdminEmptyState
        title={unavailable ? "Booking detail not available" : "Booking not found"}
        description={
          unavailable
            ? "GET /admin/bookings/{id} is not live yet."
            : error || "This booking could not be loaded."
        }
        action={
          <Link to="/admin/bookings" className="text-sm font-medium underline">
            Back to bookings
          </Link>
        }
      />
    );
  }

  return (
    <AdminDetailPanel
      title={`Booking ${data.id}`}
      subtitle={data.mode || "Session"}
      actions={
        <Link
          to="/admin/bookings"
          className="rounded-md border border-zinc-200 bg-white px-3 py-1.5 text-sm font-medium text-zinc-700"
        >
          Back
        </Link>
      }
    >
      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          {error}
        </div>
      )}
      <AdminDetailSection title="Summary">
        <AdminDetailGrid
          items={[
            {
              label: "Mentor",
              value: data.mentorId ? (
                <Link to={`/admin/mentors/${data.mentorId}`} className="underline">
                  {data.mentorName || data.mentorId}
                </Link>
              ) : (
                data.mentorName || "—"
              ),
            },
            {
              label: "Mentee",
              value: data.menteeId ? (
                <Link to={`/admin/mentees/${data.menteeId}`} className="underline">
                  {data.menteeName || data.menteeId}
                </Link>
              ) : (
                data.menteeName || "—"
              ),
            },
            { label: "Status", value: <AdminStatusBadge status={data.status} /> },
            {
              label: "Payment",
              value: <AdminStatusBadge status={data.paymentStatus} />,
            },
            { label: "Scheduled", value: formatAdminDate(data.scheduledAt) },
            { label: "Amount", value: formatAdminMoney(data.amount) ?? "—" },
            { label: "Created", value: formatAdminDate(data.createdAt) },
          ]}
        />
        {data.notes && (
          <p className="mt-3 text-sm text-zinc-700 whitespace-pre-wrap">{data.notes}</p>
        )}
      </AdminDetailSection>
      <AdminDetailSection title="Timeline">
        <AdminTimeline events={data.timeline} />
      </AdminDetailSection>
    </AdminDetailPanel>
  );
}
