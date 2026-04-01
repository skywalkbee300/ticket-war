import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "@/features/auth/model";

export function ProtectedRoute() {
  const { isAuthenticated, isInitializing } = useAuth();

  if (isInitializing) {
    return <div className="app-shell text-sm text-ink-700">인증 상태를 확인하는 중입니다...</div>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  return <Outlet />;
}
