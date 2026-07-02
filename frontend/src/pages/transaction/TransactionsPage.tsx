import { useCallback, useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import { getMyBookingsApi } from "@/features/booking/api/booking-api";
import type { BookingHistoryItem } from "@/features/booking/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const PAYMENT_STATUS_LABEL: Record<string, string> = {
  SUCCESS: "결제 완료",
  FAILED: "결제 실패",
  CANCELED: "결제 취소",
  CANCELLED: "결제 취소",
  REFUNDED: "환불 완료",
  PENDING: "결제 대기",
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

function toPaymentStatusLabel(status: string | null): string {
  if (!status) {
    return "-";
  }
  return PAYMENT_STATUS_LABEL[status] ?? status;
}

function isRefunded(booking: BookingHistoryItem): boolean {
  return (
    booking.bookingStatus === "REFUNDED" ||
    booking.bookingStatus === "CANCELED" ||
    booking.paymentStatus === "REFUNDED" ||
    booking.paymentStatus === "CANCELED" ||
    booking.paymentStatus === "CANCELLED"
  );
}

function toReceiptNumber(booking: BookingHistoryItem): string {
  return booking.receiptNumber ?? `TW-${booking.gameId}-${booking.reservationId}`;
}

function toPaymentMethodLabel(booking: BookingHistoryItem): string {
  if (booking.paymentMethodLabel) {
    return booking.paymentMethodLabel;
  }
  if (booking.paymentMethodType && booking.paymentMethodType !== "UNKNOWN") {
    return booking.paymentMethodType;
  }
  return "PG 결제";
}

export function TransactionsPage() {
  const [bookings, setBookings] = useState<BookingHistoryItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [filter, setFilter] = useState<"ALL" | "PAYMENT" | "REFUND">("ALL");

  const loadTransactions = useCallback(async () => {
    setLoading(true);
    try {
      const response = await getMyBookingsApi("ALL");
      setBookings(response.bookings.filter((booking) => booking.paymentRequestId !== null));
      setErrorMessage(null);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "거래내역 조회 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadTransactions();
  }, [loadTransactions]);

  const filteredBookings = useMemo(() => {
    if (filter === "PAYMENT") {
      return bookings.filter((booking) => !isRefunded(booking));
    }
    if (filter === "REFUND") {
      return bookings.filter(isRefunded);
    }
    return bookings;
  }, [bookings, filter]);

  const totalPaidAmount = bookings
    .filter((booking) => !isRefunded(booking))
    .reduce((sum, booking) => sum + (booking.paymentAmount ?? 0), 0);
  const totalRefundedAmount = bookings
    .filter(isRefunded)
    .reduce((sum, booking) => sum + (booking.paymentAmount ?? 0), 0);

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          transactions
        </p>
        <h1 className="section-title mt-3">거래내역/영수증</h1>
        <p className="section-desc">
          결제 내역, 환불 내역, 영수증성 거래명세를 한 화면에서 확인합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/my">
          <Button type="button" variant="ghost">
            마이페이지
          </Button>
        </Link>
        <Link to="/bookings">
          <Button type="button" variant="ghost">
            마이 예매
          </Button>
        </Link>
        <Button type="button" variant="ghost" onClick={() => void loadTransactions()}>
          새로고침
        </Button>
      </div>

      <section className="mb-4 grid gap-3 md:grid-cols-3">
        <Card title="총 결제액">
          <p className="text-2xl font-semibold text-ink-900">{formatCurrency(totalPaidAmount)}</p>
        </Card>
        <Card title="총 환불/취소액">
          <p className="text-2xl font-semibold text-ink-900">
            {formatCurrency(totalRefundedAmount)}
          </p>
        </Card>
        <Card title="거래 건수">
          <p className="text-2xl font-semibold text-ink-900">{bookings.length}건</p>
        </Card>
      </section>

      <Card title="거래 목록" description="영수증/거래명세서로 확인할 수 있는 결제 단위 목록입니다.">
        <div className="mb-4 flex flex-wrap items-center gap-2">
          <label htmlFor="transaction-filter" className="text-sm font-medium text-ink-800">
            보기
          </label>
          <select
            id="transaction-filter"
            className="h-10 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            value={filter}
            onChange={(event) => setFilter(event.target.value as "ALL" | "PAYMENT" | "REFUND")}
          >
            <option value="ALL">전체</option>
            <option value="PAYMENT">결제</option>
            <option value="REFUND">환불/취소</option>
          </select>
        </div>

        {loading ? <p className="text-sm text-ink-700">거래내역을 불러오는 중입니다...</p> : null}
        {errorMessage ? <p className="text-sm text-red-600">{errorMessage}</p> : null}
        {!loading && !errorMessage && filteredBookings.length === 0 ? (
          <p className="text-sm text-ink-700">조건에 맞는 거래내역이 없습니다.</p>
        ) : null}

        {!loading && !errorMessage && filteredBookings.length > 0 ? (
          <ul className="space-y-3">
            {filteredBookings.map((booking) => (
              <li
                key={`${booking.reservationId}-${booking.paymentRequestId}`}
                className="rounded-2xl border border-line-200 bg-slate-50 p-4"
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-ink-900">
                      {booking.homeTeam} vs {booking.awayTeam}
                    </p>
                    <p className="mt-1 text-xs text-ink-700">
                      {booking.stadiumName} · {formatDateTime(booking.startsAt)}
                    </p>
                    <p className="mt-1 text-xs text-ink-700">
                      좌석 {booking.section}-{booking.rowLabel}-{booking.seatNumber} ·{" "}
                      {booking.seatGrade}석
                    </p>
                  </div>
                  <span className="rounded-full border border-line-200 bg-white px-2 py-1 text-xs font-semibold text-ink-700">
                    {isRefunded(booking) ? "환불/취소" : "결제"}
                  </span>
                </div>

                <dl className="mt-3 grid gap-2 text-xs text-ink-700 md:grid-cols-2">
                  <div>
                    <dt className="font-semibold text-ink-900">영수증 번호</dt>
                    <dd>{toReceiptNumber(booking)}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">결제 요청 ID</dt>
                    <dd>{booking.paymentRequestId}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">PG 거래 ID</dt>
                    <dd>{booking.providerTransactionId ?? "-"}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">PG 공급자</dt>
                    <dd>{booking.paymentProviderCode ?? "-"}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">결제 상태</dt>
                    <dd>{toPaymentStatusLabel(booking.paymentStatus)}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">결제수단</dt>
                    <dd>{toPaymentMethodLabel(booking)}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">금액</dt>
                    <dd>{booking.paymentDisplayText ?? formatCurrency(booking.paymentAmount)}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">공급가/부가세</dt>
                    <dd>
                      {formatCurrency(booking.supplyAmount)} / {formatCurrency(booking.vatAmount)}
                    </dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-900">처리 시각</dt>
                    <dd>{formatDateTime(booking.paymentRespondedAt ?? booking.paymentRequestedAt)}</dd>
                  </div>
                </dl>

                <div className="mt-3 flex flex-wrap gap-2">
                  <Link to={`/bookings`}>
                    <Button type="button" variant="ghost">
                      예매 내역 보기
                    </Button>
                  </Link>
                  {booking.ticketNumber ? (
                    <Link to={`/tickets/${encodeURIComponent(booking.ticketNumber)}`}>
                      <Button type="button" variant="ghost">
                        티켓 보기
                      </Button>
                    </Link>
                  ) : null}
                </div>
              </li>
            ))}
          </ul>
        ) : null}
      </Card>
    </main>
  );
}
