import { useEffect, useMemo, useState } from "react";
import { Link, useLocation, useNavigate, useParams, useSearchParams } from "react-router-dom";
import {
  Award,
  Calendar,
  IndianRupee,
  MapPin,
  MessageCircle,
  Star,
  Video,
} from "lucide-react";
import { LearningPackagePicker } from "@/components/learning/LearningPackagePicker";
import { normalizeApiError } from "@/lib/apiError";
import {
  expertiseLine,
  formatCheapestActivePackage,
  formatInrPaise,
  formatLocation,
  initialsFromName,
} from "@/lib/mentorDisplay";
import { formatExpiryDate, formatInrRupees } from "@/lib/money";
import { navigateBack } from "@/lib/navigateBack";
import { getStoredUserId } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type {
  Booking,
  BookingEnvelope,
  BookingType,
  CreateBookingRequest,
  LearningPackageType,
  MentorDetailData,
  MentorDetailResponse,
  PublicLearningPackage,
  PurchasedLearningPackage,
  SessionMode,
} from "@/types";

const UUID_RE =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function defaultPackageId(mentor: MentorDetailData): string | null {
  const active = mentor.pricingPackages.filter((p) => p.isActive);
  if (active.length === 0) return null;
  const cheapest = active.reduce((a, b) =>
    a.priceAmount <= b.priceAmount ? a : b
  );
  return cheapest.packageId;
}

function defaultSessionMode(mentor: MentorDetailData): SessionMode {
  return mentor.modalities[0] ?? "video";
}

function statusClass(status: string) {
  const s = status.toLowerCase();
  if (s.includes("confirm") || s.includes("complete")) {
    return "bg-emerald-100 text-emerald-700";
  }
  if (s.includes("pending")) {
    return "bg-amber-100 text-amber-700";
  }
  return "bg-slate-100 text-slate-700";
}

