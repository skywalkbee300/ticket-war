import { useCallback, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { adminVerifyTicketApi } from "@/features/ticket/api/ticket-api";
import type { TicketVerifyResponse } from "@/features/ticket/model/types";
import { ApiError, getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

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

function getVerifyErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "COMMON_FORBIDDEN":
        return "관리자 권한이 필요합니다.";
      case "TICKET_QR_INVALID":
        return "유효하지 않은 QR 토큰입니다.";
      case "TICKET_ALREADY_CHECKED_IN":
        return "이미 검표 완료된 티켓입니다.";
      case "TICKET_CANCELLED":
        return "취소된 티켓은 검표할 수 없습니다.";
      case "TICKET_NOT_FOUND":
        return "티켓을 찾을 수 없습니다.";
      default:
        return getApiErrorMessage(error, "검표 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "검표 처리 중 오류가 발생했습니다.");
}

export function TicketCheckInPage() {
  const [qrToken, setQrToken] = useState("");
  const [gate, setGate] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [result, setResult] = useState<TicketVerifyResponse | null>(null);
  const [history, setHistory] = useState<TicketVerifyResponse[]>([]);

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
        setHistory((prev) => [response, ...prev].slice(0, 5));
      } catch (error) {
        setErrorMessage(getVerifyErrorMessage(error));
      } finally {
        setSubmitting(false);
      }
    },
    [gate, qrToken]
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
        <Link to="/tickets">
          <Button type="button" variant="ghost">
            내 티켓
          </Button>
        </Link>
      </div>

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
          </form>
        </Card>

        <Card title="검표 결과" description="마지막 처리 결과와 최근 5건 이력을 보여줍니다.">
          {result ? (
            <ul className="mb-4 rounded-xl border border-line-200 bg-slate-50 p-3 text-sm text-ink-700">
              <li>
                <span className="font-medium text-ink-900">티켓 번호:</span> {result.ticketNumber}
              </li>
              <li>
                <span className="font-medium text-ink-900">상태:</span> {result.status}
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
            <p className="mb-4 text-sm text-ink-700">아직 검표 결과가 없습니다.</p>
          )}

          {history.length > 0 ? (
            <ul className="space-y-2">
              {history.map((item, index) => (
                <li key={`${item.ticketNumber}-${item.checkedInAt ?? "na"}-${index}`} className="rounded-lg border border-line-200 bg-white p-3 text-xs text-ink-700">
                  <p className="font-medium text-ink-900">{item.ticketNumber}</p>
                  <p>
                    status={item.status} / gate={item.gate ?? "-"} / checkedInAt=
                    {formatDateTime(item.checkedInAt)}
                  </p>
                </li>
              ))}
            </ul>
          ) : null}
        </Card>
      </section>
    </main>
  );
}
