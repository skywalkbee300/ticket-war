import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useParams } from "react-router";
import { getRefundablePaymentsApi, paymentCancelApi } from "@/features/payment/api/payment-api";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import { getMyTicketApi } from "@/features/ticket/api/ticket-api";
import type { TicketSummary } from "@/features/ticket/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const TICKET_STATUS_LABEL: Record<string, string> = {
  ISSUED: "발권 완료",
  CHECKED_IN: "검표 완료",
  CANCELLED: "취소됨",
};

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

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

function toStatusLabel(status: string): string {
  return TICKET_STATUS_LABEL[status] ?? status;
}

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

export function TicketDetailPage() {
  const { ticketNumber: rawTicketNumber } = useParams<{ ticketNumber: string }>();
  const ticketNumber = useMemo(
    () => (rawTicketNumber ? decodeURIComponent(rawTicketNumber) : null),
    [rawTicketNumber]
  );

  const [ticket, setTicket] = useState<TicketSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);
  const [copyMessage, setCopyMessage] = useState<string | null>(null);
  const [isRefundable, setIsRefundable] = useState(false);
  const [refundLoading, setRefundLoading] = useState(false);

  useEffect(() => {
    let mounted = true;

    if (!ticketNumber) {
      setErrorMessage("티켓 번호가 없습니다.");
      setLoading(false);
      return () => {
        mounted = false;
      };
    }

    void (async () => {
      setLoading(true);
      try {
        const [ticketResponse, refundableResponse] = await Promise.all([
          getMyTicketApi(ticketNumber),
          getRefundablePaymentsApi(),
        ]);
        if (!mounted) {
          return;
        }
        setTicket(ticketResponse);
        setIsRefundable(
          refundableResponse.payments.some(
            (item) => item.paymentRequestId === ticketResponse.paymentRequestId
          )
        );
        setErrorMessage(null);
      } catch (error) {
        if (!mounted) {
          return;
        }
        setErrorMessage(getApiErrorMessage(error, "티켓 상세 조회 중 오류가 발생했습니다."));
      } finally {
        if (mounted) {
          setLoading(false);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, [ticketNumber]);

  const handleCopyQrToken = useCallback(async () => {
    if (!ticket?.qrToken) {
      return;
    }

    try {
      await navigator.clipboard.writeText(ticket.qrToken);
      setCopyMessage("QR 토큰을 복사했습니다.");
    } catch {
      setCopyMessage("복사에 실패했습니다. 직접 선택 후 복사해 주세요.");
    }
  }, [ticket?.qrToken]);

  const handleRefund = useCallback(async () => {
    if (!ticket || refundLoading) {
      return;
    }
    setRefundLoading(true);
    setErrorMessage(null);
    setNoticeMessage(null);

    try {
      await paymentCancelApi(ticket.paymentRequestId, { reason: "사용자 환불 요청" });
      const refreshed = await getMyTicketApi(ticket.ticketNumber);
      const refundableResponse = await getRefundablePaymentsApi();
      setTicket(refreshed);
      setIsRefundable(
        refundableResponse.payments.some((item) => item.paymentRequestId === refreshed.paymentRequestId)
      );
      setNoticeMessage(`좌석 ${refreshed.seatNumber}번 취소/환불을 완료했습니다.`);
    } catch (error) {
      setErrorMessage(getRefundErrorMessage(error));
    } finally {
      setRefundLoading(false);
    }
  }, [refundLoading, ticket]);

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">ticket</p>
        <h1 className="section-title mt-3">티켓 상세</h1>
        <p className="section-desc">티켓 상태와 검표용 QR 토큰 정보를 확인합니다.</p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/tickets">
          <Button type="button" variant="ghost">
            내 티켓 목록
          </Button>
        </Link>
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
      </div>

      <section className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_minmax(0,380px)]">
        <Card title="티켓 정보" description="경기/좌석/검표 상태를 표시합니다.">
          {loading ? <p className="text-sm text-ink-700">티켓 정보를 불러오는 중입니다...</p> : null}
          {noticeMessage ? <p className="text-sm text-blue-700">{noticeMessage}</p> : null}
          {errorMessage ? <p className="text-sm text-red-600">{errorMessage}</p> : null}

          {!loading && !errorMessage && ticket ? (
            <ul className="space-y-2 text-sm text-ink-700">
              <li>
                <span className="font-medium text-ink-900">티켓 번호:</span> {ticket.ticketNumber}
              </li>
              <li>
                <span className="font-medium text-ink-900">결제 요청 ID:</span> {ticket.paymentRequestId}
              </li>
              <li>
                <span className="font-medium text-ink-900">경기:</span> {ticket.homeTeam} vs {ticket.awayTeam}
              </li>
              <li>
                <span className="font-medium text-ink-900">경기장:</span> {ticket.stadiumName}
              </li>
              <li>
                <span className="font-medium text-ink-900">시작 시각:</span> {formatDateTime(ticket.startsAt)}
              </li>
              <li>
                <span className="font-medium text-ink-900">경기 상태:</span>{" "}
                {toGameStatusLabel(ticket.gameStatus)}
                {ticket.gameStatusReason ? ` · ${ticket.gameStatusReason}` : ""}
              </li>
              <li>
                <span className="font-medium text-ink-900">좌석:</span> {ticket.section}-{ticket.rowLabel}-
                {ticket.seatNumber}
              </li>
              <li>
                <span className="font-medium text-ink-900">상태:</span> {toStatusLabel(ticket.status)}
              </li>
              <li>
                <span className="font-medium text-ink-900">발권 시각:</span> {formatDateTime(ticket.issuedAt)}
              </li>
              <li>
                <span className="font-medium text-ink-900">검표 시각:</span> {formatDateTime(ticket.checkedInAt)}
              </li>
            </ul>
          ) : null}

          {!loading && !errorMessage && ticket && isRefundable ? (
            <div className="mt-4">
              <Button type="button" variant="ghost" onClick={() => void handleRefund()} disabled={refundLoading}>
                {refundLoading ? "환불 처리 중..." : "취소/환불"}
              </Button>
            </div>
          ) : null}
        </Card>

        <Card title="검표용 QR 토큰" description="검표 화면에서 이 토큰(QR 데이터)을 제출해 검증합니다.">
          {!loading && !errorMessage && ticket ? (
            <>
              {ticket.qrToken ? (
                <>
                  <textarea
                    readOnly
                    value={ticket.qrToken}
                    className="min-h-36 w-full rounded-xl border border-line-200 bg-slate-50 px-3 py-2 text-xs text-ink-900 outline-none"
                  />
                  <div className="mt-3 flex items-center gap-2">
                    <Button type="button" onClick={() => void handleCopyQrToken()}>
                      QR 토큰 복사
                    </Button>
                    {copyMessage ? <p className="text-xs text-ink-700">{copyMessage}</p> : null}
                  </div>
                </>
              ) : (
                <p className="text-sm text-ink-700">
                  현재 상태에서는 QR 토큰이 없습니다. (취소/검표 완료 티켓일 수 있습니다.)
                </p>
              )}
            </>
          ) : null}
        </Card>
      </section>
    </main>
  );
}
