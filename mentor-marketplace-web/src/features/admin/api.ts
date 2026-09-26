import axios from "axios";
import { endpoints, httpClient } from "@/services/api";
import type {
  AdminAssessmentListItem,
  AdminAuditLogItem,
  AdminBookingDetail,
  AdminBookingListItem,
  AdminCalendarEvent,
  AdminCalendarOps,
  AdminCategoryItem,
  AdminFinanceSummary,
  AdminMenteeDetail,
  AdminMenteeListItem,
  AdminMentorDetail,
  AdminMentorListItem,
  AdminNotificationItem,
  AdminOverviewResponse,
  AdminPackageItem,
  AdminPackagesSummary,
  AdminPageParams,
  AdminPaged,
  AdminReportItem,
  AdminSearchResult,
  AdminSettingsResponse,
  AdminTimeRange,
  AdminTransaction,
  AdminAlertItem,
  AdminChartSeries,
  AdminKpiValue,
} from "./types";

function displayName(row: Record<string, unknown> | null | undefined): string {
  if (!row) return "—";
  const first = typeof row.firstName === "string" ? row.firstName : "";
  const last = typeof row.lastName === "string" ? row.lastName : "";
  const combined = `${first} ${last}`.trim();
  if (combined) return combined;
  if (typeof row.name === "string" && row.name.trim()) return row.name;
  if (typeof row.email === "string" && row.email.trim()) return row.email;
  if (typeof row.id === "string") return row.id;
  return "—";
}

function num(v: unknown): number | null {
  if (v == null) return null;
  if (typeof v === "number" && Number.isFinite(v)) return v;
  if (typeof v === "string" && v.trim() && !Number.isNaN(Number(v))) return Number(v);
  return null;
}

/** Map UI (1-based page + pageSize) → backend (0-based page + size). */
function toQuery(params?: AdminPageParams): Record<string, string | number | boolean> {
  const out: Record<string, string | number | boolean> = {};
  if (!params) return out;

  const uiPage = typeof params.page === "number" ? params.page : undefined;
  const pageSize =
    typeof params.pageSize === "number"
      ? params.pageSize
      : typeof params.size === "number"
        ? params.size
        : undefined;

  for (const [k, v] of Object.entries(params)) {
    if (v === undefined || v === null || v === "") continue;
    if (k === "page" || k === "pageSize" || k === "size") continue;
    if (k === "q") {
      out.q = String(v);
      out.search = String(v);
      continue;
    }
    out[k] = v as string | number | boolean;
  }

  if (uiPage !== undefined) {
    out.page = Math.max(0, uiPage - 1);
  }
  if (pageSize !== undefined) {
    out.size = pageSize;
  }
  return out;
}

/** True when the API is missing (404) or otherwise unavailable — not a hard failure for UI. */
export function isUnavailableError(error: unknown): boolean {
  if (!axios.isAxiosError(error)) return false;
  const status = error.response?.status;
  return status === 404 || status === 501 || status === 503;
}

function emptyPage<T>(page = 1, pageSize = 20): AdminPaged<T> {
  return { items: [], page, pageSize, total: 0, totalPages: 0 };
}

function normalizePage<T>(
  data: unknown,
  fallbackPage = 1,
  fallbackSize = 20,
  mapItem?: (item: T) => T
): AdminPaged<T> {
  if (Array.isArray(data)) {
    const items = mapItem ? (data as T[]).map(mapItem) : (data as T[]);
    return {
      items,
      page: fallbackPage,
      pageSize: fallbackSize,
      total: items.length,
      totalPages: 1,
    };
  }
  if (data && typeof data === "object") {
    const obj = data as Record<string, unknown>;
    const rawItems = (obj.items ?? obj.content ?? obj.results ?? obj.data) as
      | T[]
      | undefined;
    const list = Array.isArray(rawItems) ? rawItems : [];
    const items = mapItem ? list.map(mapItem) : list;
    const apiPage = typeof obj.page === "number" ? obj.page : fallbackPage - 1;
    const pageSize =
      typeof obj.pageSize === "number"
        ? obj.pageSize
        : typeof obj.size === "number"
          ? obj.size
          : fallbackSize;
    const total =
      typeof obj.totalElements === "number"
        ? obj.totalElements
        : typeof obj.total === "number"
          ? obj.total
          : items.length;
    const totalPages =
      typeof obj.totalPages === "number"
        ? obj.totalPages
        : pageSize > 0
          ? Math.ceil(total / pageSize)
          : 0;
    return {
      items,
      page: apiPage + 1,
      pageSize,
      total,
      totalPages,
    };
  }
  return emptyPage(fallbackPage, fallbackSize);
}

