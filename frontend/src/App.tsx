import { Button } from "./shared/ui/Button";
import { Card } from "./shared/ui/Card";

function App() {
  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">ticket-war</p>
        <h1 className="section-title mt-3">프론트 인증 연동 준비 완료</h1>
        <p className="section-desc">
          React 19.2 + Vite + Tailwind v4 기반으로 공통 UI/설정 구조를 정리했습니다.
        </p>
      </header>

      <section className="grid gap-4 md:grid-cols-2">
        <Card
          title="공통 API 클라이언트"
          description="shared/api에 fetch 기반 클라이언트와 ProblemDetail 에러 파서를 구성했습니다."
        />
        <Card
          title="공통 UI 컴포넌트"
          description="shared/ui에 Button/Card를 만들어 인증/좌석 화면에서 재사용할 수 있게 했습니다."
        >
          <div className="flex gap-2">
            <Button type="button">Primary</Button>
            <Button type="button" variant="ghost">
              Ghost
            </Button>
          </div>
        </Card>
      </section>
    </main>
  );
}

export default App;