export function BookingPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { mentorId } = useParams<{ mentorId: string }>();
  const [searchParams] = useSearchParams();
  const validId = mentorId && UUID_RE.test(mentorId);

  function goBack() {
    navigateBack(navigate, { fallback: "/", locationKey: location.key });
  }

  const [mentor, setMentor] = useState<MentorDetailData | null>(null);
  const [mentorLoading, setMentorLoading] = useState(true);
  const [mentorError, setMentorError] = useState<string | null>(null);

  const menteeId = getStoredUserId();

  const [scheduleLocal, setScheduleLocal] = useState("");
  const [bookingLoading, setBookingLoading] = useState(false);
  const [bookingError, setBookingError] = useState<string | null>(null);
  const [bookingResult, setBookingResult] = useState<Booking | null>(null);

  const [packageId, setPackageId] = useState<string>("");
  const [sessionMode, setSessionMode] = useState<SessionMode>("video");

  const [learningPackages, setLearningPackages] = useState<PublicLearningPackage[]>([]);
  const [selectedLearningType, setSelectedLearningType] = useState<LearningPackageType | null>(
    null
  );
  const [activePurchases, setActivePurchases] = useState<PurchasedLearningPackage[]>([]);
  const [usePackageId, setUsePackageId] = useState<string | null>(null);
  const [purchaseLoading, setPurchaseLoading] = useState(false);

  const [minScheduleLocal, setMinScheduleLocal] = useState("");
  useEffect(() => {
    const pad = (n: number) => String(n).padStart(2, "0");
    const now = new Date();
    setMinScheduleLocal(
      `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`
    );
  }, []);

  useEffect(() => {
    if (!validId || !mentorId) {
      setMentorLoading(false);
      setMentorError("Invalid mentor link.");
      return;
    }

    let cancelled = false;
    setMentorLoading(true);
    setMentorError(null);

    Promise.all([
      httpClient.get<MentorDetailResponse>(endpoints.mentorById(mentorId)),
      httpClient
        .get<{ data: PublicLearningPackage[] }>(endpoints.mentorLearningPackages(mentorId))
        .catch(() => ({ data: { data: [] as PublicLearningPackage[] } })),
      menteeId
        ? httpClient
            .get<{ data: PurchasedLearningPackage[] }>(endpoints.learningPackagesMy)
            .catch(() => ({ data: { data: [] as PurchasedLearningPackage[] } }))
        : Promise.resolve({ data: { data: [] as PurchasedLearningPackage[] } }),
    ])
      .then(([mentorRes, pkgRes, myPkgRes]) => {
        if (cancelled) return;
        const detail = mentorRes.data.data;
        setMentor(detail);
        const pid = defaultPackageId(detail);
        if (pid) setPackageId(pid);
        setSessionMode(defaultSessionMode(detail));

        const embedded = detail.learningPackages ?? [];
        const pkgs =
          embedded.length > 0
            ? embedded
            : (pkgRes.data?.data ?? []);
        setLearningPackages(pkgs);
        const preselect = searchParams.get("packageType")?.toUpperCase() as
          | LearningPackageType
          | undefined;
        if (preselect && pkgs.some((p) => p.packageType === preselect)) {
          setSelectedLearningType(preselect);
        } else if (pkgs.length > 0) {
          setSelectedLearningType(pkgs[0].packageType);
        }

        const mine = (myPkgRes.data.data ?? []).filter(
          (p) =>
            p.mentorId === mentorId &&
            p.status === "ACTIVE" &&
            p.remainingClassCount > 0
        );
        setActivePurchases(mine);
        if (mine.length > 0) {
          setUsePackageId(mine[0].id);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setMentor(null);
          setMentorError(normalizeApiError(err));
        }
      })
      .finally(() => {
        if (!cancelled) setMentorLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [mentorId, validId, menteeId, searchParams]);

  const activePackages = useMemo(() => {
    if (!mentor) return [];
    return mentor.pricingPackages.filter((p) => p.isActive);
  }, [mentor]);

  const selectedLearningPackage = useMemo(
    () => learningPackages.find((p) => p.packageType === selectedLearningType) ?? null,
    [learningPackages, selectedLearningType]
  );

  const activePurchase = useMemo(
    () => activePurchases.find((p) => p.id === usePackageId) ?? activePurchases[0] ?? null,
    [activePurchases, usePackageId]
  );

  function toInstantIso(localDatetime: string): string | null {
    if (!localDatetime.trim()) return null;
    const d = new Date(localDatetime);
    if (Number.isNaN(d.getTime())) return null;
    return d.toISOString();
  }

  async function submitBooking(
    bookingType: BookingType,
    opts?: { redeemPackageId?: string }
  ) {
    if (!mentorId || !menteeId || !mentor || bookingLoading) return;

    const redeemId = opts?.redeemPackageId;
    if (!redeemId && !packageId) return;

    let scheduledStartTime: string | undefined;
    if (bookingType === "scheduled") {
      const iso = toInstantIso(scheduleLocal);
      if (!iso) {
        setBookingError("Choose a valid date and time in the future.");
        return;
      }
      if (new Date(iso) <= new Date()) {
        setBookingError("Scheduled time must be in the future.");
        return;
      }
      scheduledStartTime = iso;
    }

    setBookingError(null);
    setBookingResult(null);
    setBookingLoading(true);

    const payload: CreateBookingRequest = {
      mentorId,
      bookingType,
      sessionMode,
      ...(redeemId
        ? { purchasedLearningPackageId: redeemId }
        : { packageId }),
      ...(bookingType === "scheduled" && scheduledStartTime
        ? { scheduledStartTime }
        : {}),
    };

    try {
      const { data } = await httpClient.post<BookingEnvelope>(
        endpoints.bookings,
        payload,
        { headers: { "Idempotency-Key": crypto.randomUUID() } }
      );
      setBookingResult(data.data);
      if (redeemId) {
        setActivePurchases((prev) =>
          prev
            .map((p) =>
              p.id === redeemId
                ? {
                    ...p,
                    remainingClassCount: Math.max(0, p.remainingClassCount - 1),
                    completedClassCount: p.completedClassCount + 1,
                    status:
                      p.remainingClassCount <= 1 ? "EXHAUSTED" : p.status,
                  }
                : p
            )
            .filter((p) => p.remainingClassCount > 0 && p.status === "ACTIVE")
        );
      }
    } catch (err) {
      setBookingError(normalizeApiError(err));
    } finally {
      setBookingLoading(false);
    }
  }

  async function purchaseSelectedPackage() {
    if (!mentorId || !menteeId || !selectedLearningPackage || purchaseLoading) return;
    setPurchaseLoading(true);
    setBookingError(null);
    try {
      const { data } = await httpClient.post<{
        data: {
          purchaseId: string;
          paymentId: string;
          learnerPaidAmount: number;
          displayName: string;
          classCount: number;
          savingsAmount: number;
          validityDays: number;
        };
      }>(
        endpoints.learningPackagesPurchase,
        {
          mentorId,
          packageType: selectedLearningPackage.packageType,
        },
        { headers: { "Idempotency-Key": crypto.randomUUID() } }
      );
      const order = data.data;
      const perClass =
        order.classCount > 0
          ? Math.round(order.learnerPaidAmount / order.classCount)
          : selectedLearningPackage.learnerPricePerClass;
      const params = new URLSearchParams({
        paymentId: order.paymentId,
        amount: String(order.learnerPaidAmount),
        mentorId,
        name: order.displayName || selectedLearningPackage.displayName,
        classes: String(order.classCount || selectedLearningPackage.classCount),
        perClass: String(perClass),
        savings: String(order.savingsAmount ?? selectedLearningPackage.savingsAmount ?? 0),
        validity: String(order.validityDays || selectedLearningPackage.validityDays),
      });
      navigate(`/learning-packages/${order.purchaseId}/payment?${params.toString()}`);
    } catch (err) {
      setBookingError(normalizeApiError(err));
    } finally {
      setPurchaseLoading(false);
    }
  }

  if (!validId) {
    return (
      <div className="mx-auto max-w-lg px-4 py-6">
        <div className="alert-error">
          <p className="font-semibold text-rose-900">Invalid mentor</p>
          <button type="button" onClick={goBack} className="link-subtle mt-3 inline-block text-sm">
            Go back
          </button>
        </div>
      </div>
    );
  }

  if (mentorLoading) {
    return (
      <div className="mx-auto max-w-4xl px-4 py-6">
        <div className="skeleton-line h-64 rounded-3xl" />
      </div>
    );
  }

  if (mentorError || !mentor) {
    return (
      <div className="mx-auto max-w-lg px-4 py-6">
        <div className="alert-error">
          <p className="font-semibold text-rose-900">{mentorError || "Mentor not found"}</p>
          <button type="button" onClick={goBack} className="link-subtle mt-3 inline-block text-sm">
            Go back
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-4 py-6">
      <button type="button" onClick={goBack} className="link-back inline-flex items-center gap-1 text-sm">
        <span aria-hidden>←</span> Back
      </button>

      <section className="card-surface overflow-hidden p-6">
        <div className="flex flex-wrap items-start gap-4">
          <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-primary/10 text-lg font-bold text-primary">
            {initialsFromName(mentor.fullName)}
          </div>
          <div className="min-w-0 flex-1">
            <h1 className="text-2xl font-bold text-slate-900">{mentor.fullName}</h1>
            <p className="mt-1 text-sm text-slate-600">{mentor.headline}</p>
            <div className="mt-3 flex flex-wrap gap-3 text-sm text-slate-600">
              <span className="inline-flex items-center gap-1">
                <Star className="h-4 w-4 text-amber-500" /> {mentor.rating}
              </span>
              <span className="inline-flex items-center gap-1">
                <Award className="h-4 w-4" /> {mentor.totalSessions} sessions
              </span>
              <span className="inline-flex items-center gap-1">
                <MapPin className="h-4 w-4" /> {formatLocation(mentor.location)}
              </span>
              <span className="inline-flex items-center gap-1">
                <IndianRupee className="h-4 w-4" />
                {formatCheapestActivePackage(mentor.pricingPackages)}
              </span>
            </div>
            <p className="mt-2 text-sm text-slate-500">
              {mentor.expertise[0] ? expertiseLine(mentor.expertise[0]) : null}
            </p>
          </div>
        </div>
      </section>

      {activePurchase ? (
        <section className="rounded-2xl border border-emerald-200 bg-emerald-50/80 px-5 py-5 space-y-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wide text-emerald-800">
              Use my package
            </p>
            <h2 className="mt-1 text-lg font-semibold text-emerald-950">
              {activePurchase.displayName} Package
            </h2>
            <p className="text-sm text-emerald-900/80">
              {activePurchase.remainingClassCount} classes remaining · Expires on{" "}
              {formatExpiryDate(activePurchase.expiresAt)}
            </p>
          </div>
          {activePurchases.length > 1 ? (
            <select
              className="select-modern"
              value={usePackageId ?? ""}
              onChange={(e) => setUsePackageId(e.target.value)}
            >
              {activePurchases.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.displayName} · {p.remainingClassCount} left
                </option>
              ))}
            </select>
          ) : null}
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              className="btn-primary"
              disabled={bookingLoading || !menteeId}
              onClick={() =>
                submitBooking("instant", { redeemPackageId: activePurchase.id })
              }
            >
              <Video className="h-4 w-4" /> Schedule session now
            </button>
          </div>
        </section>
      ) : null}

      {learningPackages.length > 0 ? (
        <section className="card-surface space-y-4 p-6">
          <LearningPackagePicker
            packages={learningPackages}
            selectedType={selectedLearningType}
            onSelect={(pkg) => setSelectedLearningType(pkg.packageType)}
          />
          {selectedLearningPackage ? (
            <div className="rounded-xl border border-slate-100 bg-slate-50 px-4 py-3 text-sm text-slate-700">
              <p>
                <strong>{selectedLearningPackage.displayName}</strong> —{" "}
                {formatInrRupees(selectedLearningPackage.learnerPaidAmount)} for{" "}
                {selectedLearningPackage.classCount}{" "}
                {selectedLearningPackage.classCount === 1 ? "class" : "classes"}
                {selectedLearningPackage.savingsAmount > 0
                  ? ` · save ${formatInrRupees(selectedLearningPackage.savingsAmount)}`
                  : ""}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Valid {selectedLearningPackage.validityDays} days after purchase. Amount is
                calculated by the server.
              </p>
              <button
                type="button"
                className="btn-primary mt-3"
                disabled={purchaseLoading || !menteeId}
                onClick={() => void purchaseSelectedPackage()}
              >
                {purchaseLoading ? "Creating order…" : "Continue to payment"}
              </button>
            </div>
          ) : null}
        </section>
      ) : null}

      <section className="card-surface space-y-4 p-6">
        <div>
          <h2 className="text-lg font-semibold text-slate-900">Single session booking</h2>
          <p className="text-sm text-slate-600">
            Book one class without a package. Session billing still uses the existing flow.
          </p>
        </div>

        <label className="block text-sm font-medium text-slate-700">
          Session package
          <select
            className="select-modern mt-1"
            value={packageId}
            onChange={(e) => setPackageId(e.target.value)}
          >
            {activePackages.map((p) => (
              <option key={p.packageId} value={p.packageId}>
                {p.durationMinutes} min · {formatInrPaise(p.priceAmount)}
              </option>
            ))}
          </select>
        </label>

        <label className="block text-sm font-medium text-slate-700">
          Mode
          <select
            className="select-modern mt-1"
            value={sessionMode}
            onChange={(e) => setSessionMode(e.target.value as SessionMode)}
          >
            {(mentor.modalities.length ? mentor.modalities : ["video"]).map((m) => (
              <option key={m} value={m}>
                {m}
              </option>
            ))}
          </select>
        </label>

        <label className="block text-sm font-medium text-slate-700">
          Schedule (optional)
          <input
            type="datetime-local"
            className="input-modern mt-1"
            min={minScheduleLocal}
            value={scheduleLocal}
            onChange={(e) => setScheduleLocal(e.target.value)}
          />
        </label>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            className="btn-primary"
            disabled={bookingLoading || !packageId || !menteeId}
            onClick={() => void submitBooking("instant")}
          >
            <Video className="h-4 w-4" /> Instant book
          </button>
          <button
            type="button"
            className="inline-flex h-11 items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 text-sm font-medium text-slate-800"
            disabled={bookingLoading || !packageId || !menteeId}
            onClick={() => void submitBooking("scheduled")}
          >
            <Calendar className="h-4 w-4" /> Schedule
          </button>
        </div>
      </section>

      {bookingError ? <div className="alert-error text-sm">{bookingError}</div> : null}

      {bookingResult ? (
        <section className="rounded-2xl border border-emerald-200 bg-emerald-50 px-5 py-4">
          <p className="font-semibold text-emerald-900">Booking created</p>
          <p className="mt-1 text-sm text-emerald-800">
            Status:{" "}
            <span className={`rounded-full px-2 py-0.5 text-xs ${statusClass(bookingResult.status)}`}>
              {bookingResult.status}
            </span>
          </p>
          <div className="mt-3 flex flex-wrap gap-2">
            {bookingResult.purchasedLearningPackageId ||
            bookingResult.status === "confirmed" ? (
              <Link
                to={`/bookings/${bookingResult.bookingId}/session`}
                className="btn-primary"
              >
                Open class page
              </Link>
            ) : (
              <Link
                to={`/bookings/${bookingResult.bookingId}/payment?amountPaise=${bookingResult.pricing.payableAmount}`}
                className="btn-primary"
              >
                Continue to payment
              </Link>
            )}
            <span className="inline-flex items-center gap-1 text-xs text-slate-500">
              <MessageCircle className="h-3.5 w-3.5" /> Google Meet is set up
              automatically when the mentor&apos;s calendar is connected
            </span>
          </div>
        </section>
      ) : null}

      {!menteeId ? (
        <p className="text-sm text-amber-800">
          Sign in to purchase a package or book a session.{" "}
          <Link to="/login" className="underline">
            Sign in
          </Link>
        </p>
      ) : null}
    </div>
  );
}