function formatPhone(
  countryCode?: unknown,
  phoneNumber?: unknown
): string | null {
  const cc = typeof countryCode === "string" ? countryCode.trim() : "";
  const phone = typeof phoneNumber === "string" ? phoneNumber.trim() : "";
  if (!phone || cc === "+999") return phone || null;
  return cc ? `${cc} ${phone}` : phone;
}

function mapMentorItem(item: AdminMentorListItem): AdminMentorListItem {
  const row = item as Record<string, unknown>;
  return {
    ...item,
    name: displayName(row),
    status: (item.status ?? item.accountStatus ?? null) as string | null,
    phone:
      (item.phone as string | null) ??
      formatPhone(row.phoneCountryCode, row.phoneNumber),
    sessionsCompleted:
      num(row.totalSessions) ?? num(row.sessionsCompleted) ?? null,
  };
}

function mapMenteeItem(item: AdminMenteeListItem): AdminMenteeListItem {
  const row = item as Record<string, unknown>;
  return {
    ...item,
    name: displayName(row),
    status: (item.status ?? item.accountStatus ?? null) as string | null,
    phone:
      (item.phone as string | null) ??
      formatPhone(row.phoneCountryCode, row.phoneNumber),
  };
}

function mapBookingItem(item: AdminBookingListItem): AdminBookingListItem {
  const row = item as Record<string, unknown>;
  return {
    ...item,
    scheduledAt: (item.scheduledAt ?? row.scheduledTime ?? null) as string | null,
    amount: num(row.totalAmount) ?? num(row.amount) ?? null,
  };
}

function mapTransaction(item: AdminTransaction): AdminTransaction {
  const row = item as Record<string, unknown>;
  return {
    ...item,
    menteeName: (item.menteeName ?? row.learnerName ?? null) as string | null,
    gatewayFee: row.gatewayFeeAvailable === false ? null : num(row.gatewayFee),
    net: null,
    type: item.type ?? (row.packagePurchaseId ? "package" : "session"),
  };
}

function mapReport(item: AdminReportItem): AdminReportItem {
  const row = item as Record<string, unknown>;
  return {
    ...item,
    reason: (item.reason ?? row.category ?? null) as string | null,
    subjectId: (item.subjectId ?? row.bookingId ?? null) as string | null,
  };
}

function mapAudit(item: AdminAuditLogItem): AdminAuditLogItem {
  const row = item as Record<string, unknown>;
  const joined = [row.oldValue, row.newValue, row.reason]
    .filter(Boolean)
    .join(" → ");
  return {
    ...item,
    actor: (item.actor ?? row.adminUsername ?? null) as string | null,
    detail: (item.detail ?? (joined || null)) as string | null,
  };
}

function mapPackage(item: AdminPackageItem): AdminPackageItem {
  const row = item as Record<string, unknown>;
  return {
    ...item,
    title: (item.title ?? row.packageType ?? null) as string | null,
    price: num(row.learnerPaidAmount) ?? num(row.price) ?? null,
    purchases: num(row.purchasedClassCount) ?? null,
    createdAt: (item.createdAt ?? row.purchasedAt ?? null) as string | null,
  };
}

