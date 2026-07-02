import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, useParams } from "react-router";
import { getRefundablePaymentsApi, paymentCancelApi } from "@/features/payment/api/payment-api";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import {
  acceptTicketGiftApi,
  declineTicketGiftApi,
  getMyTicketApi,
  giftTicketApi,
  revokeTicketGiftApi,
} from "@/features/ticket/api/ticket-api";
import type { TicketSummary } from "@/features/ticket/model/types";
import { TicketQrCode } from "@/features/ticket/ui/TicketQrCode";
import { getApiErrorMessage } from "@/shared/api";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { Button, Card, FormField, Input } from "@/shared/ui";

type GiftAction = "REQUEST" | "ACCEPT" | "DECLINE" | "REVOKE";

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
  EXPIRED: "만료됨",
};

function isMobileQrTicket(ticket: TicketSummary): boolean {
  return ticket.deliveryMethod === "MOBILE_QR";
}

function canUseMobileQrTicket(ticket: TicketSummary): boolean {
  return (
    isMobileQrTicket(ticket)
    && ticket.status === "ISSUED"
    && ticket.giftStatus !== "PENDING"
    && Boolean(ticket.qrToken)
  );
}

function getTicketEntryGuide(ticket: TicketSummary): string {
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

function toGiftStatusLabel(status: string): string {
  return GIFT_STATUS_LABEL[status] ?? status;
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
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);
  const [copyMessage, setCopyMessage] = useState<string | null>(null);
  const [isRefundable, setIsRefundable] = useState(false);
  const [refundLoading, setRefundLoading] = useState(false);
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
      setCopyMessage("검표 코드를 복사했습니다.");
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

  const canGiftTicket =
    ticket?.status === "ISSUED"
    && isMobileQrTicket(ticket)
    && Boolean(ticket.qrToken)
    && ticket.giftStatus !== "PENDING";
  const canDisplayMobileQr = ticket ? canUseMobileQrTicket(ticket) : false;
  const canShowMobileEntryPrep = ticket ? isMobileQrTicket(ticket) : false;

  const handleGiftTicket = useCallback(async () => {
    if (!ticket || giftActionLoading !== null) {
      return;
    }
    const recipientEmail = giftRecipientEmail.trim();
    if (!recipientEmail) {
      setErrorMessage("선물 받을 사용자 이메일을 입력해 주세요.");
      return;
    }

    setGiftActionLoading("REQUEST");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await giftTicketApi(ticket.ticketNumber, {
        recipientEmail,
        ...(giftMessage.trim() ? { message: giftMessage.trim() } : {}),
      });
      setTicket(updated);
      setGiftRecipientEmail("");
      setGiftMessage("");
      setIsRefundable(false);
      setNoticeMessage("티켓 선물 요청을 보냈습니다. 받는 사용자가 수락하면 소유권이 이동합니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 처리 중 오류가 발생했습니다."));
    } finally {
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, giftMessage, giftRecipientEmail, ticket]);

  const handleAcceptGift = useCallback(async () => {
    if (!ticket || giftActionLoading !== null) {
      return;
    }
    setGiftActionLoading("ACCEPT");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await acceptTicketGiftApi(ticket.ticketNumber);
      setTicket(updated);
      setNoticeMessage("티켓 선물을 수락했습니다. 이제 입장 QR을 사용할 수 있습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 수락 중 오류가 발생했습니다."));
    } finally {
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, ticket]);

  const handleDeclineGift = useCallback(async () => {
    if (!ticket || giftActionLoading !== null) {
      return;
    }
    setGiftActionLoading("DECLINE");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await declineTicketGiftApi(ticket.ticketNumber);
      setTicket(updated);
      setNoticeMessage("티켓 선물 요청을 거절했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 거절 중 오류가 발생했습니다."));
    } finally {
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, ticket]);

  const handleRevokeGift = useCallback(async () => {
    if (!ticket || giftActionLoading !== null) {
      return;
    }
    setGiftActionLoading("REVOKE");
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const updated = await revokeTicketGiftApi(ticket.ticketNumber);
      setTicket(updated);
      setNoticeMessage("티켓 선물 요청을 회수했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "티켓 선물 회수 중 오류가 발생했습니다."));
    } finally {
      setGiftActionLoading(null);
    }
  }, [giftActionLoading, ticket]);

  return (
    <main className="app-shell">
      <NoticeBanner screen="TICKET" />

      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">ticket</p>
        <h1 className="section-title mt-3">티켓 상세</h1>
        <p className="section-desc">티켓 상태와 수령/검표 방식을 확인합니다.</p>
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
              {ticket.bookingChannelLabel ? (
                <li>
                  <span className="font-medium text-ink-900">발급 구분:</span>{" "}
                  {ticket.bookingChannelLabel}
                </li>
              ) : null}
              {ticket.paymentDisplayText ? (
                <li>
                  <span className="font-medium text-ink-900">결제/발급:</span>{" "}
                  {ticket.paymentDisplayText}
                </li>
              ) : null}
              <li>
                <span className="font-medium text-ink-900">권종:</span>{" "}
                {ticket.ticketType ?? "ADULT"}
              </li>
              <li>
                <span className="font-medium text-ink-900">결제 금액:</span>{" "}
                {formatCurrency(ticket.priceSnapshot)}
                {ticket.discountAmountSnapshot && ticket.discountAmountSnapshot > 0
                  ? ` (할인 ${formatCurrency(ticket.discountAmountSnapshot)})`
                  : ""}
              </li>
              {ticket.promotionCode ? (
                <li>
                  <span className="font-medium text-ink-900">쿠폰:</span>{" "}
                  {ticket.promotionCode}
                  {ticket.promotionDiscountAmount && ticket.promotionDiscountAmount > 0
                    ? ` · ${formatCurrency(ticket.promotionDiscountAmount)} 할인`
                    : ""}
                </li>
              ) : null}
              {ticket.bookingChannelGuide ? (
                <li>
                  <span className="font-medium text-ink-900">안내:</span>{" "}
                  {ticket.bookingChannelGuide}
                </li>
              ) : null}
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
                <span className="font-medium text-ink-900">수령 방식:</span>{" "}
                {ticket.deliveryMethodLabel}
              </li>
              <li>
                <span className="font-medium text-ink-900">발권 시각:</span> {formatDateTime(ticket.issuedAt)}
              </li>
              <li>
                <span className="font-medium text-ink-900">검표 시각:</span> {formatDateTime(ticket.checkedInAt)}
              </li>
              {ticket.giftStatus !== "NONE" ? (
                <>
                  <li>
                    <span className="font-medium text-ink-900">선물 상태:</span>{" "}
                    {toGiftStatusLabel(ticket.giftStatus)}
                  </li>
                  {ticket.giftedFromUserId ? (
                    <li>
                      <span className="font-medium text-ink-900">보낸 사용자:</span> #
                      {ticket.giftedFromUserId}
                    </li>
                  ) : null}
                  {ticket.giftedToUserId ? (
                    <li>
                      <span className="font-medium text-ink-900">받는 사용자:</span> #
                      {ticket.giftedToUserId}
                    </li>
                  ) : null}
                  <li>
                    <span className="font-medium text-ink-900">요청 시각:</span>{" "}
                    {formatDateTime(ticket.giftRequestedAt)}
                  </li>
                  {ticket.giftExpiresAt ? (
                    <li>
                      <span className="font-medium text-ink-900">요청 만료:</span>{" "}
                      {formatDateTime(ticket.giftExpiresAt)}
                    </li>
                  ) : null}
                  {ticket.giftRespondedAt ? (
                    <li>
                      <span className="font-medium text-ink-900">응답 시각:</span>{" "}
                      {formatDateTime(ticket.giftRespondedAt)}
                    </li>
                  ) : null}
                  {ticket.giftedAt ? (
                    <li>
                      <span className="font-medium text-ink-900">선물 받은 시각:</span>{" "}
                      {formatDateTime(ticket.giftedAt)}
                    </li>
                  ) : null}
                  {ticket.giftMessage ? (
                    <li>
                      <span className="font-medium text-ink-900">선물 메시지:</span>{" "}
                      {ticket.giftMessage}
                    </li>
                  ) : null}
                </>
              ) : null}
            </ul>
          ) : null}

          {!loading && !errorMessage && ticket && isRefundable ? (
            <div className="mt-4">
              <Button type="button" variant="ghost" onClick={() => void handleRefund()} disabled={refundLoading}>
                {refundLoading ? "환불 처리 중..." : "취소/환불"}
              </Button>
            </div>
          ) : null}

          {!loading && !errorMessage && ticket ? (
            <div className="mt-5 rounded-2xl border border-line-200 bg-slate-50 p-4">
              <h3 className="text-sm font-semibold text-ink-900">티켓 선물하기</h3>
              <p className="mt-1 text-xs text-ink-700">
                모바일 QR 방식의 사용 전 티켓만 선물할 수 있습니다. 받는 사용자가 수락하기 전까지
                소유권과 입장 QR은 이동하지 않습니다.
              </p>
              {ticket.giftStatus !== "NONE" ? (
                <div className="mt-3 rounded-xl border border-brand-100 bg-white px-3 py-2 text-sm text-ink-700">
                  <p className="font-semibold text-ink-900">
                    선물 상태: {toGiftStatusLabel(ticket.giftStatus)}
                  </p>
                  <p className="mt-1 text-xs">{getGiftGuide(ticket)}</p>
                  {ticket.giftExpiresAt ? (
                    <p className="mt-1 text-xs">요청 만료: {formatDateTime(ticket.giftExpiresAt)}</p>
                  ) : null}
                  <div className="mt-3 flex flex-wrap gap-2">
                    {ticket.canAcceptGift ? (
                      <Button
                        type="button"
                        onClick={() => void handleAcceptGift()}
                        disabled={giftActionLoading !== null}
                      >
                        {giftActionLoading === "ACCEPT" ? "수락 처리 중..." : "선물 수락"}
                      </Button>
                    ) : null}
                    {ticket.canDeclineGift ? (
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() => void handleDeclineGift()}
                        disabled={giftActionLoading !== null}
                      >
                        {giftActionLoading === "DECLINE" ? "거절 처리 중..." : "선물 거절"}
                      </Button>
                    ) : null}
                    {ticket.canRevokeGift ? (
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() => void handleRevokeGift()}
                        disabled={giftActionLoading !== null}
                      >
                        {giftActionLoading === "REVOKE" ? "회수 처리 중..." : "선물 회수"}
                      </Button>
                    ) : null}
                  </div>
                </div>
              ) : null}
              {canGiftTicket ? (
                <div className="mt-3 space-y-3">
                  <FormField label="받는 사용자 이메일" htmlFor="giftRecipientEmail">
                    <Input
                      id="giftRecipientEmail"
                      value={giftRecipientEmail}
                      onChange={(event) => setGiftRecipientEmail(event.target.value)}
                      placeholder="friend@example.com"
                    />
                  </FormField>
                  <FormField label="선물 메시지 (선택)" htmlFor="giftMessage">
                    <Input
                      id="giftMessage"
                      value={giftMessage}
                      onChange={(event) => setGiftMessage(event.target.value)}
                      placeholder="즐겁게 보고 와!"
                    />
                  </FormField>
                  <Button
                    type="button"
                    onClick={() => void handleGiftTicket()}
                    disabled={giftActionLoading !== null}
                  >
                    {giftActionLoading === "REQUEST" ? "요청 처리 중..." : "티켓 선물 요청"}
                  </Button>
                </div>
              ) : (
                <p className="mt-3 text-sm text-ink-700">
                  현재 상태에서는 선물할 수 없습니다. 종이 티켓, 취소/환불/검표 완료 티켓은 선물 대상에서 제외됩니다.
                </p>
              )}
            </div>
          ) : null}
        </Card>

        <Card title="검표 방식" description={ticket?.deliveryMethodGuide ?? "티켓 수령/검표 방식을 확인합니다."}>
          {!loading && !errorMessage && ticket ? (
            <>
              {canShowMobileEntryPrep ? (
                <div className="mb-4 rounded-2xl border border-line-200 bg-slate-50 p-4 text-sm text-ink-700">
                  <p className="font-semibold text-ink-900">모바일 입장 준비</p>
                  <p className="mt-1">
                    홈 화면에 추가해두면 경기 당일 브라우저 주소 입력 없이 티켓을 빠르게 열 수 있습니다.
                    입장 전에는 화면 밝기를 높이고 배터리 절약 모드는 잠시 꺼두는 것을 권장합니다.
                  </p>
                  <p className={`mt-2 text-xs ${isOnline ? "text-green-700" : "text-orange-700"}`}>
                    {isOnline
                      ? "현재 네트워크가 연결되어 있습니다. 검표 전 티켓 화면을 미리 열어두면 더 안전합니다."
                      : "현재 오프라인 상태입니다. 이미 열린 QR 화면은 유지되지만, 새로고침은 피해주세요."}
                  </p>
                </div>
              ) : (
                <div className="mb-4 rounded-2xl border border-line-200 bg-slate-50 p-4 text-sm text-ink-700">
                  <p className="font-semibold text-ink-900">종이 티켓 입장 안내</p>
                  <p className="mt-1">
                    이 티켓은 현장 종이 티켓 방식입니다. 입장 시 모바일 QR 대신 발급된 종이 티켓을 제시해 주세요.
                  </p>
                </div>
              )}

              {canDisplayMobileQr && ticket.qrToken ? (
                <>
                  {entryModeEnabled ? (
                    <div className="mb-4 rounded-3xl border border-ink-900 bg-ink-950 p-5 text-white shadow-xl">
                      <p className="text-xs font-semibold uppercase tracking-[0.18em] text-brand-100">
                        entry mode
                      </p>
                      <p className="mt-2 text-lg font-bold">모바일 입장 QR</p>
                      <p className="mt-1 text-xs text-slate-200">
                        화면 밝기를 높이고, 검표 전에는 화면을 잠그지 마세요. 네트워크가 느려도
                        이미 열린 QR 화면은 유지됩니다.
                      </p>
                      <div className="mt-4 flex justify-center rounded-2xl bg-white p-4 text-ink-950">
                        <TicketQrCode value={ticket.qrToken} size={280} />
                      </div>
                      <dl className="mt-3 grid gap-2 rounded-2xl bg-white/10 p-3 text-xs text-slate-100">
                        <div>
                          <dt className="font-semibold">경기</dt>
                          <dd>
                            {ticket.homeTeam} vs {ticket.awayTeam}
                          </dd>
                        </div>
                        <div>
                          <dt className="font-semibold">좌석</dt>
                          <dd>
                            {ticket.section}-{ticket.rowLabel}-{ticket.seatNumber}
                          </dd>
                        </div>
                      </dl>
                      <p className="mt-3 text-xs text-slate-300">
                        캡처/공유는 도용 위험이 있습니다. 현장 검표 시 본인 화면에서만 보여주세요.
                      </p>
                    </div>
                  ) : (
                    <div className="rounded-3xl border border-line-200 bg-white p-4">
                      <div className="flex justify-center rounded-2xl bg-white text-ink-950">
                        <TicketQrCode value={ticket.qrToken} />
                      </div>
                      <p className="mt-3 text-center text-xs text-ink-600">
                        모바일 QR은 이 화면에서만 제시해 주세요. 검표 코드 공유나 캡처 전달은 도용 위험이 있습니다.
                      </p>
                    </div>
                  )}
                  <div className="mt-3 flex items-center gap-2">
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={() => setEntryModeEnabled((prev) => !prev)}
                    >
                      {entryModeEnabled ? "입장 모드 닫기" : "입장 모드"}
                    </Button>
                    <Button type="button" onClick={() => void handleCopyQrToken()}>
                      검표 코드 복사
                    </Button>
                    {copyMessage ? <p className="text-xs text-ink-700">{copyMessage}</p> : null}
                  </div>
                  <details className="mt-3 rounded-xl border border-line-200 bg-slate-50 p-3">
                    <summary className="cursor-pointer text-xs font-semibold text-ink-800">
                      검표 코드 원문 보기
                    </summary>
                    <textarea
                      readOnly
                      aria-label="QR 원본 코드"
                      value={ticket.qrToken}
                      className="mt-3 min-h-28 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-xs text-ink-900 outline-none"
                    />
                  </details>
                </>
              ) : (
                <p className="text-sm text-ink-700">
                  {getTicketEntryGuide(ticket)}
                </p>
              )}
            </>
          ) : null}
        </Card>
      </section>
    </main>
  );
}
