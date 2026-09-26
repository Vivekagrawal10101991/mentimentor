import { useEffect, useState } from "react";
import { Outlet, useNavigate } from "react-router-dom";
import { AdminSidebar } from "./AdminSidebar";
import { AdminTopbar } from "./AdminTopbar";
import {
  clearStoredSession,
  getStoredAccessToken,
  getStoredRoles,
} from "@/lib/sessionUser";
import { hasPortalAdminRole } from "@/lib/sessionExpiry";

export function AdminLayout() {
  const navigate = useNavigate();
  const [ready, setReady] = useState(false);
  const [mobileNav, setMobileNav] = useState(false);

  useEffect(() => {
    if (!getStoredAccessToken()) {
      navigate("/admin/login", { replace: true });
      return;
    }
    if (!hasPortalAdminRole(getStoredRoles())) {
      clearStoredSession();
      navigate("/admin/login", { replace: true });
      return;
    }
    setReady(true);
  }, [navigate]);

  if (!ready) {
    return (
      <div className="admin-shell flex min-h-screen items-center justify-center text-sm text-zinc-500">
        Checking access…
      </div>
    );
  }

  return (
    <div className="admin-shell flex min-h-screen">
      <div className="hidden lg:block">
        <div className="sticky top-0 h-screen">
          <AdminSidebar />
        </div>
      </div>

      {mobileNav && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <button
            type="button"
            className="absolute inset-0 bg-black/40"
            aria-label="Close menu"
            onClick={() => setMobileNav(false)}
          />
          <div className="relative z-10 h-full shadow-xl">
            <AdminSidebar onNavigate={() => setMobileNav(false)} />
          </div>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <AdminTopbar onMenuClick={() => setMobileNav(true)} />
        <main className="flex-1 overflow-x-hidden p-4 sm:p-6">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
