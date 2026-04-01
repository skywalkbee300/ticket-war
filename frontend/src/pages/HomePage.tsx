import { useEffect, useState } from "react";
import { secureProbeApi } from "@/features/auth/api/secure-probe-api";
import { useAuth } from "@/features/auth/model";
import { ApiError } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

export function HomePage() {
  const { isAuthenticated, logout } = useAuth();
  const [probeMessage, setProbeMessage] = useState<string>("확인 전");
  const [probeError, setProbeError] = useState<string | null>(null);

  useEffect(() => {
    let mounted = true;
    void (async () => {
      try {
        const response = await secureProbeApi();
        if (mounted) {
          setProbeMessage(response.message);
          setProbeError(null);
        }
      } catch (error) {
        if (!mounted) return;
        if (error instanceof ApiError) {
          setProbeError(error.detail ?? error.message);
        } else {
          setProbeError("보호 API 호출 중 오류가 발생했습니다.");
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, []);

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">ticket-war</p>
        <h1 className="section-title mt-3">인증 상태 홈</h1>
        <p className="section-desc">로그인 상태와 보호 API 호출 결과를 확인하는 임시 화면입니다.</p>
      </header>

      <section className="grid gap-4 md:grid-cols-2">
        <Card title="인증 상태" description="AuthProvider의 인증 상태를 확인합니다.">
          <p className="text-sm text-ink-900">
            현재 상태: {isAuthenticated ? "로그인됨" : "로그아웃됨"}
          </p>
          <Button type="button" variant="ghost" className="mt-4" onClick={() => void logout()}>
            로그아웃
          </Button>
        </Card>

        <Card title="보호 API 점검" description="GET /api/v1/secure/probe 호출 결과입니다.">
          <p className="text-sm text-ink-900">응답: {probeMessage}</p>
          {probeError ? <p className="mt-2 text-xs text-red-600">{probeError}</p> : null}
        </Card>
      </section>
    </main>
  );
}

