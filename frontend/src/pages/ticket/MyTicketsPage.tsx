import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import { getRefundablePaymentsApi, paymentCancelApi } from "@/features/payment/api/payment-api";
import { getMyTicketsApi } from "@/features/ticket/api/ticket-api";
import type { TicketSummary } from "@/features/ticket/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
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

const GIFT_STATUS_LABEL: Record<string, string> = {
  PENDING: "선물 수락 대기",
  ACCEPTED: "선물 수락 완료",
  DECLINED: "선물 거절됨",
  REVOKED: "선물 회수됨",
  EXPIRED: "선물 만료됨",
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

function formatCurrency(value: number | null | undefined): string {
  if (typeof value !== "number") {
    return "-";
  }
  return `${value.toLocaleString()}원`;
}

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

function toGameStatusGuide(ticket: TicketSummary): string | null {
  if (ticket.gameStatus === "CANCELED") {
    return "경기 취소 안내가 발송될 수 있습니다. 취소/환불 처리 결과는 내 알림에서 함께 확인해주세요.";
  }
  if (ticket.gameStatus === "POSTPONED") {
    return "경기 일정이 변경되었습니다. 변경된 경기 시각 기준으로 입장/환불 가능 여부를 확인해주세요.";
  }
  return null;
}

function toGiftBadge(ticket: TicketSummary): string | null {
  if (ticket.giftStatus === "PENDING") {
    if (ticket.canAcceptGift || ticket.canDeclineGift) {
      return `받은 선물 대기 · 보낸 사용자 #${ticket.giftedFromUserId ?? "-"}`;
    }
    if (ticket.canRevokeGift) {
      return `보낸 선물 수락 대기 · 받는 사용자 #${ticket.giftedToUserId ?? "-"}`;
    }
    return "선물 수락 대기";
  }
  if (ticket.gifted) {
    return `선물 받은 티켓 · 보낸 사용자 #${ticket.giftedFromUserId ?? "-"}`;
  }
  if (ticket.giftStatus === "NONE") {
    return null;
  }
  return GIFT_STATUS_LABEL[ticket.giftStatus] ?? ticket.giftStatus;
}

function shouldShowBookingChannel(ticket: TicketSummary): boolean {
  return Boolean(ticket.bookingChannel && ticket.bookingChannel !== "ONLINE");
}

export function MyTicketsPage() {
  const [tickets, setTickets] = useState<TicketSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);
  const [refundingPaymentRequestId, setRefundingPaymentRequestId] = useState<string | null>(null);
  const [refundablePaymentRequestIds, setRefundablePaymentRequestIds] = useState<Set<string>>(
    new Set()
  );

  const loadTickets = useCallback(async () => {
    const [ticketResponse, refundableResponse] = await Promise.all([
      getMyTicketsApi(),
      getRefundablePaymentsApi(),
    ]);
    setTickets(ticketResponse.tickets);
    setRefundablePaymentRequestIds(new Set(refundableResponse.payments.map((item) => item.paymentRequestId)));
  }, []);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      setLoading(true);
      try {
        await loadTickets();
        if (!mounted) {
          return;
        }
        setErrorMessage(null);
      } catch (error) {
        if (!mounted) {
          return;
        }
        setErrorMessage(getApiErrorMessage(error, "티켓 목록 조회 중 오류가 발생했습니다."));
      } finally {
        if (mounted) {
          setLoading(false);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, [loadTickets]);

  const handleRefund = useCallback(
    async (ticket: TicketSummary) => {
      if (refundingPaymentRequestId !== null) {
        return;
      }
      setRefundingPaymentRequestId(ticket.paymentRequestId);
      setErrorMessage(null);
      setNoticeMessage(null);

      try {
        await paymentCancelApi(ticket.paymentRequestId, { reason: "사용자 환불 요청" });
        setNoticeMessage(`좌석 ${ticket.seatNumber}번 취소/환불을 완료했습니다.`);
        await loadTickets();
      } catch (error) {
        setErrorMessage(getRefundErrorMessage(error));
      } finally {
        setRefundingPaymentRequestId(null);
      }
    },
    [loadTickets, refundingPaymentRequestId]
  );

  return (
    <main className="app-shell">
      <NoticeBanner screen="TICKET" />

      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">ticket</p>
        <h1 className="section-title mt-3">내 티켓</h1>
        <p className="section-desc">결제 완료 후 발권된 티켓과 검표 상태를 확인합니다.</p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/bookings">
          <Button type="button" variant="ghost">
            마이 예매
          </Button>
        </Link>
        <Link to="/notifications">
          <Button type="button" variant="ghost">
            내 알림
          </Button>
        </Link>
        <Link to="/admin/tickets/check-in">
          <Button type="button" variant="ghost">
            검표 콘솔(관리자)
          </Button>
        </Link>
      </div>

      <Card title="티켓 목록" description="티켓을 선택하면 상세 정보와 입장 QR을 확인할 수 있습니다.">
        {loading ? <p className="text-sm text-ink-700">티켓 목록을 불러오는 중입니다...</p> : null}
        {noticeMessage ? <p className="text-sm text-blue-700">{noticeMessage}</p> : null}
        {errorMessage ? <p className="text-sm text-red-600">{errorMessage}</p> : null}

        {!loading && !errorMessage && tickets.length === 0 ? (
          <p className="text-sm text-ink-700">현재 발권된 티켓이 없습니다.</p>
        ) : null}

        {!loading && !errorMessage && tickets.length > 0 ? (
          <ul className="space-y-3">
            {tickets.map((ticket) => (
              <li key={ticket.ticketNumber} className="rounded-xl border border-line-200 bg-slate-50 p-4">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <p className="text-sm font-semibold text-ink-900">
                      {ticket.homeTeam} vs {ticket.awayTeam}
                    </p>
                    <p className="text-xs text-ink-700">
                      {ticket.stadiumName} | {formatDateTime(ticket.startsAt)}
                    </p>
                    {ticket.gameStatus !== "SCHEDULED" ? (
                      <p className="mt-1 text-xs font-semibold text-amber-700">
                        경기 상태: {toGameStatusLabel(ticket.gameStatus)}
                        {ticket.gameStatusReason ? ` · ${ticket.gameStatusReason}` : ""}
                      </p>
                    ) : null}
                    {toGameStatusGuide(ticket) ? (
                      <p className="mt-1 text-xs text-amber-700">{toGameStatusGuide(ticket)}</p>
                    ) : null}
                    <p className="mt-1 text-xs text-ink-700">
                      좌석: {ticket.section}-{ticket.rowLabel}-{ticket.seatNumber}
                    </p>
                  </div>
                  <span className="rounded-full border border-line-200 bg-white px-2 py-1 text-xs font-medium text-ink-700">
                    {toStatusLabel(ticket.status)}
                  </span>
                </div>
                {toGiftBadge(ticket) ? (
                  <p className="mt-2 w-fit rounded-full bg-brand-50 px-3 py-1 text-xs font-semibold text-brand-700">
                    {toGiftBadge(ticket)}
                  </p>
                ) : null}
                {shouldShowBookingChannel(ticket) ? (
                  <div className="mt-2 rounded-xl border border-brand-100 bg-white px-3 py-2 text-xs text-ink-700">
                    <p className="font-semibold text-brand-700">
                      {ticket.bookingChannelLabel ?? ticket.bookingChannel}
                    </p>
                    {ticket.bookingChannelGuide ? (
                      <p className="mt-1">{ticket.bookingChannelGuide}</p>
                    ) : null}
                  </div>
                ) : null}
                <div className="mt-2 rounded-xl border border-line-200 bg-white px-3 py-2 text-xs text-ink-700">
                  <p className="font-semibold text-ink-900">{ticket.deliveryMethodLabel}</p>
                  <p className="mt-1">{ticket.deliveryMethodGuide}</p>
                </div>
                <div className="mt-2 rounded-xl border border-line-200 bg-white px-3 py-2 text-xs text-ink-700">
                  <p className="font-semibold text-ink-900">
                    권종 {ticket.ticketType ?? "ADULT"} · 결제 금액 {formatCurrency(ticket.priceSnapshot)}
                  </p>
                  {ticket.discountAmountSnapshot && ticket.discountAmountSnapshot > 0 ? (
                    <p className="mt-1">
                      총 할인 {formatCurrency(ticket.discountAmountSnapshot)}
                      {ticket.promotionCode
                        ? ` · 쿠폰 ${ticket.promotionCode} (${formatCurrency(ticket.promotionDiscountAmount)} 할인)`
                        : ""}
                    </p>
                  ) : null}
                </div>
                {ticket.giftMessage ? (
                  <p className="mt-2 rounded-xl border border-brand-100 bg-white px-3 py-2 text-xs text-ink-700">
                    선물 메시지: {ticket.giftMessage}
                  </p>
                ) : null}

                <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <p className="text-xs text-ink-600">티켓 번호: {ticket.ticketNumber}</p>
                    {refundablePaymentRequestIds.has(ticket.paymentRequestId) ? (
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() => void handleRefund(ticket)}
                        disabled={refundingPaymentRequestId !== null}
                      >
                        {refundingPaymentRequestId === ticket.paymentRequestId
                          ? "환불 처리 중..."
                          : "취소/환불"}
                      </Button>
                    ) : null}
                  </div>
                  <Link to={`/tickets/${encodeURIComponent(ticket.ticketNumber)}`} className="text-sm font-semibold text-brand-700">
                    상세 보기
                  </Link>
                </div>
              </li>
            ))}
          </ul>
        ) : null}
      </Card>
    </main>
  );
}
