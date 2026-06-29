import type { ChangeEvent } from "react";
import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router";
import { getMyBookingsApi } from "@/features/booking/api/booking-api";
import type { BookingHistoryItem } from "@/features/booking/model/types";
import { paymentCancelApi } from "@/features/payment/api/payment-api";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const STATUS_OPTIONS = [
  { value: "ALL", label: "전체" },
  { value: "HOLDING", label: "선점 중" },
  { value: "PAYMENT_PENDING", label: "결제 대기" },
  { value: "CONFIRMED", label: "예매 확정" },
  { value: "CANCELED", label: "취소" },
  { value: "REFUNDED", label: "환불 완료" },
  { value: "EXPIRED", label: "만료" },
];

const BOOKING_STATUS_LABEL: Record<string, string> = {
  HOLDING: "선점 중",
  PAYMENT_PENDING: "결제 대기",
  CONFIRMED: "예매 확정",
  CANCELED: "취소",
  REFUNDED: "환불 완료",
  EXPIRED: "만료",
  FAILED: "실패",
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

function formatCurrency(value: number | null): string {
  if (value === null) {
    return "-";
  }
  return `${value.toLocaleString()}원`;
}

function toStatusLabel(status: string): string {
  return BOOKING_STATUS_LABEL[status] ?? status;
}

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

function toGameStatusGuide(booking: BookingHistoryItem): string | null {
  if (booking.gameStatus === "CANCELED") {
    return "경기 취소로 운영자가 일괄 취소/환불 대상을 처리할 수 있습니다. 처리 결과는 내 알림과 예매 상태에서 확인해주세요.";
  }
  if (booking.gameStatus === "POSTPONED") {
    return "경기 일정이 변경되었습니다. 변경된 경기 시각과 취소/환불 가능 여부를 다시 확인해주세요.";
  }
  return null;
}

function paymentInfoText(booking: BookingHistoryItem): string {
  return booking.paymentDisplayText ?? formatCurrency(booking.paymentAmount);
}

function shouldShowBookingChannel(booking: BookingHistoryItem): boolean {
  return Boolean(booking.bookingChannel && booking.bookingChannel !== "ONLINE");
}

export function MyBookingsPage() {
  const [status, setStatus] = useState("ALL");
  const [bookings, setBookings] = useState<BookingHistoryItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);
  const [refundingPaymentRequestId, setRefundingPaymentRequestId] = useState<string | null>(null);

  const loadBookings = useCallback(async (nextStatus = status) => {
    setLoading(true);
    try {
      const response = await getMyBookingsApi(nextStatus);
      setBookings(response.bookings);
      setErrorMessage(null);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "예매 히스토리 조회 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, [status]);

  useEffect(() => {
    void loadBookings(status);
  }, [loadBookings, status]);

  const handleStatusChange = useCallback((event: ChangeEvent<HTMLSelectElement>) => {
    setStatus(event.target.value);
    setNoticeMessage(null);
  }, []);

  const handleRefund = useCallback(
    async (booking: BookingHistoryItem) => {
      if (!booking.paymentRequestId || refundingPaymentRequestId !== null) {
        return;
      }

      setRefundingPaymentRequestId(booking.paymentRequestId);
      setErrorMessage(null);
      setNoticeMessage(null);

      try {
        await paymentCancelApi(booking.paymentRequestId, { reason: "사용자 환불 요청" });
        setNoticeMessage(`예약 ${booking.reservationId}번 취소/환불을 완료했습니다.`);
        await loadBookings(status);
      } catch (error) {
        setErrorMessage(getRefundErrorMessage(error));
      } finally {
        setRefundingPaymentRequestId(null);
      }
    },
    [loadBookings, refundingPaymentRequestId, status]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          booking history
        </p>
        <h1 className="section-title mt-3">마이 예매</h1>
        <p className="section-desc">
          예약, 결제, 티켓, 취소/환불 상태를 한 화면에서 확인합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/tickets">
          <Button type="button" variant="ghost">
            내 티켓
          </Button>
        </Link>
        <Link to="/notifications">
          <Button type="button" variant="ghost">
            내 알림
          </Button>
        </Link>
      </div>

      <Card title="예매 히스토리" description="상태별로 예매 흐름과 다음 가능 행동을 확인합니다.">
        <div className="mb-4 flex flex-wrap items-center gap-2">
          <label htmlFor="booking-status" className="text-sm font-medium text-ink-800">
            상태 필터
          </label>
          <select
            id="booking-status"
            className="h-10 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            value={status}
            onChange={handleStatusChange}
          >
            {STATUS_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
          <Button type="button" variant="ghost" onClick={() => void loadBookings(status)}>
            새로고침
          </Button>
        </div>

        {loading ? <p className="text-sm text-ink-700">예매 히스토리를 불러오는 중입니다...</p> : null}
        {noticeMessage ? <p className="text-sm text-blue-700">{noticeMessage}</p> : null}
        {errorMessage ? <p className="text-sm text-red-600">{errorMessage}</p> : null}

        {!loading && !errorMessage && bookings.length === 0 ? (
          <p className="text-sm text-ink-700">조건에 맞는 예매 내역이 없습니다.</p>
        ) : null}

        {!loading && !errorMessage && bookings.length > 0 ? (
          <ul className="space-y-4">
            {bookings.map((booking) => (
              <li
                key={booking.reservationId}
                className="rounded-2xl border border-line-200 bg-slate-50 p-4"
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-ink-900">
                      {booking.homeTeam} vs {booking.awayTeam}
                    </p>
                    <p className="text-xs text-ink-700">
                      {booking.stadiumName} | {formatDateTime(booking.startsAt)}
                    </p>
                    {booking.gameStatus !== "SCHEDULED" ? (
                      <p className="mt-1 text-xs font-semibold text-amber-700">
                        경기 상태: {toGameStatusLabel(booking.gameStatus)}
                        {booking.gameStatusReason ? ` · ${booking.gameStatusReason}` : ""}
                      </p>
                    ) : null}
                    {toGameStatusGuide(booking) ? (
                      <p className="mt-1 text-xs text-amber-700">{toGameStatusGuide(booking)}</p>
                    ) : null}
                    <p className="mt-1 text-xs text-ink-700">
                      좌석: {booking.section}-{booking.rowLabel}-{booking.seatNumber} ·{" "}
                      {booking.seatGrade}석 · {formatCurrency(booking.price)}
                    </p>
                    {shouldShowBookingChannel(booking) ? (
                      <div className="mt-2 rounded-xl border border-brand-100 bg-white px-3 py-2 text-xs text-ink-700">
                        <p className="font-semibold text-brand-700">
                          {booking.bookingChannelLabel ?? booking.bookingChannel}
                        </p>
                        {booking.bookingChannelGuide ? (
                          <p className="mt-1">{booking.bookingChannelGuide}</p>
                        ) : null}
                      </div>
                    ) : null}
                  </div>
                  <span className="rounded-full border border-line-200 bg-white px-2 py-1 text-xs font-medium text-ink-700">
                    {toStatusLabel(booking.bookingStatus)}
                  </span>
                </div>

                <div className="mt-3 grid gap-2 text-xs text-ink-700 md:grid-cols-2">
                  <p>예약 상태: {booking.reservationStatus}</p>
                  <p>결제 상태: {booking.paymentStatus ?? "-"}</p>
                  <p>결제/발급: {paymentInfoText(booking)}</p>
                  <p>티켓 상태: {booking.ticketStatus ?? "-"}</p>
                  <p>환불 가능 시각: {formatDateTime(booking.refundableUntil)}</p>
                  <p>안내: {booking.actionMessage}</p>
                </div>

                <div className="mt-3 flex flex-wrap gap-2">
                  {booking.ticketNumber ? (
                    <Link to={`/tickets/${encodeURIComponent(booking.ticketNumber)}`}>
                      <Button type="button" variant="ghost">
                        티켓 상세
                      </Button>
                    </Link>
                  ) : null}
                  {booking.refundable && booking.paymentRequestId ? (
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={() => void handleRefund(booking)}
                      disabled={refundingPaymentRequestId !== null}
                    >
                      {refundingPaymentRequestId === booking.paymentRequestId
                        ? "환불 처리 중..."
                        : "취소/환불"}
                    </Button>
                  ) : null}
                </div>

                {booking.timeline.length > 0 ? (
                  <details className="mt-3">
                    <summary className="cursor-pointer text-xs font-semibold text-brand-700">
                      예매 타임라인 보기
                    </summary>
                    <ol className="mt-2 space-y-1 text-xs text-ink-700">
                      {booking.timeline.map((item) => (
                        <li key={`${booking.reservationId}-${item.type}-${item.occurredAt}`}>
                          {formatDateTime(item.occurredAt)} · {item.label}
                        </li>
                      ))}
                    </ol>
                  </details>
                ) : null}
              </li>
            ))}
          </ul>
        ) : null}
      </Card>
    </main>
  );
}
