import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  adminVerifyTicketApi,
  getAdminTicketCheckInStatsApi,
} from "@/features/ticket/api/ticket-api";
import type {
  AdminTicketCheckInStatsResponse,
  TicketVerifyResponse,
} from "@/features/ticket/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

type CheckInHistoryItem =
  | { type: "SUCCESS"; response: TicketVerifyResponse; message: string }
  | { type: "FAIL"; ticketNumber: string | null; message: string; checkedAt: string };

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return parsed.toLocaleString();
}

function toVerifyStatusLabel(status: string): string {
  switch (status) {
    case "CHECKED_IN":
      return "검표 완료";
    case "ISSUED":
      return "발권 완료";
    case "CANCELLED":
      return "취소됨";
    default:
      return status;
  }
}

export function TicketCheckInPage() {
  const [qrToken, setQrToken] = useState("");
  const [gate, setGate] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [result, setResult] = useState<TicketVerifyResponse | null>(null);
  const [history, setHistory] = useState<CheckInHistoryItem[]>([]);
  const [stats, setStats] = useState<AdminTicketCheckInStatsResponse | null>(null);
  const [statsErrorMessage, setStatsErrorMessage] = useState<string | null>(null);

  const loadStats = useCallback(async () => {
    setStatsErrorMessage(null);
    try {
      const response = await getAdminTicketCheckInStatsApi();
      setStats(response);
    } catch (error) {
      setStatsErrorMessage(getApiErrorMessage(error, "검표 통계를 불러오지 못했습니다."));
    }
  }, []);

  useEffect(() => {
    void loadStats();
  }, [loadStats]);

  const handleSubmit = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const trimmedToken = qrToken.trim();
      if (!trimmedToken) {
        setErrorMessage("QR 토큰을 입력해 주세요.");
        return;
      }

      setSubmitting(true);
      setErrorMessage(null);
      setResult(null);

      try {
        const response = await adminVerifyTicketApi({
          qrToken: trimmedToken,
          ...(gate.trim() ? { gate: gate.trim() } : {}),
        });
        setResult(response);
        setHistory((prev) =>
          [
            {
              type: "SUCCESS",
              response,
              message: "검표가 완료되었습니다.",
            } satisfies CheckInHistoryItem,
            ...prev,
          ].slice(0, 8)
        );
        setQrToken("");
        void loadStats();
      } catch (error) {
        const message = getApiErrorMessage(error, "검표 처리 중 오류가 발생했습니다.");
        setErrorMessage(message);
        setHistory((prev) =>
          [
            {
              type: "FAIL",
              ticketNumber: null,
              message,
              checkedAt: new Date().toISOString(),
            } satisfies CheckInHistoryItem,
            ...prev,
          ].slice(0, 8)
        );
        void loadStats();
      } finally {
        setSubmitting(false);
      }
    },
    [gate, loadStats, qrToken]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">admin</p>
        <h1 className="section-title mt-3">티켓 검표 콘솔</h1>
        <p className="section-desc">QR 토큰 서명을 검증하고 티켓을 검표 처리합니다.</p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/admin/games">
          <Button type="button" variant="ghost">
            경기/좌석 운영 관리
          </Button>
        </Link>
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">
            운영 콘솔
          </Button>
        </Link>
        <Link to="/admin/traffic-security">
          <Button type="button" variant="ghost">
            입장/보안/트래픽 방어
          </Button>
        </Link>
        <Link to="/tickets">
          <Button type="button" variant="ghost">
            내 티켓
          </Button>
        </Link>
        <Button type="button" variant="ghost" onClick={() => void loadStats()}>
          검표 통계 새로고침
        </Button>
      </div>

      <section className="mb-6 grid gap-4 md:grid-cols-4">
        <Card title="총 검표" description="최근 24시간 기본 집계">
          <p className="text-3xl font-bold text-ink-900">{stats?.totalCount ?? 0}</p>
          <p className="mt-1 text-xs text-ink-600">
            조회 범위: {formatDateTime(stats?.from ?? null)} ~ {formatDateTime(stats?.to ?? null)}
          </p>
        </Card>
        <Card title="성공" description="정상 입장 처리">
          <p className="text-3xl font-bold text-emerald-700">{stats?.successCount ?? 0}</p>
        </Card>
        <Card title="실패" description="유효하지 않은 QR/취소 티켓">
          <p className="text-3xl font-bold text-red-700">{stats?.failureCount ?? 0}</p>
        </Card>
        <Card title="중복 검표" description="이미 입장 처리된 티켓">
          <p className="text-3xl font-bold text-amber-700">{stats?.duplicateCount ?? 0}</p>
        </Card>
      </section>

      {statsErrorMessage ? <p className="mb-4 text-sm text-red-600">{statsErrorMessage}</p> : null}

      <section className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_minmax(0,420px)]">
        <Card title="검표 입력" description="QR 토큰을 붙여넣거나 스캐너 입력값을 제출하세요.">
          <form className="space-y-3" onSubmit={handleSubmit}>
            <FormField label="QR 토큰" htmlFor="qrToken" error={errorMessage}>
              <textarea
                id="qrToken"
                value={qrToken}
                onChange={(event) => {
                  setQrToken(event.target.value);
                  setErrorMessage(null);
                }}
                className="min-h-28 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                placeholder="ticket-qr-token-example"
              />
            </FormField>

            <FormField label="게이트 (선택)" htmlFor="gate" helperText="예: GATE-A">
              <Input
                id="gate"
                value={gate}
                onChange={(event) => {
                  setGate(event.target.value);
                }}
                placeholder="GATE-A"
              />
            </FormField>

            <Button type="submit" disabled={submitting}>
              {submitting ? "검증 중..." : "검표 처리"}
            </Button>
            <Button
              type="button"
              variant="ghost"
              onClick={() => {
                setQrToken("");
                setErrorMessage(null);
                setResult(null);
              }}
            >
              입력 초기화
            </Button>
          </form>
        </Card>

        <Card title="검표 결과" description="마지막 처리 결과와 최근 5건 이력을 보여줍니다.">
          {result ? (
            <ul className="mb-4 rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-ink-700">
              <li className="mb-2 font-semibold text-emerald-800">검표 성공</li>
              <li>
                <span className="font-medium text-ink-900">티켓 번호:</span> {result.ticketNumber}
              </li>
              <li>
                <span className="font-medium text-ink-900">상태:</span>{" "}
                {toVerifyStatusLabel(result.status)}
              </li>
              <li>
                <span className="font-medium text-ink-900">게이트:</span> {result.gate ?? "-"}
              </li>
              <li>
                <span className="font-medium text-ink-900">검표 시각:</span>{" "}
                {formatDateTime(result.checkedInAt)}
              </li>
            </ul>
          ) : (
            <div className="mb-4 rounded-xl border border-line-200 bg-slate-50 p-3">
              <p className="text-sm text-ink-700">아직 검표 결과가 없습니다.</p>
              <p className="mt-1 text-xs text-ink-600">
                QR이 이미 사용됨/취소됨/유효하지 않음 상태라면 실패 메시지가 이곳과 최근 이력에
                표시됩니다.
              </p>
            </div>
          )}

          {history.length > 0 ? (
            <ul className="space-y-2">
              {history.map((item, index) => (
                <li
                  key={`${item.type}-${index}`}
                  className={`rounded-lg border p-3 text-xs ${
                    item.type === "SUCCESS"
                      ? "border-emerald-100 bg-white text-ink-700"
                      : "border-red-100 bg-red-50 text-red-800"
                  }`}
                >
                  {item.type === "SUCCESS" ? (
                    <>
                      <p className="font-medium text-ink-900">{item.response.ticketNumber}</p>
                      <p>
                        status={toVerifyStatusLabel(item.response.status)} / gate=
                        {item.response.gate ?? "-"} / checkedInAt=
                        {formatDateTime(item.response.checkedInAt)}
                      </p>
                    </>
                  ) : (
                    <>
                      <p className="font-medium">검표 실패</p>
                      <p>{item.message}</p>
                      <p className="mt-1 text-red-700">시각={formatDateTime(item.checkedAt)}</p>
                    </>
                  )}
                </li>
              ))}
            </ul>
          ) : null}
        </Card>
      </section>

      <section className="mt-6 grid gap-4 lg:grid-cols-2">
        <Card title="게이트별 검표 현황" description="게이트별 성공/실패/중복 검표 추이를 확인합니다.">
          {stats && stats.gateStats.length > 0 ? (
            <div className="space-y-2">
              {stats.gateStats.map((item) => (
                <div
                  key={item.gate}
                  className="rounded-xl border border-line-200 bg-white p-3 text-sm text-ink-700"
                >
                  <p className="font-semibold text-ink-900">{item.gate}</p>
                  <p>
                    총 {item.totalCount}건 / 성공 {item.successCount} / 실패{" "}
                    {item.failureCount} / 중복 {item.duplicateCount}
                  </p>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-sm text-ink-600">아직 게이트별 검표 데이터가 없습니다.</p>
          )}
        </Card>

        <Card title="최근 검표 실패" description="현장 이슈 대응을 위해 최근 실패 사유를 보여줍니다.">
          {stats && stats.recentFailures.length > 0 ? (
            <ul className="space-y-2">
              {stats.recentFailures.map((item) => (
                <li
                  key={`${item.eventId}-${item.checkedAt}`}
                  className="rounded-xl border border-red-100 bg-red-50 p-3 text-xs text-red-800"
                >
                  <p className="font-semibold">
                    {item.failureCode ?? "CHECK_IN_FAILED"} · {item.gate ?? "UNKNOWN"}
                  </p>
                  <p>{item.message ?? "실패 메시지가 없습니다."}</p>
                  <p className="mt-1">시각={formatDateTime(item.checkedAt)}</p>
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-sm text-ink-600">최근 검표 실패 이력이 없습니다.</p>
          )}
        </Card>
      </section>
    </main>
  );
}
