import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useParams } from "react-router";
import { getRefundablePaymentsApi, paymentCancelApi } from "@/features/payment/api/payment-api";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import {
  acceptTicketGiftApi,
  declineTicketGiftApi,
  getMyTicketApi,
  giftTicketApi,
  revokeTicketGiftApi,
  returnTicketGiftApi,
} from "@/features/ticket/api/ticket-api";
import { ticketMatchLabel, ticketSeatLabel, ticketTypeLabel } from "@/features/ticket/model/ticket-display";
import type { TicketSummary } from "@/features/ticket/model/types";
import { TicketQrCode } from "@/features/ticket/ui/TicketQrCode";
import { getApiErrorMessage } from "@/shared/api";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { Button, FormField, Input } from "@/shared/ui";
import { ConfirmRefundDialog } from "./ConfirmRefundDialog";
import { guardRefundedTicket, hasAcceptedRefund, markRefundAccepted } from "@/features/ticket/model/refund-guard";
import { useResumeRefresh } from "@/shared/lib/use-resume-refresh";

type GiftAction = "REQUEST" | "ACCEPT" | "DECLINE" | "REVOKE" | "RETURN";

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
  NONE: "선물 없음",
  PENDING: "수락 대기",
  ACCEPTED: "수락 완료",
  DECLINED: "거절됨",
  REVOKED: "회수됨",
  RETURNED: "반환됨",
  EXPIRED: "만료됨",
};

function isMobileQrTicket(ticket: TicketSummary): boolean {
  return ticket.deliveryMethod === "MOBILE_QR";
}

function canUseMobileQrTicket(ticket: TicketSummary): boolean {
  return (
    isMobileQrTicket(ticket)
    && ticket.status === "ISSUED"
    && ticket.gameStatus !== "CANCELED"
    && ticket.giftStatus !== "PENDING"
    && Boolean(ticket.qrToken)
  );
}

function getTicketEntryGuide(ticket: TicketSummary): string {
  if (ticket.gameStatus === "CANCELED") {
    return "취소된 경기입니다. 입장 QR을 사용할 수 없습니다. 취소·환불 내역을 확인해 주세요.";
  }
  if (!isMobileQrTicket(ticket)) {
    return "이 티켓은 종이 티켓 수령/현장 판매 방식입니다. 모바일 입장 QR은 발급되지 않습니다.";
  }
  if (ticket.status === "CHECKED_IN") {
    return "이미 검표가 완료된 티켓입니다. 재입장 가능 여부는 현장 운영자에게 확인해 주세요.";
  }
  if (ticket.status === "CANCELLED") {
    return "취소/환불 처리된 티켓입니다. 입장 QR을 사용할 수 없습니다.";
  }
  if (ticket.giftStatus === "PENDING") {
    return "선물 수락 대기 중인 티켓입니다. 수락이 완료되면 소유자 화면에서 QR을 확인할 수 있습니다.";
  }
  return "현재 상태에서는 입장 QR이 없습니다. 선물 수락 전이거나 발권 상태가 변경되었을 수 있습니다.";
}

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return formatKoreaDateTime(parsed);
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

function toGiftStatusLabel(status: string): string {
  return GIFT_STATUS_LABEL[status] ?? "상태 확인 필요";
}

function getGiftGuide(ticket: TicketSummary): string {
  if (ticket.canAcceptGift || ticket.canDeclineGift) {
    return "받은 선물 요청입니다. 수락하면 티켓 소유권과 QR이 내 계정으로 이동합니다.";
  }
  if (ticket.canRevokeGift) {
    return "보낸 선물 요청이 수락 대기 중입니다. 수락 전까지는 요청을 회수할 수 있습니다.";
  }
  if (ticket.giftStatus === "ACCEPTED") {
    return "선물 수락이 완료된 티켓입니다.";
  }
  if (ticket.giftStatus === "RETURNED") {
    return "원래 보낸 사람에게 돌아간 티켓입니다. 다시 전달할 수 없습니다.";
  }
  if (ticket.giftStatus === "DECLINED") {
    return "선물 요청이 거절되어 소유권이 이동하지 않았습니다.";
  }
  if (ticket.giftStatus === "REVOKED") {
    return "보낸 사용자가 선물 요청을 회수했습니다.";
  }
  if (ticket.giftStatus === "EXPIRED") {
    return "선물 요청이 만료되어 소유권이 이동하지 않았습니다.";
  }
  return "수락 전까지는 소유권과 입장 QR이 받는 사용자에게 이동하지 않습니다.";
}

