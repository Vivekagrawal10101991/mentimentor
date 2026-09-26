import { Navigate } from "react-router-dom";

/** @deprecated Use /admin/verification — kept as a safe redirect. */
export function AdminKycPage() {
  return <Navigate to="/admin/verification" replace />;
}