function adaptOverview(raw: unknown): AdminOverviewResponse {
  if (!raw || typeof raw !== "object") return {};
  const data = raw as Record<string, unknown>;

  if (Array.isArray(data.kpis) || (data.kpis && typeof data.kpis === "object")) {
    return data as AdminOverviewResponse;
  }

  const users = (data.users ?? {}) as Record<string, unknown>;
  const marketplace = (data.marketplace ?? {}) as Record<string, unknown>;
  const finance = (data.finance ?? {}) as Record<string, unknown>;
  const gwAvailable = finance.paymentGatewayFeesAvailable === true;
  const netAvailable = finance.netContributionAvailable === true;

  const kpis: AdminKpiValue[] = [
    { key: "totalMentors", label: "Total mentors", value: num(users.totalMentors) },
    { key: "activeMentors", label: "Active mentors", value: num(users.activeMentors) },
    {
      key: "pendingMentorApprovals",
      label: "Pending mentor approvals",
      value: num(users.pendingMentorApprovals),
      href: "/admin/verification?tab=pending",
    },
    { key: "totalMentees", label: "Total mentees", value: num(users.totalMentees) },
    { key: "activeMentees", label: "Active mentees", value: num(users.activeMentees) },
    { key: "bookingsToday", label: "Bookings today", value: num(marketplace.bookingsToday) },
    {
      key: "upcomingSessions",
      label: "Upcoming sessions",
      value: num(marketplace.upcomingSessions),
      href: "/admin/bookings?status=confirmed",
    },
    {
      key: "completedSessions",
      label: "Completed sessions",
      value: num(marketplace.completedSessions),
    },
    {
      key: "cancelledSessions",
      label: "Cancelled sessions",
      value: num(marketplace.cancelledSessions),
    },
    { key: "noShows", label: "No-shows", value: num(marketplace.noShows) },
    {
      key: "newMentorshipRequests",
      label: "New mentorship requests",
      value: num(marketplace.newMentorshipRequests),
    },
    { key: "gmv", label: "GMV", value: num(finance.gmv) },
    {
      key: "platformRevenue",
      label: "Platform revenue",
      value: num(finance.platformRevenue),
    },
    { key: "mentorPayouts", label: "Mentor payouts", value: num(finance.mentorPayouts) },
    {
      key: "paymentGatewayFees",
      label: "Payment gateway fees",
      value: gwAvailable ? num(finance.paymentGatewayFees) : null,
      unavailable: !gwAvailable,
    },
    { key: "refunds", label: "Refunds", value: num(finance.refunds) },
    {
      key: "netContribution",
      label: "Net contribution",
      value: netAvailable ? num(finance.netContribution) : null,
      unavailable: !netAvailable,
    },
  ];

  const alerts: AdminAlertItem[] = Array.isArray(data.alerts)
    ? (data.alerts as Record<string, unknown>[]).map((a, i) => {
        const sev = String(a.severity ?? "warn").toLowerCase();
        return {
          id: String(a.id ?? `alert-${i}`),
          severity:
            sev === "critical" || sev === "error"
              ? "critical"
              : sev === "info"
                ? "info"
                : "warn",
          title: String(a.message ?? a.title ?? "Alert"),
          detail: (a.filterHint as string | null | undefined) ?? null,
          href: (a.href as string | null | undefined) ?? null,
          count: num(a.count),
        };
      })
    : [];

  const trendsRaw = (data.trends ?? {}) as Record<string, unknown>;
  const labels = Array.isArray(trendsRaw.labels)
    ? (trendsRaw.labels as string[])
    : [];

  const seriesFrom = (
    key: string,
    label: string,
    values: unknown
  ): AdminChartSeries | null => {
    if (!Array.isArray(values) || labels.length === 0) return null;
    return {
      key,
      label,
      points: labels.map((l, i) => ({
        label: l,
        value: num((values as unknown[])[i]),
      })),
    };
  };

  const trends = [
    seriesFrom("newMentors", "New mentors", trendsRaw.newMentors),
    seriesFrom("newMentees", "New mentees", trendsRaw.newMentees),
    seriesFrom("bookings", "Bookings", trendsRaw.bookings),
    seriesFrom("completedSessions", "Completed sessions", trendsRaw.completedSessions),
    seriesFrom("gmv", "GMV", trendsRaw.gmv),
    seriesFrom("platformRevenue", "Platform revenue", trendsRaw.platformRevenue),
  ].filter(Boolean) as AdminChartSeries[];

  const rangeObj = data.range as { key?: string } | string | undefined;
  return {
    range: typeof rangeObj === "string" ? rangeObj : rangeObj?.key,
    kpis,
    alerts,
    trends,
  };
}

