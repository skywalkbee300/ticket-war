import { Button, Card } from "../shared/ui";
import { useAuth } from "../features/auth/model";

export function HomePage() {
  const { isAuthenticated, logout } = useAuth();

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">ticket-war</p>
        <h1 className="section-title mt-3">인증 상태 홈</h1>
        <p className="section-desc">로그인 상태를 기반으로 보호 라우트 접근을 확인하는 임시 화면입니다.</p>
      </header>

      <Card title="인증 상태" description="AuthProvider의 인증 상태를 화면에서 확인할 수 있습니다.">
        <div className="flex items-center justify-between gap-3">
          <p className="text-sm text-ink-900">
            현재 상태: {isAuthenticated ? "로그인됨" : "로그아웃됨"}
          </p>
          <Button type="button" variant="ghost" onClick={() => void logout()}>
            로그아웃
          </Button>
        </div>
      </Card>
    </main>
  );
}

