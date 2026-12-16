import { Navigate, Outlet, useLocation } from "react-router";
import { resolveLoginDestination } from "@/features/auth/model/login-destination";
import { useAuth } from "@/features/auth/model";

export function PublicOnlyRoute() {
  const location = useLocation();
  const { isAuthenticated, isInitializing } = useAuth();

  if (isInitializing) {
    return <div className="app-shell text-sm text-ink-700">인증 상태를 확인하는 중입니다...</div>;
  }

  if (isAuthenticated) {
    const destination = resolveLoginDestination(location.state);
    return <Navigate to={destination.to} state={destination.state} replace />;
  }

  return <Outlet />;
}