function adaptFinanceSummary(raw: unknown): AdminFinanceSummary | null {
  if (!raw || typeof raw !== "object") return null;
  const data = raw as Record<string, unknown>;
  const gwAvailable = data.paymentGatewayFeesAvailable === true;
  const netAvailable = data.netContributionAvailable === true;
  return {
    gmv: num(data.gmv),
    mentorPayouts: num(data.mentorPayouts),
    platformFees: num(data.platformRevenue ?? data.platformFees),
    platformRevenue: num(data.platformRevenue),
    gatewayFees: gwAvailable ? num(data.paymentGatewayFees ?? data.gatewayFees) : null,
    paymentGatewayFeesAvailable: gwAvailable,
    netContribution: netAvailable ? num(data.netContribution) : null,
    netContributionAvailable: netAvailable,
    refunds: num(data.refunds),
    currency: (data.currency as string) || "INR",
  };
}

async function getOptional<T>(
  path: string,
  params?: AdminPageParams
): Promise<{ data: T | null; unavailable: boolean; error: string | null }> {
  try {
    const { data } = await httpClient.get<T>(path, { params: toQuery(params) });
    return { data, unavailable: false, error: null };
  } catch (e) {
    if (isUnavailableError(e)) {
      return { data: null, unavailable: true, error: null };
    }
    const message =
      axios.isAxiosError(e) && e.response?.data && typeof e.response.data === "object"
        ? String(
            (e.response.data as { message?: unknown; error?: { message?: unknown } })
              .message ??
              (e.response.data as { error?: { message?: unknown } }).error?.message ??
              ""
          )
        : "";
    return {
      data: null,
      unavailable: false,
      error: message || "Request failed",
    };
  }
}

export async function fetchAdminOverview(range: AdminTimeRange | string = "30d") {
  const res = await getOptional<unknown>(endpoints.adminOverview, { range });
  if (res.unavailable || res.error || !res.data) {
    return { ...res, data: null as AdminOverviewResponse | null };
  }
  return { ...res, data: adaptOverview(res.data) };
}

export async function fetchAdminSearch(q: string) {
  const res = await getOptional<AdminSearchResult>(endpoints.adminSearch, { q });
  if (!res.data) return res;
  return {
    ...res,
    data: {
      mentors: (res.data.mentors ?? []).map(mapMentorItem),
      mentees: (res.data.mentees ?? []).map(mapMenteeItem),
      bookings: (res.data.bookings ?? []).map(mapBookingItem),
      reports: (res.data.reports ?? []).map(mapReport),
      payments: res.data.payments,
    },
  };
}

export async function fetchAdminMentors(params?: AdminPageParams) {
  const mapped: AdminPageParams = {
    ...params,
    search: params?.q || params?.search,
    verificationStatus: params?.verificationStatus || params?.status,
  };
  delete mapped.q;
  delete mapped.status;
  const res = await getOptional<unknown>(endpoints.adminMentors, mapped);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminMentorListItem>() };
  }
  return {
    ...res,
    data: normalizePage<AdminMentorListItem>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      mapMentorItem
    ),
  };
}

