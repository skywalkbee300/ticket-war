import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { useCallback, useContext, useEffect, useRef, useState } from "react";
import { AuthContext } from "@/features/auth/model/auth-context-store";
import { canAccessAdminDomain } from "@/features/auth/model/role-permissions";
import { guardRefundedTicket, hasAcceptedRefund, markRefundAccepted } from "@/features/ticket/model/refund-guard";
import { Link } from "react-router";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import { getRefundablePaymentsApi, paymentCancelApi } from "@/features/payment/api/payment-api";
import { getMyTicketsApi } from "@/features/ticket/api/ticket-api";
import { ticketMatchLabel, ticketSeatLabel, ticketTypeLabel } from "@/features/ticket/model/ticket-display";
import type { TicketSummary } from "@/features/ticket/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { Button, Card } from "@/shared/ui";
import { ConfirmRefundDialog } from "./ConfirmRefundDialog";
import { useResumeRefresh } from "@/shared/lib/use-resume-refresh";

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
  RETURNED: "선물 반환됨",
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
  return formatKoreaDateTime(parsed, { year: "numeric", month: "long", day: "numeric", weekday: "short", hour: "2-digit", minute: "2-digit" });
}

function toStatusLabel(status: string): string {
  return TICKET_STATUS_LABEL[status] ?? "상태 확인 필요";
}

function formatCurrency(value: number | null | undefined): string {
  if (typeof value !== "number") {
    return "-";
  }
  return `${value.toLocaleString()}원`;
}

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? "상태 확인 필요";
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
      return "받은 선물 대기";
    }
    if (ticket.canRevokeGift) {
      return "보낸 선물 수락 대기";
    }
    return "선물 수락 대기";
  }
  if (ticket.gifted) {
    return "선물 받은 티켓";
  }
  if (ticket.giftStatus === "NONE") {
    return null;
  }
  return GIFT_STATUS_LABEL[ticket.giftStatus] ?? ticket.giftStatus;
}

function shouldShowBookingChannel(ticket: TicketSummary): boolean {
  return Boolean(ticket.bookingChannel && ticket.bookingChannel !== "ONLINE");
}

function ticketActionLabel(ticket: TicketSummary): string {
  if (ticket.status !== "ISSUED" || ticket.gameStatus !== "SCHEDULED" || ticket.giftStatus === "PENDING") return "상세 보기";
  if (ticket.deliveryMethod === "MOBILE_QR") return ticket.qrToken ? "입장 QR 보기" : "발권 상태 확인";
  return "수령 정보 보기";
}