export function TicketDetailPage() {
  const { ticketNumber: rawTicketNumber } = useParams<{ ticketNumber: string }>();
  const ticketNumber = useMemo(
    () => (rawTicketNumber ? decodeURIComponent(rawTicketNumber) : null),
    [rawTicketNumber]
  );

  const [ticket, setTicket] = useState<TicketSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [reloadVersion, setReloadVersion] = useState(0);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);
  const [isRefundable, setIsRefundable] = useState(false);
  const [refundLoading, setRefundLoading] = useState(false);
  const [refundWarning, setRefundWarning] = useState<string | null>(null);
  const [confirmRefund, setConfirmRefund] = useState(false);
  const operationInFlight = useRef(false);
  const resumeVersion = useResumeRefresh(operationInFlight);
  const [giftRecipientEmail, setGiftRecipientEmail] = useState("");
  const [giftMessage, setGiftMessage] = useState("");
  const [giftActionLoading, setGiftActionLoading] = useState<GiftAction | null>(null);
  const [entryModeEnabled, setEntryModeEnabled] = useState(false);
  const [isOnline, setIsOnline] = useState(() =>
    typeof navigator === "undefined" ? true : navigator.onLine
  );

  useEffect(() => {
    const handleOnline = () => setIsOnline(true);
    const handleOffline = () => setIsOnline(false);
    window.addEventListener("online", handleOnline);
    window.addEventListener("offline", handleOffline);
    return () => {
      window.removeEventListener("online", handleOnline);
      window.removeEventListener("offline", handleOffline);
    };
  }, []);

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
      setErrorMessage(null);
      setTicket(null);
      setIsRefundable(false);
      setRefundWarning(null);
      const ticketRequest = getMyTicketApi(ticketNumber);
      void getRefundablePaymentsApi().then(async (response) => {
        try {
          const loaded = await ticketRequest;
          if (mounted) setIsRefundable(!hasAcceptedRefund(loaded.paymentRequestId) && response.payments.some((item) => item.paymentRequestId === loaded.paymentRequestId));
        } catch { /* Ticket loading owns this failure. */ }
      }, () => { if (mounted) setRefundWarning("환불 가능 여부를 확인하지 못했습니다. 입장 QR은 계속 확인할 수 있습니다."); });
      try {
        const ticketResponse = await ticketRequest;
        if (!mounted) {
          return;
        }
        setTicket(guardRefundedTicket(ticketResponse));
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
  }, [ticketNumber, resumeVersion, reloadVersion]);

  const handleRefund = useCallback(async () => {
    if (!ticket || operationInFlight.current) {
      return;
    }
    operationInFlight.current = true;
    setConfirmRefund(false);
    setRefundLoading(true);
    setErrorMessage(null);
    setNoticeMessage(null);

    try {
      await paymentCancelApi(ticket.paymentRequestId, { reason: "사용자 환불 요청" });
      markRefundAccepted(ticket.paymentRequestId);
      setIsRefundable(false);
      setTicket((current) => current ? guardRefundedTicket(current) : null);
      setNoticeMessage("취소/환불 요청을 처리했습니다. 티켓 상태 반영 전까지 입장 QR과 선물 기능은 사용할 수 없습니다.");
      try {
        setTicket(guardRefundedTicket(await getMyTicketApi(ticket.ticketNumber)));
      } catch { setErrorMessage("취소/환불 요청은 처리했지만 최신 티켓 상태를 불러오지 못했습니다. 내 티켓에서 다시 확인해 주세요."); }
    } catch (error) {
      setErrorMessage(getRefundErrorMessage(error));
    } finally {
      operationInFlight.current = false;
      setRefundLoading(false);
    }
  }, [ticket]);

  const canGiftTicket =
    ticket?.status === "ISSUED"
    && ticket.gameStatus !== "CANCELED"
    && isMobileQrTicket(ticket)
    && Boolean(ticket.qrToken)
    && !ticket.giftTransferUsed
    && !ticket.gifted
    && !["PENDING", "ACCEPTED", "RETURNED"].includes(ticket.giftStatus);
  const canDisplayMobileQr = ticket ? canUseMobileQrTicket(ticket) : false;
  const canShowMobileEntryPrep = ticket ? isMobileQrTicket(ticket) : false;

  const handleReturnGift = async () => {
    if (!ticket?.canReturnGift || operationInFlight.current || giftActionLoading !== null) return;
    if (!window.confirm("티켓을 원래 보낸 사람에게 돌려보낼까요? 반환 후 이 티켓의 입장 QR은 사용할 수 없습니다.")) return;
    operationInFlight.current = true;
    setGiftActionLoading("RETURN");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      await returnTicketGiftApi(ticket.ticketNumber);
      setTicket(null);
      setIsRefundable(false);
      setNoticeMessage("티켓을 원래 보낸 사람에게 반환했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓을 반환하지 못했습니다. 티켓 상태를 다시 확인해 주세요."));
    } finally {
      operationInFlight.current = false;
      setGiftActionLoading(null);
    }
  };

  const handleGiftTicket = useCallback(async () => {
    if (!ticket || operationInFlight.current || giftActionLoading !== null) {
      return;
    }
    const recipientEmail = giftRecipientEmail.trim();
    if (!recipientEmail) {
      setErrorMessage("선물 받을 사용자 이메일을 입력해 주세요.");
      return;
    }

    operationInFlight.current = true;
    setGiftActionLoading("REQUEST");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await giftTicketApi(ticket.ticketNumber, {
        recipientEmail,
        ...(giftMessage.trim() ? { message: giftMessage.trim() } : {}),
      });
      setTicket(guardRefundedTicket(updated));
      setGiftRecipientEmail("");
      setGiftMessage("");
      setIsRefundable(false);
      setNoticeMessage("티켓 선물 요청을 보냈습니다. 받는 사용자가 수락하면 소유권이 이동합니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 처리 중 오류가 발생했습니다."));
    } finally {
      operationInFlight.current = false;
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, giftMessage, giftRecipientEmail, ticket]);

  const handleAcceptGift = useCallback(async () => {
    if (!ticket || operationInFlight.current || giftActionLoading !== null) {
      return;
    }
    operationInFlight.current = true;
    setGiftActionLoading("ACCEPT");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await acceptTicketGiftApi(ticket.ticketNumber);
      setTicket(guardRefundedTicket(updated));
      setNoticeMessage("티켓 선물을 수락했습니다. 이제 입장 QR을 사용할 수 있습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 수락 중 오류가 발생했습니다."));
    } finally {
      operationInFlight.current = false;
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, ticket]);

  const handleDeclineGift = useCallback(async () => {
    if (!ticket || operationInFlight.current || giftActionLoading !== null) {
      return;
    }
    operationInFlight.current = true;
    setGiftActionLoading("DECLINE");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await declineTicketGiftApi(ticket.ticketNumber);
      setTicket(guardRefundedTicket(updated));
      setNoticeMessage("티켓 선물 요청을 거절했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 거절 중 오류가 발생했습니다."));
    } finally {
      operationInFlight.current = false;
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, ticket]);

  const handleRevokeGift = useCallback(async () => {
    if (!ticket || operationInFlight.current || giftActionLoading !== null) {
      return;
    }
    operationInFlight.current = true;
    setGiftActionLoading("REVOKE");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await revokeTicketGiftApi(ticket.ticketNumber);
      setTicket(guardRefundedTicket(updated));
      setNoticeMessage("티켓 선물 요청을 회수했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 회수 중 오류가 발생했습니다."));
    } finally {
      operationInFlight.current = false;
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, ticket]);

  return (
    <main className="app-shell">
      <NoticeBanner screen="TICKET" />
      <div className="mx-auto max-w-3xl">
        <Link to="/tickets" className="mb-6 inline-flex min-h-11 items-center text-sm font-semibold text-ink-600">← 내 티켓 목록</Link>
        <header className="mb-6"><h1 className="section-title">입장 티켓</h1></header>
        {noticeMessage ? <p role="status" className="mb-4 rounded-xl bg-blue-50 p-4 text-sm leading-6 text-blue-800">{noticeMessage}</p> : null}
        {errorMessage ? <div role="alert" className="mb-4 space-y-3 text-sm text-red-600"><p>{errorMessage}</p>{!ticket && ticketNumber && !loading ? <Button type="button" variant="ghost" onClick={() => setReloadVersion(value => value + 1)}>티켓 다시 확인</Button> : null}</div> : null}
        {loading ? <p className="py-8 text-sm text-ink-600">티켓 정보를 불러오는 중입니다...</p> : null}
        {!loading && ticket ? (
          <>
            <section aria-label="입장 티켓" className="overflow-hidden rounded-2xl border border-line-200 bg-white">
              <div className="border-b border-dashed border-line-200 px-6 py-7 sm:px-8">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <p className="text-xs font-semibold text-ink-600">{ticket.deliveryMethodLabel}</p>
                  <span className="rounded-full bg-surface-100 px-3 py-1 text-xs font-semibold text-ink-700">{hasAcceptedRefund(ticket.paymentRequestId) && ticket.status !== "CANCELLED" ? "취소 처리 중" : toStatusLabel(ticket.status)}</span>
                </div>
                <h2 className="mt-5 text-2xl font-bold tracking-tight text-ink-900">{ticketMatchLabel(ticket)}</h2>
                <p className="mt-3 text-sm leading-6 text-ink-600">{formatKoreaDateTime(ticket.startsAt, { year: "numeric", month: "long", day: "numeric", weekday: "short", hour: "2-digit", minute: "2-digit" }, "일정 정보 확인 필요")}</p>
                <p className="mt-1 text-sm text-ink-600">{ticket.stadiumName || "경기장 정보 확인 필요"}</p>
                <p className="mt-6 text-xl font-bold text-ink-900">{ticketSeatLabel(ticket)}</p>
                {ticket.gameStatus !== "SCHEDULED" ? <p className="mt-3 text-sm font-semibold text-amber-800">경기 {toGameStatusLabel(ticket.gameStatus)}{ticket.gameStatusReason ? ` · ${ticket.gameStatusReason}` : ""}</p> : null}
              </div>
              <div className="px-6 py-7 text-center sm:px-8">
                {canDisplayMobileQr && ticket.qrToken ? (
                  <>
                    <h3 className="mb-5 text-base font-bold text-ink-900">모바일 입장 QR</h3>
                    <div className={`mx-auto flex max-w-80 justify-center rounded-2xl p-4 ${entryModeEnabled ? "border-2 border-ink-900 bg-white" : "bg-white"}`}>
                      <TicketQrCode value={ticket.qrToken} size={entryModeEnabled ? 280 : 220} className="h-auto max-w-full text-ink-950" />
                    </div>
                    <p className="mt-4 text-xs leading-5 text-ink-600">검표 시 이 화면을 보여주세요. QR은 캡처하거나 공유하지 마세요.</p>
                    {!isOnline ? <p role="status" className="mt-3 text-sm text-amber-800">오프라인입니다. 최신 티켓 상태 확인을 위해 네트워크를 연결해 주세요.</p> : null}
                    <Button type="button" variant="ghost" className="mt-5" onClick={() => setEntryModeEnabled(value => !value)}>{entryModeEnabled ? "입장 모드 닫기" : "입장 모드"}</Button>
                  </>
                ) : <p className="py-5 text-sm leading-6 text-ink-700">{getTicketEntryGuide(ticket)}</p>}
                {!canShowMobileEntryPrep ? <p className="mt-2 text-sm font-semibold text-ink-800">종이 티켓 입장 안내</p> : null}
              </div>
            </section>

            {ticket.giftStatus !== "NONE" ? <section aria-label="선물 상태" className="mt-5 rounded-2xl border border-line-200 bg-white p-6">
              <h2 className="text-base font-bold text-ink-900">선물 상태: {toGiftStatusLabel(ticket.giftStatus)}</h2>
              <p className="mt-2 text-sm leading-6 text-ink-600">{getGiftGuide(ticket)}</p>
              {ticket.giftExpiresAt ? <p className="mt-2 text-xs text-ink-600">요청 만료: {formatDateTime(ticket.giftExpiresAt)}</p> : null}
              {ticket.giftMessage ? <p className="mt-3 text-sm text-ink-700">선물 메시지: {ticket.giftMessage}</p> : null}
              <div className="mt-4 flex flex-wrap gap-2">
                {ticket.canAcceptGift ? <Button type="button" onClick={() => void handleAcceptGift()} disabled={refundLoading || giftActionLoading !== null}>{giftActionLoading === "ACCEPT" ? "수락 처리 중..." : "선물 수락"}</Button> : null}
                {ticket.canDeclineGift ? <Button type="button" variant="ghost" onClick={() => void handleDeclineGift()} disabled={refundLoading || giftActionLoading !== null}>{giftActionLoading === "DECLINE" ? "거절 처리 중..." : "선물 거절"}</Button> : null}
                {ticket.canRevokeGift ? <Button type="button" variant="ghost" onClick={() => void handleRevokeGift()} disabled={refundLoading || giftActionLoading !== null}>{giftActionLoading === "REVOKE" ? "회수 처리 중..." : "선물 회수"}</Button> : null}
                {ticket.canReturnGift ? <Button type="button" variant="ghost" onClick={() => void handleReturnGift()} disabled={refundLoading || giftActionLoading !== null}>{giftActionLoading === "RETURN" ? "반환 처리 중..." : "보낸 사람에게 반환"}</Button> : null}
              </div>
            </section> : null}

            <details className="mt-5 rounded-2xl border border-line-200 bg-white p-6">
              <summary className="cursor-pointer text-sm font-semibold text-ink-900">예매 상세</summary>
              <dl className="mt-5 space-y-4 text-sm text-ink-700">
                <div className="flex flex-wrap justify-between gap-2"><dt>권종</dt><dd>{ticketTypeLabel(ticket.ticketType)}</dd></div>
                <div className="flex flex-wrap justify-between gap-2"><dt>결제 금액</dt><dd>{formatCurrency(ticket.priceSnapshot)}</dd></div>
                {ticket.discountAmountSnapshot && ticket.discountAmountSnapshot > 0 ? <div className="flex flex-wrap justify-between gap-2"><dt>할인</dt><dd>{formatCurrency(ticket.discountAmountSnapshot)}</dd></div> : null}
                {ticket.promotionCode ? <div className="flex flex-wrap justify-between gap-2"><dt>쿠폰</dt><dd>{ticket.promotionCode}</dd></div> : null}
                {ticket.bookingChannelLabel ? <div className="flex flex-wrap justify-between gap-2"><dt>발급 구분</dt><dd>{ticket.bookingChannelLabel}</dd></div> : null}
                {ticket.paymentDisplayText ? <div className="flex flex-wrap justify-between gap-2"><dt>결제/발급</dt><dd>{ticket.paymentDisplayText}</dd></div> : null}
                <div className="flex flex-wrap justify-between gap-2"><dt>발권 시각</dt><dd>{formatDateTime(ticket.issuedAt)}</dd></div>
                {ticket.checkedInAt ? <div className="flex flex-wrap justify-between gap-2"><dt>검표 시각</dt><dd>{formatDateTime(ticket.checkedInAt)}</dd></div> : null}
                <div><dt>티켓 번호</dt><dd className="mt-2 break-all text-xs text-ink-600">{ticket.ticketNumber}</dd></div>
              </dl>
              {ticket.bookingChannelGuide ? <p className="mt-4 text-xs leading-5 text-ink-600">{ticket.bookingChannelGuide}</p> : null}
              <p className="mt-3 text-xs leading-5 text-ink-600">{ticket.deliveryMethodGuide}</p>
            </details>

            {canGiftTicket ? <details className="mt-3 rounded-2xl border border-line-200 bg-white p-6">
              <summary className="cursor-pointer text-sm font-semibold text-ink-900">티켓 선물하기</summary>
              <p className="mt-4 text-sm leading-6 text-ink-600">받는 사용자가 수락하면 티켓과 입장 권한이 이동합니다.</p>
              <div className="mt-5 space-y-4">
                <FormField label="받는 사용자 이메일" htmlFor="giftRecipientEmail"><Input id="giftRecipientEmail" type="email" value={giftRecipientEmail} onChange={event => setGiftRecipientEmail(event.target.value)} placeholder="friend@example.com" /></FormField>
                <FormField label="선물 메시지 (선택)" htmlFor="giftMessage"><Input id="giftMessage" value={giftMessage} onChange={event => setGiftMessage(event.target.value)} placeholder="즐겁게 보고 와!" /></FormField>
                <Button type="button" onClick={() => void handleGiftTicket()} disabled={refundLoading || giftActionLoading !== null}>{giftActionLoading === "REQUEST" ? "요청 처리 중..." : "티켓 선물 요청"}</Button>
              </div>
            </details> : null}
            {refundWarning ? <p role="status" className="mt-5 text-xs leading-5 text-amber-800">{refundWarning}</p> : null}
            {isRefundable ? <div className="mt-6 border-t border-line-200 pt-5"><Button type="button" variant="ghost" onClick={() => setConfirmRefund(true)} disabled={refundLoading || giftActionLoading !== null}>{refundLoading ? "환불 처리 중..." : "취소/환불"}</Button></div> : null}
          </>
        ) : null}
      </div>
      {confirmRefund && ticket ? <ConfirmRefundDialog tickets={[ticket]} onClose={() => setConfirmRefund(false)} onConfirm={() => void handleRefund()} /> : null}
    </main>
  );
}