export async function fetchAdminMentor(id: string) {
  try {
    const { data } = await httpClient.get<AdminMentorDetail>(
      endpoints.adminMentorById(id)
    );
    const row = data as Record<string, unknown>;
    const user = (row.user ?? {}) as Record<string, unknown>;
    return {
      data: {
        ...data,
        name: displayName({ ...user, ...row }),
        email: (data.email ?? user.email ?? null) as string | null,
        phone:
          (data.phone as string | null) ??
          formatPhone(
            user.phoneCountryCode ?? row.phoneCountryCode,
            user.phoneNumber ?? row.phoneNumber
          ),
        status: (data.status ?? user.accountStatus ?? null) as string | null,
        teachingMode: (row.teachingMode as string | null) ?? null,
        modalities: (row.modalities as string[] | null) ?? null,
        teachingExperienceYears:
          num(row.teachingExperienceYears) ?? null,
        city: (row.city as string | null) ?? null,
        gender: (row.gender as string | null) ?? null,
        expertise: (row.expertise as AdminMentorDetail["expertise"]) ?? null,
        suspended:
          String(user.accountStatus ?? data.status ?? "").toUpperCase() ===
          "SUSPENDED",
      },
      unavailable: false,
      error: null as string | null,
      notFound: false,
    };
  } catch (e) {
    if (axios.isAxiosError(e) && e.response?.status === 404) {
      return { data: null, unavailable: false, error: "Mentor not found", notFound: true };
    }
    if (isUnavailableError(e)) {
      return { data: null, unavailable: true, error: null, notFound: false };
    }
    const message =
      axios.isAxiosError(e) && e.response?.data && typeof e.response.data === "object"
        ? String(
            (e.response.data as { message?: unknown }).message ??
              (e.response.data as { error?: { message?: unknown } }).error?.message ??
              ""
          )
        : "";
    return {
      data: null,
      unavailable: false,
      error: message || "Request failed",
      notFound: false,
    };
  }
}

export async function suspendAdminMentor(id: string, reason?: string) {
  await httpClient.post(endpoints.adminMentorSuspend(id), { reason });
}

export async function reactivateAdminMentor(id: string) {
  await httpClient.post(endpoints.adminMentorReactivate(id));
}

export async function fetchAdminMentees(params?: AdminPageParams) {
  const mapped: AdminPageParams = {
    ...params,
    search: params?.q || params?.search,
    accountStatus: params?.accountStatus || params?.status,
  };
  delete mapped.q;
  delete mapped.status;
  const res = await getOptional<unknown>(endpoints.adminMentees, mapped);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminMenteeListItem>() };
  }
  return {
    ...res,
    data: normalizePage<AdminMenteeListItem>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      mapMenteeItem
    ),
  };
}

export async function fetchAdminMentee(id: string) {
  const res = await getOptional<AdminMenteeDetail>(endpoints.adminMenteeById(id));
  if (!res.data) return res;
  const row = res.data as Record<string, unknown>;
  const user = (row.user ?? row) as Record<string, unknown>;
  return {
    ...res,
    data: {
      ...res.data,
      id: String(res.data.id ?? user.id ?? id),
      name: displayName(user),
      email: (user.email as string) ?? res.data.email ?? null,
      phone:
        (res.data.phone as string | null) ??
        formatPhone(user.phoneCountryCode, user.phoneNumber),
      status: (user.accountStatus as string) ?? res.data.status ?? null,
      age: num(row.age) ?? res.data.age ?? null,
      preferredLearningMode:
        (row.preferredLearningMode as string | null) ?? null,
      preferredSchedule: (row.preferredSchedule as string | null) ?? null,
      interests: (row.interests as AdminMenteeDetail["interests"]) ?? null,
      guardianName: (row.guardianName as string | null) ?? null,
      guardianPhone: (row.guardianPhone as string | null) ?? null,
      suspended: String(user.accountStatus ?? "").toUpperCase() === "SUSPENDED",
    },
  };
}

export async function suspendAdminMentee(id: string, reason?: string) {
  await httpClient.post(endpoints.adminMenteeSuspend(id), { reason });
}

export async function reactivateAdminMentee(id: string) {
  await httpClient.post(endpoints.adminMenteeReactivate(id));
}

export async function fetchAdminBookings(params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminBookings, params);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminBookingListItem>() };
  }
  return {
    ...res,
    data: normalizePage<AdminBookingListItem>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      mapBookingItem
    ),
  };
}

export async function fetchAdminBooking(id: string) {
  return getOptional<AdminBookingDetail>(endpoints.adminBookingById(id));
}

export async function fetchAdminFinanceSummary(params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminFinanceSummary, params);
  if (res.unavailable || res.error) {
    return { ...res, data: null as AdminFinanceSummary | null };
  }
  return { ...res, data: adaptFinanceSummary(res.data) };
}