export function MyTicketsPage() {
  const auth = useContext(AuthContext);
  const [tickets, setTickets] = useState<TicketSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);
  const [refundWarning, setRefundWarning] = useState<string | null>(null);
  const [refundTarget, setRefundTarget] = useState<TicketSummary | null>(null);
  const refundInFlight = useRef(false);
  const resumeVersion = useResumeRefresh(refundInFlight);
  const ticketLookup = useRef(0);
  const refundLookup = useRef(0);
  const invalidateLookups = useCallback(() => {
    ++ticketLookup.current;
    ++refundLookup.current;
  }, []);
  const [refundingPaymentRequestId, setRefundingPaymentRequestId] = useState<string | null>(null);
  const [refundablePaymentRequestIds, setRefundablePaymentRequestIds] = useState<Set<string>>(
    new Set()
  );

  const loadTickets = useCallback(async () => {
    const current = ++ticketLookup.current;
    const ticketResponse = await getMyTicketsApi();
    if (current === ticketLookup.current) setTickets(ticketResponse.tickets.map(guardRefundedTicket));
  }, []);

  const loadRefundability = useCallback(async () => {
    const current = ++refundLookup.current;
    try {
      const response = await getRefundablePaymentsApi();
      if (current !== refundLookup.current) return;
      setRefundablePaymentRequestIds(new Set(response.payments.map((item) => item.paymentRequestId).filter((id) => !hasAcceptedRefund(id))));
      setRefundWarning(null);
    } catch {
      if (current !== refundLookup.current) return;
      setRefundablePaymentRequestIds(new Set());
      setRefundWarning("환불 가능 여부를 확인하지 못했습니다. 티켓과 입장 QR은 계속 이용할 수 있습니다.");
    }
  }, []);

  useEffect(() => {
    let mounted = true;
    void loadRefundability();

    void (async () => {
      setLoading(true);
      setTickets([]);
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
      invalidateLookups();
    };
  }, [loadTickets, loadRefundability, resumeVersion, invalidateLookups]);

  const handleRefund = useCallback(
    async (ticket: TicketSummary) => {
      if (refundInFlight.current) {
        return;
      }
      refundInFlight.current = true;
      setRefundTarget(null);
      setRefundingPaymentRequestId(ticket.paymentRequestId);
      setErrorMessage(null);
      setNoticeMessage(null);

      try {
        await paymentCancelApi(ticket.paymentRequestId, { reason: "사용자 환불 요청" });
        markRefundAccepted(ticket.paymentRequestId);
        setTickets((previous) => previous.map(guardRefundedTicket));
        setNoticeMessage("취소/환불 요청을 처리했습니다. 티켓 상태 반영 전까지 입장 QR과 선물 기능은 사용할 수 없습니다.");
        setRefundablePaymentRequestIds((previous) => new Set([...previous].filter((id) => id !== ticket.paymentRequestId)));
        const results = await Promise.allSettled([loadTickets(), loadRefundability()]);
        if (results[0].status === "rejected") setErrorMessage("취소/환불은 완료했지만 최신 티켓 내역을 불러오지 못했습니다. 내역을 다시 확인해 주세요.");
      } catch (error) {
        setErrorMessage(getRefundErrorMessage(error));
      } finally {
        refundInFlight.current = false;
        setRefundingPaymentRequestId(null);
      }
    },
    [loadTickets, loadRefundability]
  );

  return (
    <main className="app-shell">
      <NoticeBanner screen="TICKET" />

      <header className="mb-8">
        <h1 className="section-title">내 티켓</h1>
        <p className="section-desc">경기와 좌석을 확인하고 입장 QR을 열어보세요.</p>
      </header>

      <div className="mb-6 flex flex-wrap gap-3">
        <Link to="/bookings" className="text-sm font-semibold text-ink-600 underline underline-offset-4">내 예매</Link>
        {canAccessAdminDomain(auth?.role ?? null, "GATE") ? <Link to="/admin/tickets/check-in">
          <Button type="button" variant="ghost">
            검표 콘솔(관리자)
          </Button>
        </Link> : null}
      </div>

      <Card title="티켓 목록">
        {loading ? <p className="text-sm text-ink-700">티켓 목록을 불러오는 중입니다...</p> : null}
        {noticeMessage ? <p className="text-sm text-blue-700">{noticeMessage}</p> : null}
        {errorMessage ? <div role="alert" className="mb-4 text-sm text-red-600"><p>{errorMessage}</p><Button type="button" variant="ghost" className="mt-3" onClick={() => { setLoading(true); void loadTickets().then(() => setErrorMessage(null)).catch(() => setErrorMessage("티켓 내역을 불러오지 못했습니다.")).finally(() => setLoading(false)); }}>티켓 다시 불러오기</Button></div> : null}
        {refundWarning ? <div role="status" className="my-4 rounded-xl bg-amber-50 p-4 text-sm leading-6 text-amber-900"><p>{refundWarning}</p><Button type="button" variant="ghost" className="mt-3" onClick={() => void loadRefundability()}>환불 가능 여부 다시 확인</Button></div> : null}

        {!loading && !errorMessage && tickets.length === 0 ? (
          <p className="text-sm text-ink-700">현재 발권된 티켓이 없습니다.</p>
        ) : null}

        {!loading && tickets.length > 0 ? (
          <ul className="space-y-3">
            {tickets.map((ticket) => (
              <li key={ticket.ticketNumber} className="ticket-pass">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <p className="text-xl font-black tracking-tight text-ink-900">
                      {ticketMatchLabel(ticket)}
                    </p>
                    <p className="text-xs text-ink-700">
                      {ticket.stadiumName || "경기장 정보 확인 필요"} · {ticket.startsAt ? formatDateTime(ticket.startsAt) : "일정 정보 확인 필요"}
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
                    <p className="mt-4 text-base font-bold text-ink-900">
                      {ticketSeatLabel(ticket)}
                    </p>
                  </div>
                  <span className="rounded-full border border-line-200 bg-white px-2 py-1 text-xs font-medium text-ink-700">
                    {hasAcceptedRefund(ticket.paymentRequestId) && ticket.status !== "CANCELLED" ? "취소 처리 중" : toStatusLabel(ticket.status)}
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
                      {ticket.bookingChannelLabel ?? "기타 발급"}
                    </p>
                    {ticket.bookingChannelGuide ? (
                      <p className="mt-1">{ticket.bookingChannelGuide}</p>
                    ) : null}
                  </div>
                ) : null}
                <p className="mt-2 text-sm text-ink-600">{ticket.deliveryMethodLabel}</p>
                <details className="mt-4 text-xs text-ink-600"><summary className="cursor-pointer font-semibold">예매 상세</summary>
                <div className="mt-3 space-y-2 rounded-lg bg-surface-50 p-4 text-xs text-ink-700">
                  <p>{ticket.deliveryMethodGuide}</p>
                  <p className="font-semibold text-ink-900">
                    권종 {ticketTypeLabel(ticket.ticketType)} · 결제 금액 {formatCurrency(ticket.priceSnapshot)}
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
                </details>
                {ticket.giftMessage ? (
                  <p className="mt-2 rounded-xl border border-brand-100 bg-white px-3 py-2 text-xs text-ink-700">
                    선물 메시지: {ticket.giftMessage}
                  </p>
                ) : null}

                <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">

                    {refundablePaymentRequestIds.has(ticket.paymentRequestId) ? (
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() => setRefundTarget(ticket)}
                        disabled={refundingPaymentRequestId !== null}
                      >
                        {refundingPaymentRequestId === ticket.paymentRequestId
                          ? "환불 처리 중..."
                          : "취소/환불"}
                      </Button>
                    ) : null}
                  </div>
                  <Link to={`/tickets/${encodeURIComponent(ticket.ticketNumber)}`} className="ticket-pass-action">
                    {ticketActionLabel(ticket)}
                  </Link>
                </div>
              </li>
            ))}
          </ul>
        ) : null}
      </Card>
      {refundTarget ? <ConfirmRefundDialog tickets={tickets.filter((ticket) => ticket.paymentRequestId === refundTarget.paymentRequestId)} onClose={() => setRefundTarget(null)} onConfirm={() => void handleRefund(refundTarget)} /> : null}
    </main>
  );
}
