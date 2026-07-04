import { Link, NavLink, Outlet } from "react-router";
import { useAuth } from "@/features/auth/model";
import type { AuthRole } from "@/features/auth/model/types";
import {
  canAccessAdminDomain,
  canAccessAnyAdminDomain,
  type AdminDomain,
} from "@/features/auth/model/role-permissions";
import { Button } from "@/shared/ui";

const userNavItems = [
  { to: "/", label: "홈" },
  { to: "/sports", label: "스포츠" },
  { to: "/bookings", label: "예매" },
  { to: "/tickets", label: "티켓" },
  { to: "/memberships", label: "멤버십" },
  { to: "/my", label: "마이" },
];

const adminEntryRoutes: { domain: AdminDomain; to: string }[] = [
  { domain: "GOVERNANCE", to: "/admin/booking-ops" },
  { domain: "GAME", to: "/admin/games" },
  { domain: "POLICY", to: "/admin/pricing" },
  { domain: "PAYMENT", to: "/admin/reports/ops" },
  { domain: "BOX_OFFICE", to: "/admin/sales-channels" },
  { domain: "OPS", to: "/admin/ops" },
  { domain: "GATE", to: "/admin/tickets/check-in" },
  { domain: "AUDIT", to: "/admin/audit-logs" },
  { domain: "ACCOUNT", to: "/admin/accounts" },
];

function navClass({ isActive }: { isActive: boolean }) {
  return [
    "border-b-2 px-2 py-4 text-sm font-extrabold transition md:px-3",
    isActive
      ? "border-brand-700 text-brand-700"
      : "border-transparent text-ink-700 hover:border-line-200 hover:text-ink-900",
  ].join(" ");
}

export function ServiceLayout() {
  const { isAuthenticated, logout, role } = useAuth();
  const canUseAdminConsole = canAccessAnyAdminDomain(role);
  const adminEntryPath = getAdminEntryPath(role);
  const visibleUserNavItems = isAuthenticated
    ? userNavItems
    : userNavItems.filter((item) => item.to === "/" || item.to === "/sports");

  return (
    <>
      <header className="sticky top-0 z-30 border-b border-line-200 bg-white">
        <div className="mx-auto flex w-full max-w-6xl flex-col gap-0 px-4 md:flex-row md:items-center md:justify-between md:px-8">
          <div className="flex items-center justify-between gap-3 py-3 md:py-0">
            <Link to="/" className="group flex items-center gap-3">
              <span className="grid h-10 w-10 place-items-center rounded-lg bg-brand-700 text-sm font-black text-white shadow-sm">
                TW
              </span>
              <span>
                <span className="block text-[11px] font-black uppercase tracking-[0.2em] text-brand-700">
                  ticket-war
                </span>
                <span className="block text-lg font-black tracking-[-0.05em] text-ink-900">
                  야구장 예매
                </span>
              </span>
            </Link>
          </div>

          <nav className="flex flex-wrap items-center gap-1 overflow-x-auto">
            {visibleUserNavItems.map((item) => (
              <NavLink key={item.to} to={item.to} className={navClass} end={item.to === "/"}>
                {item.label}
              </NavLink>
            ))}
          </nav>

          <div className="flex flex-wrap items-center gap-2 py-3 md:py-0">
            {isAuthenticated && canUseAdminConsole ? (
              <Link to={adminEntryPath}>
                <Button type="button" variant="ghost" className="min-h-9 px-3 text-xs">
                  관리자 콘솔
                </Button>
              </Link>
            ) : null}
            {isAuthenticated ? (
              <Button
                type="button"
                variant="quiet"
                className="min-h-9 px-3 text-xs"
                onClick={() => void logout()}
              >
                로그아웃
              </Button>
            ) : (
              <>
                <Link to="/login">
                  <Button type="button" variant="quiet" className="min-h-9 px-3 text-xs">
                    로그인
                  </Button>
                </Link>
                <Link to="/signup">
                  <Button type="button" variant="ghost" className="min-h-9 px-3 text-xs">
                    회원가입
                  </Button>
                </Link>
              </>
            )}
          </div>
        </div>
      </header>
      <Outlet />
    </>
  );
}

function getAdminEntryPath(role: AuthRole | null): string {
  return (
    adminEntryRoutes.find((route) => canAccessAdminDomain(role, route.domain))?.to ??
    "/admin/booking-ops"
  );
}