export async function fetchAdminTransactions(params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminFinanceTransactions, params);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminTransaction>() };
  }
  return {
    ...res,
    data: normalizePage<AdminTransaction>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      mapTransaction
    ),
  };
}

export async function fetchAdminReports(params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminReports, params);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminReportItem>() };
  }
  return {
    ...res,
    data: normalizePage<AdminReportItem>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      mapReport
    ),
  };
}

export async function patchAdminReport(
  id: string,
  body: {
    status?: string;
    resolution?: string;
    note?: string;
    priority?: string;
    resolve?: boolean;
  }
) {
  const { data } = await httpClient.patch<AdminReportItem>(
    endpoints.adminReportById(id),
    {
      status: body.status,
      priority: body.priority,
      internalNotes: body.note,
      resolutionNotes: body.resolution,
      resolve: body.resolve,
    }
  );
  return mapReport(data);
}

export async function fetchAdminPackagesSummary() {
  const res = await getOptional<{ byType?: AdminPackagesSummary["byType"] }>(
    endpoints.adminPackagesSummary
  );
  if (!res.data) return { ...res, data: null as AdminPackagesSummary | null };
  const byType = res.data.byType ?? [];
  return {
    ...res,
    data: {
      byType,
      activePackages: byType.reduce(
        (n, t) => n + (t.unitsSold ?? 0),
        0
      ),
      totalPurchases: byType.reduce((n, t) => n + (t.unitsSold ?? 0), 0),
      revenue: byType.reduce((n, t) => n + (t.revenue ?? 0), 0),
    } satisfies AdminPackagesSummary,
  };
}

export async function fetchAdminPackages(params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminPackages, params);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminPackageItem>() };
  }
  return {
    ...res,
    data: normalizePage<AdminPackageItem>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      mapPackage
    ),
  };
}

export async function fetchAdminCategories(_params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminCategories);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminCategoryItem>() };
  }
  if (Array.isArray(res.data)) {
    const items = (res.data as Record<string, unknown>[]).map((c) => ({
      id: String(c.category ?? c.id ?? c.name),
      name: String(c.category ?? c.name ?? "—"),
      mentorCount: num(c.mentorCount),
      bookingCount: num(c.bookingCount),
      revenue: num(c.revenue),
    }));
    return {
      ...res,
      data: {
        items: items as AdminCategoryItem[],
        page: 1,
        pageSize: items.length,
        total: items.length,
        totalPages: 1,
      },
    };
  }
  return {
    ...res,
    data: normalizePage<AdminCategoryItem>(res.data, 1, 50),
  };
}

export async function fetchAdminCalendar(_params?: AdminPageParams) {
  const res = await getOptional<AdminCalendarOps>(endpoints.adminCalendar);
  if (res.unavailable || res.error || !res.data) {
    return { ...res, data: emptyPage<AdminCalendarEvent>(), ops: null as AdminCalendarOps | null };
  }
  const ops = res.data;
  const rows: AdminCalendarEvent[] = [
    ...(ops.requiresReauth ?? []).map((r) => ({
      id: String(r.connectionId ?? r.mentorId),
      title: "Calendar reauth required",
      mentorName: r.mentorName,
      status: "REQUIRES_REAUTH",
      startsAt: r.updatedAt,
      kind: "reauth" as const,
      mentorId: r.mentorId,
    })),
    ...(ops.syncFailures ?? []).map((r) => ({
      id: String(r.bookingId),
      title: "Calendar sync failure",
      mentorName: r.mentorName,
      status: "SYNC_FAILED",
      startsAt: r.scheduledTime,
      kind: "sync_failure" as const,
      mentorId: r.mentorId,
    })),
    ...(ops.sessionsWithoutMeet ?? []).map((r) => ({
      id: String(r.bookingId),
      title: "Session without Meet link",
      mentorName: r.mentorName,
      status: r.status ?? "NO_MEET",
      startsAt: r.scheduledTime,
      kind: "no_meet" as const,
      mentorId: r.mentorId,
    })),
  ];
  return {
    ...res,
    ops,
    data: {
      items: rows,
      page: 1,
      pageSize: rows.length,
      total: rows.length,
      totalPages: 1,
    },
  };
}

