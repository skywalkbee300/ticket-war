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
    "rounded-full px-3 py-2 text-sm font-extrabold transition",
    isActive ? "bg-ink-900 text-white" : "text-ink-700 hover:bg-white/80 hover:text-ink-900",
  ].join(" ");
}

export function ServiceLayout() {
  const { logout, role } = useAuth();
  const canUseAdminConsole = canAccessAnyAdminDomain(role);
  const adminEntryPath = getAdminEntryPath(role);

  return (
    <>
      <header className="sticky top-0 z-30 border-b border-white/70 bg-surface-50/85 backdrop-blur-xl">
        <div className="mx-auto flex w-full max-w-6xl flex-col gap-3 px-4 py-4 md:flex-row md:items-center md:justify-between md:px-8">
          <div className="flex items-center justify-between gap-3">
            <Link to="/" className="group flex items-center gap-3">
              <span className="grid h-11 w-11 place-items-center rounded-2xl bg-ink-900 text-sm font-black text-white shadow-lg">
                TW
              </span>
              <span>
                <span className="block text-xs font-black uppercase tracking-[0.24em] text-brand-700">
                  ticket-war
                </span>
                <span className="block text-lg font-black tracking-[-0.05em] text-ink-900">
                  야구장 예매
                </span>
              </span>
            </Link>
          </div>

          <nav className="flex flex-wrap items-center gap-1 rounded-full border border-white/80 bg-white/60 p-1 shadow-sm">
            {userNavItems.map((item) => (
              <NavLink key={item.to} to={item.to} className={navClass} end={item.to === "/"}>
                {item.label}
              </NavLink>
            ))}
          </nav>

          <div className="flex flex-wrap items-center gap-2">
            {canUseAdminConsole ? (
              <Link to={adminEntryPath}>
                <Button type="button" variant="ghost" className="min-h-10 px-4">
                  관리자 콘솔
                </Button>
              </Link>
            ) : null}
            <Button
              type="button"
              variant="quiet"
              className="min-h-10 px-4"
              onClick={() => void logout()}
            >
              로그아웃
            </Button>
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
