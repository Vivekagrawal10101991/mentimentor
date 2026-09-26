import { useCallback, useEffect, useMemo, useState } from "react";
import { AdminEmptyState } from "@/components/admin/AdminEmptyState";
import { AdminUnavailable } from "@/components/admin/AdminUnavailable";
import { normalizeApiError } from "@/lib/apiError";
import { getStoredRoles } from "@/lib/sessionUser";
import { endpoints, httpClient } from "@/services/api";
import type { PortalAdminListItem } from "@/types";
import { fetchAdminSettings, type AdminSettingsResponse } from "@/features/admin";

export function AdminSettingsPage() {
  const isSuperAdmin = getStoredRoles().includes("super_admin");
  const [settings, setSettings] = useState<AdminSettingsResponse | null>(null);
  const [settingsUnavailable, setSettingsUnavailable] = useState(false);
  const [settingsError, setSettingsError] = useState<string | null>(null);
  const [staff, setStaff] = useState<PortalAdminListItem[] | null>(null);
  const [staffLoading, setStaffLoading] = useState(false);
  const [staffError, setStaffError] = useState<string | null>(null);
  const [newAdminUsername, setNewAdminUsername] = useState("");
  const [newAdminPassword, setNewAdminPassword] = useState("");
  const [createBusy, setCreateBusy] = useState(false);

  const loadSettings = useCallback(async () => {
    setSettingsError(null);
    const res = await fetchAdminSettings();
    setSettingsUnavailable(res.unavailable);
    if (res.error) setSettingsError(res.error);
    setSettings(res.data);
  }, []);

  const loadStaff = useCallback(async () => {
    if (!getStoredRoles().includes("super_admin")) return;
    setStaffLoading(true);
    setStaffError(null);
    try {
      const res = await httpClient.get<PortalAdminListItem[]>(
        endpoints.adminPortalAdmins
      );
      setStaff(res.data);
    } catch (e) {
      setStaffError(normalizeApiError(e));
    } finally {
      setStaffLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadSettings();
  }, [loadSettings]);

  useEffect(() => {
    if (isSuperAdmin) void loadStaff();
  }, [isSuperAdmin, loadStaff]);

  const newAdminValid = useMemo(() => {
    const u = newAdminUsername.trim().toLowerCase();
    return /^[a-z0-9_]{3,64}$/.test(u) && newAdminPassword.length >= 8;
  }, [newAdminUsername, newAdminPassword]);

  async function createStaffAdmin() {
    if (!newAdminValid || createBusy) return;
    setCreateBusy(true);
    setStaffError(null);
    try {
      await httpClient.post(endpoints.adminPortalAdmins, {
        username: newAdminUsername.trim().toLowerCase(),
        password: newAdminPassword,
      });
      setNewAdminUsername("");
      setNewAdminPassword("");
      await loadStaff();
    } catch (e) {
      setStaffError(normalizeApiError(e));
    } finally {
      setCreateBusy(false);
    }
  }

  const flagEntries = settings?.featureFlags
    ? Object.entries(settings.featureFlags)
    : [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-semibold text-zinc-900">Settings</h1>
        <p className="text-sm text-zinc-500">
          Read-only platform settings and portal staff (super admin).
        </p>
      </div>

      <section className="rounded-lg border border-zinc-200 bg-white p-4">
        <h2 className="mb-3 text-sm font-semibold text-zinc-900">Platform</h2>
        {settingsError && (
          <p className="mb-2 text-sm text-rose-700">{settingsError}</p>
        )}
        {settingsUnavailable ? (
          <AdminEmptyState
            title="Settings API not yet available"
            description="GET /admin/settings will show read-only configuration when live."
          />
        ) : (
          <dl className="grid gap-3 sm:grid-cols-2">
            <div>
              <dt className="text-[11px] font-medium uppercase tracking-wide text-zinc-500">
                Support email
              </dt>
              <dd className="mt-0.5 text-sm text-zinc-900">
                {settings?.supportEmail || <AdminUnavailable />}
              </dd>
            </div>
            <div>
              <dt className="text-[11px] font-medium uppercase tracking-wide text-zinc-500">
                Timezone
              </dt>
              <dd className="mt-0.5 text-sm text-zinc-900">
                {settings?.timezone || <AdminUnavailable />}
              </dd>
            </div>
            {flagEntries.length > 0 && (
              <div className="sm:col-span-2">
                <dt className="text-[11px] font-medium uppercase tracking-wide text-zinc-500">
                  Feature flags
                </dt>
                <dd className="mt-2 space-y-1">
                  {flagEntries.map(([key, value]) => (
                    <div
                      key={key}
                      className="flex items-center justify-between rounded border border-zinc-100 px-2 py-1.5 text-sm"
                    >
                      <span className="font-mono text-xs text-zinc-700">{key}</span>
                      <span className="text-zinc-600">
                        {value == null ? (
                          <AdminUnavailable />
                        ) : value ? (
                          "on"
                        ) : (
                          "off"
                        )}
                      </span>
                    </div>
                  ))}
                </dd>
              </div>
            )}
            {!settings?.supportEmail &&
              !settings?.timezone &&
              flagEntries.length === 0 && (
                <p className="sm:col-span-2 text-sm text-zinc-500">
                  No settings fields returned.
                </p>
              )}
          </dl>
        )}
      </section>

      {isSuperAdmin && (
        <section className="rounded-lg border border-zinc-200 bg-white p-4">
          <h2 className="mb-1 text-sm font-semibold text-zinc-900">
            Portal staff
          </h2>
          <p className="mb-4 text-sm text-zinc-500">
            Create additional admin logins. Only super admins can manage staff.
          </p>
          {staffError && (
            <p className="mb-3 text-sm text-rose-700">{staffError}</p>
          )}
          <div className="mb-4 grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-zinc-700">
                New username
              </label>
              <input
                type="text"
                value={newAdminUsername}
                onChange={(e) =>
                  setNewAdminUsername(
                    e.target.value.toLowerCase().replace(/[^a-z0-9_]/g, "")
                  )
                }
                className="h-9 w-full rounded-md border border-zinc-200 px-3 text-sm"
                placeholder="ops_analyst"
                maxLength={64}
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-zinc-700">
                Temporary password
              </label>
              <input
                type="password"
                value={newAdminPassword}
                onChange={(e) => setNewAdminPassword(e.target.value)}
                className="h-9 w-full rounded-md border border-zinc-200 px-3 text-sm"
                placeholder="8+ characters"
              />
            </div>
          </div>
          <button
            type="button"
            disabled={!newAdminValid || createBusy}
            onClick={() => void createStaffAdmin()}
            className="mb-4 rounded-md bg-zinc-900 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-50"
          >
            {createBusy ? "Creating…" : "Create admin login"}
          </button>
          {staffLoading && (
            <p className="text-sm text-zinc-500">Loading staff list…</p>
          )}
          {!staffLoading && staff && staff.length === 0 && (
            <p className="text-sm text-zinc-500">No accounts yet.</p>
          )}
          {!staffLoading && staff && staff.length > 0 && (
            <ul className="space-y-2 text-sm">
              {staff.map((row) => (
                <li
                  key={row.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-zinc-200 px-3 py-2"
                >
                  <span className="font-medium text-zinc-900">{row.username}</span>
                  <span className="text-zinc-600">
                    {row.kind === "SUPER_ADMIN" ? "Super admin" : "Admin"}
                    {row.active ? "" : " (inactive)"}
                  </span>
                </li>
              ))}
            </ul>
          )}
        </section>
      )}

      {!isSuperAdmin && (
        <p className="text-sm text-zinc-500">
          Staff management requires the super_admin role.
        </p>
      )}
    </div>
  );
}