export async function retryAdminCalendarSync(bookingId: string) {
  await httpClient.post(endpoints.adminCalendarRetrySync(bookingId));
}

export async function fetchAdminNotifications(_params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminNotifications);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminNotificationItem>() };
  }
  if (Array.isArray(res.data)) {
    const items = (res.data as Record<string, unknown>[]).map((n) => ({
      id: String(n.id),
      channel: "ops",
      template: String(n.message ?? n.title ?? ""),
      status: String(n.severity ?? "open"),
      recipient: n.href ? String(n.href) : null,
      sentAt: null,
      count: num(n.count),
      href: (n.href as string) ?? null,
    })) as AdminNotificationItem[];
    return {
      ...res,
      data: {
        items,
        page: 1,
        pageSize: items.length,
        total: items.length,
        totalPages: 1,
      },
    };
  }
  return {
    ...res,
    data: normalizePage<AdminNotificationItem>(res.data, 1, 20),
  };
}

export async function markAdminNotificationRead(id: string) {
  await httpClient.post(endpoints.adminNotificationRead(id));
}

export async function fetchAdminAuditLog(params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminAuditLog, params);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminAuditLogItem>() };
  }
  return {
    ...res,
    data: normalizePage<AdminAuditLogItem>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      mapAudit
    ),
  };
}

export async function fetchAdminSettings() {
  return getOptional<AdminSettingsResponse>(endpoints.adminSettings);
}

export async function fetchAdminAssessments(params?: AdminPageParams) {
  const res = await getOptional<unknown>(endpoints.adminAssessments, params);
  if (res.unavailable || res.error) {
    return { ...res, data: emptyPage<AdminAssessmentListItem>() };
  }
  return {
    ...res,
    data: normalizePage<AdminAssessmentListItem>(
      res.data,
      Number(params?.page ?? 1),
      Number(params?.pageSize ?? 20),
      (item) => {
        const row = item as Record<string, unknown>;
        return {
          ...item,
          mentorName: displayName(row),
          warnings: num(row.warningCount) ?? num(row.warnings),
          reviewFlag: (row.integrityReviewFlag ?? row.reviewFlag ?? null) as
            | string
            | null,
        };
      }
    ),
  };
}

export async function requestMentorMoreInfo(mentorId: string, note?: string) {
  await httpClient.post(endpoints.adminKycMentorRequestInfo(mentorId), { note });
}

/** Client-side CSV from current page rows (MVP — respects pagination limit). */
export function rowsToCsv(
  rows: Record<string, unknown>[],
  columns: { key: string; label: string }[]
): string {
  const escape = (v: unknown) => {
    const s = v == null ? "" : String(v);
    if (/[",\n]/.test(s)) return `"${s.replace(/"/g, '""')}"`;
    return s;
  };
  const header = columns.map((c) => escape(c.label)).join(",");
  const lines = rows.map((row) =>
    columns.map((c) => escape(row[c.key])).join(",")
  );
  return [header, ...lines].join("\n");
}

export function downloadCsv(filename: string, csv: string) {
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

export function formatAdminMetric(
  value: number | string | null | undefined
): string | null {
  if (value === null || value === undefined) return null;
  if (typeof value === "number") {
    if (!Number.isFinite(value)) return null;
    return value.toLocaleString();
  }
  const trimmed = value.trim();
  return trimmed.length ? trimmed : null;
}

export function formatAdminMoney(
  value: number | null | undefined,
  currency = "INR"
): string | null {
  if (value === null || value === undefined || !Number.isFinite(value)) {
    return null;
  }
  try {
    return new Intl.NumberFormat(undefined, {
      style: "currency",
      currency,
      maximumFractionDigits: 0,
    }).format(value);
  } catch {
    return `${currency} ${value.toLocaleString()}`;
  }
}

export function formatAdminDate(value: string | null | undefined): string {
  if (!value) return "—";
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleString();
}
