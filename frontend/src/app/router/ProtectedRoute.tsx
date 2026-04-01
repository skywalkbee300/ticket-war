import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../../features/auth/model";

export function ProtectedRoute() {
  const { isAuthenticated, isInitializing } = useAuth();

  if (isInitializing) {
    return <div className="app-shell text-sm text-ink-700">세션 확인 중...</div>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  return <Outlet />;
}

