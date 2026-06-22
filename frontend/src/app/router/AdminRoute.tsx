import { Link, Navigate, Outlet } from "react-router-dom";
import type { AuthRole } from "@/features/auth/model/types";
import { hasAnyRole } from "@/features/auth/model/role-permissions";
import { useAuth } from "@/features/auth/model";
import { Button } from "@/shared/ui";

interface AdminRouteProps {
  requiredRoles: readonly AuthRole[];
}

export function AdminRoute({ requiredRoles }: AdminRouteProps) {
  const { isAuthenticated, isInitializing, role } = useAuth();

  if (isInitializing) {
    return <div className="app-shell text-sm text-ink-700">인증 상태를 확인하는 중입니다...</div>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (!hasAnyRole(role, requiredRoles)) {
    return (
      <main className="app-shell">
        <section className="rounded-2xl border border-line-200 bg-white p-6">
          <h1 className="text-xl font-semibold text-ink-900">관리자 접근 제한</h1>
          <p className="mt-2 text-sm text-ink-700">
            관리자 권한이 있는 계정만 이 페이지에 접근할 수 있습니다.
          </p>
          <Link to="/" className="mt-4 inline-block">
            <Button type="button" variant="ghost">
              홈으로 이동
            </Button>
          </Link>
        </section>
      </main>
    );
  }

  return <Outlet />;
}
