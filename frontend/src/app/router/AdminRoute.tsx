import { Link, Navigate, Outlet } from "react-router";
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
    return <div className="app-shell text-sm font-bold text-ink-700">권한을 확인하고 있습니다...</div>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (!hasAnyRole(role, requiredRoles)) {
    return (
      <main className="app-shell">
        <section className="soft-panel p-6">
          <p className="eyebrow">access denied</p>
          <h1 className="mt-3 text-2xl font-black tracking-[-0.04em] text-ink-900">
            이 운영 메뉴에 접근할 수 없습니다
          </h1>
          <p className="mt-2 text-sm leading-6 text-ink-700">
            현재 계정에 필요한 관리자 역할이 없습니다. 권한이 필요하면 SUPER_ADMIN에게 요청해 주세요.
          </p>
          <Link to="/" className="mt-4 inline-block">
            <Button type="button" variant="ghost">
              사용자 화면으로 이동
            </Button>
          </Link>
        </section>
      </main>
    );
  }

  return <Outlet />;
}
