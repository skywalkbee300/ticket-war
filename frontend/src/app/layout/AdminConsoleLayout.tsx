import { Link, NavLink, Outlet } from "react-router";
import { Button } from "@/shared/ui";

const adminNavItems = [
  { to: "/admin/booking-ops", label: "운영" },
  { to: "/admin/games", label: "경기/좌석" },
  { to: "/admin/pricing", label: "가격" },
  { to: "/admin/sales-channels", label: "판매채널" },
  { to: "/admin/reports/ops", label: "정산" },
  { to: "/admin/audit-logs", label: "감사" },
];

function navClass({ isActive }: { isActive: boolean }) {
  return [
    "rounded-full px-3 py-2 text-sm font-extrabold transition",
    isActive ? "bg-brand-700 text-white" : "text-ink-700 hover:bg-white/80 hover:text-ink-900",
  ].join(" ");
}

export function AdminConsoleLayout() {
  return (
    <>
      <header className="sticky top-0 z-30 border-b border-white/70 bg-ink-900/90 text-white backdrop-blur-xl">
        <div className="mx-auto flex w-full max-w-6xl flex-col gap-3 px-4 py-4 md:flex-row md:items-center md:justify-between md:px-8">
          <Link to="/admin/booking-ops" className="flex items-center gap-3">
            <span className="grid h-11 w-11 place-items-center rounded-2xl bg-white text-sm font-black text-ink-900">
              OPS
            </span>
            <span>
              <span className="block text-xs font-black uppercase tracking-[0.24em] text-brand-100">
                operator console
              </span>
              <span className="block text-lg font-black tracking-[-0.05em]">운영 콘솔</span>
            </span>
          </Link>

          <nav className="flex flex-wrap items-center gap-1 rounded-full border border-white/10 bg-white/10 p-1">
            {adminNavItems.map((item) => (
              <NavLink key={item.to} to={item.to} className={navClass}>
                {item.label}
              </NavLink>
            ))}
          </nav>

          <Link to="/">
            <Button type="button" variant="ghost" className="min-h-10 border-white/20 bg-white/10 px-4 text-white hover:bg-white/20">
              사용자 화면
            </Button>
          </Link>
        </div>
      </header>
      <Outlet />
    </>
  );
}
