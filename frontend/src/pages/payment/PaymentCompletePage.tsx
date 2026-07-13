import { useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import {
  clearCheckoutResult,
  clearCheckoutSummary,
  readCheckoutResult,
  readCheckoutSummary,
} from "@/features/payment/model/checkout-result-storage";
import type { PaymentCheckoutCompleteResponse } from "@/features/payment/model/types";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { Button, Card } from "@/shared/ui";
import { CheckoutResultPanel } from "@/pages/seat/components/CheckoutResultPanel";

function formatCurrency(value: number): string {
  return `${value.toLocaleString()}원`;
}

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return "-";
  }
  return parsed.toLocaleString();
}

function toStatusGuide(result: PaymentCheckoutCompleteResponse | null): string {
  if (!result) {
    return "최근 결제 결과를 찾지 못했습니다. 이미 처리된 결제라면 마이 예매 또는 내 티켓에서 최신 상태를 확인해 주세요.";
  }

  if (
    result.checkoutResult === "SUCCESS" &&
    result.allApplied &&
    !result.payments.some((payment) => payment.reservationStatePending === true)
  ) {
    return "예매가 확정되었습니다. 티켓 발권 상태는 내 티켓에서 확인할 수 있습니다.";
  }

  if (result.checkoutResult === "SUCCESS") {
    return "결제 성공 콜백은 수신했지만 일부 항목은 추가 확인이 필요합니다. 마이 예매에서 상태를 확인해 주세요.";
  }

  if (result.checkoutResult === "FAIL") {
    return "결제가 실패 처리되었습니다. 좌석 Hold가 남아 있지 않다면 좌석을 다시 선택해 주세요.";
  }

  return "결제가 취소되었습니다. 다시 예매하려면 좌석 선택 화면에서 새로 진행해 주세요.";
}

export function PaymentCompletePage() {
  const [searchParams] = useSearchParams();
  const gameId = Number(searchParams.get("gameId") ?? "0");
  const isGameIdValid = Number.isFinite(gameId) && gameId > 0;
  const [dismissed, setDismissed] = useState(false);

  const result = useMemo(
    () => (!dismissed && isGameIdValid ? readCheckoutResult(gameId) : null),
    [dismissed, gameId, isGameIdValid]
  );
  const summary = useMemo(
    () => (!dismissed && isGameIdValid ? readCheckoutSummary(gameId) : null),
    [dismissed, gameId, isGameIdValid]
  );

  const seatPath = isGameIdValid ? `/games/${gameId}/seats` : "/";

  const clearResult = () => {
    clearCheckoutResult();
    clearCheckoutSummary();
    setDismissed(true);
  };

  return (
    <main className="app-shell">
      <NoticeBanner screen="PAYMENT" />

      <header className="mb-6 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          booking complete
        </p>
        <h1 className="section-title mt-3">예매 결과 확인</h1>
        <p className="section-desc">
          결제 콜백 처리 결과와 다음 행동을 한 번에 확인합니다. 새로고침해도 브라우저 세션에
          저장된 최근 결제 결과를 다시 보여줍니다.
        </p>
      </header>

      {result ? (
        <CheckoutResultPanel
          result={result}
          onDismiss={clearResult}
          onResetForRetry={clearResult}
        />
      ) : (
        <Card title="최근 결제 결과를 찾지 못했습니다" description={toStatusGuide(null)}>
          <div className="flex flex-wrap gap-2">
            <Link to="/bookings">
              <Button type="button">마이 예매 확인</Button>
            </Link>
            <Link to="/tickets">
              <Button type="button" variant="ghost">
                내 티켓 확인
              </Button>
            </Link>
            <Link to={seatPath}>
              <Button type="button" variant="ghost">
                좌석 화면으로 이동
              </Button>
            </Link>
          </div>
        </Card>
      )}

      <Card
        title="결제 전 선택 요약"
        description={summary ? "결제창 이동 직전 기준으로 저장된 좌석/금액 정보입니다." : "저장된 결제 전 요약이 없습니다."}
      >
        {summary ? (
          <div className="space-y-3">
            <div className="grid gap-2 text-sm text-ink-800 sm:grid-cols-2 lg:grid-cols-4">
              <p>결제사: {summary.provider}</p>
              <p>좌석 수: {summary.seats.length}석</p>
              <p>결제 요청: {summary.paymentRequestCount}건</p>
              <p>총 금액: {formatCurrency(summary.totalAmount)}</p>
              <p>checkout 만료: {formatDateTime(summary.checkoutExpiresAt)}</p>
              <p>
                환불 기준:{" "}
                {summary.refundDeadlineMinutes === null
                  ? "마이 예매에서 확인"
                  : `경기 시작 ${summary.refundDeadlineMinutes}분 전까지`}
              </p>
              <p>요약 저장: {formatDateTime(summary.storedAt)}</p>
            </div>

            {summary.seats.length > 0 ? (
              <ul className="grid gap-2 text-sm text-ink-800 sm:grid-cols-2">
                {summary.seats.map((seat) => (
                  <li key={seat.seatId} className="rounded-xl border border-line-200 bg-white/80 px-3 py-2">
                    {seat.label} · {formatCurrency(seat.price)}
                  </li>
                ))}
              </ul>
            ) : null}
          </div>
        ) : (
          <p className="text-sm text-ink-700">
            결제창을 직접 새로 열었거나 브라우저 세션이 초기화된 경우 요약이 없을 수 있습니다.
          </p>
        )}
      </Card>
    </main>
  );
}
