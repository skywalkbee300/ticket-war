import { Navigate, Outlet, useLocation } from "react-router";
import { useAuth } from "@/features/auth/model";

export function ProtectedRoute() {
  const { isAuthenticated, isInitializing } = useAuth();
  const location = useLocation();

  if (isInitializing) {
    return (
      <main className="app-shell grid place-items-center">
        <section className="soft-panel max-w-md p-6 text-center">
          <p className="eyebrow">ticket-war</p>
          <h1 className="mt-3 text-2xl font-black tracking-[-0.04em] text-ink-900">
            계정 정보를 확인하고 있어요
          </h1>
          <p className="mt-2 text-sm leading-6 text-ink-700">
            잠시 후 예매 화면으로 이어집니다.
          </p>
        </section>
      </main>
    );
  }

  if (!isAuthenticated) {
    return (
      <Navigate
        to="/login"
        replace
        state={{
          from: `${location.pathname}${location.search}`,
          message: "좌석 선택을 계속하려면 로그인해 주세요.",
        }}
      />
    );
  }

  return <Outlet />;
}
