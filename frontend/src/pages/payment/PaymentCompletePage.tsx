import { BookingLink as Link } from "@/features/seat/ui/BookingLink";
import { useEffect, useMemo, useState } from "react";
import { clearPaymentDeadline } from "@/features/payment/model/payment-deadline";
import { clearCheckoutDraft } from "@/features/payment/model/checkout-draft";
import { clearBookingWindowHolds } from "@/features/seat/ui/booking-window";
import { useLocation, useNavigate, useSearchParams } from "react-router";
import {
  clearCheckoutResult,
  clearCheckoutSummary,
  readCheckoutResult,
  readCheckoutSummary,
  isCheckoutResult,
} from "@/features/payment/model/checkout-result-storage";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { Button, Card } from "@/shared/ui";
import { CheckoutResultPanel } from "@/pages/seat/components/CheckoutResultPanel";
import { DELIVERY_METHOD_OPTIONS, TICKET_TYPE_OPTIONS } from "@/pages/seat/seat-checkout-options";

function formatCurrency(value: number): string {
  return `${value.toLocaleString()}원`;
}

export function PaymentCompletePage() {
  const { state, pathname, search } = useLocation();
  const navigate = useNavigate();
  const returnedResult: unknown = state?.checkoutResult;
  const [searchParams] = useSearchParams();
  const gameId = Number(searchParams.get("gameId") ?? "0");
  const isGameIdValid = Number.isSafeInteger(gameId) && gameId > 0;
  const [dismissed, setDismissed] = useState(false);

  const result = useMemo(
    () => (!dismissed && isGameIdValid ? (isCheckoutResult(returnedResult) && returnedResult.gameId === gameId ? returnedResult : readCheckoutResult(gameId)) : null),
    [dismissed, gameId, isGameIdValid, returnedResult]
  );
  const summary = useMemo(
    () => (!dismissed && isGameIdValid ? readCheckoutSummary(gameId) : null),
    [dismissed, gameId, isGameIdValid]
  );

  const seatPath = isGameIdValid ? `/games/${gameId}/seats` : "/";

  useEffect(() => {
    if (result) {
      clearPaymentDeadline(gameId);
      clearCheckoutDraft(gameId);
      clearBookingWindowHolds(gameId);
    }
  }, [gameId, result]);

  const clearResult = () => {
    clearCheckoutResult();
    clearCheckoutSummary();
    setDismissed(true);
    void navigate({ pathname, search }, { replace: true, state: null });
  };

  return (
    <main className="app-shell">
      <NoticeBanner screen="PAYMENT" />

      <header className="mb-6 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <h1 className="section-title">예매 결과 확인</h1>
        <p className="section-desc">
          예매 결과를 확인하고 다음 단계를 진행해 주세요. 확정 대기 중에는 다시 결제하지 말고 예매 상태를 먼저 확인해 주세요.
        </p>
      </header>

      {result ? (
        <CheckoutResultPanel
          result={result}
          onDismiss={clearResult}
          onResetForRetry={clearResult}
        />
      ) : (
        <Card title="최근 결제 결과를 찾지 못했습니다" description="이미 처리된 결제라면 마이 예매 또는 내 티켓에서 최신 상태를 확인해 주세요.">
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
      {result && state?.storageUnavailable ? <p role="status" className="mb-5 rounded-xl bg-amber-50 p-4 text-sm leading-6 text-amber-900">결제 응답은 확인했지만 브라우저에 결과를 저장하지 못했습니다. 다시 결제하지 말고 마이 예매에서 최신 상태를 확인해 주세요.</p> : null}

      <Card
        title="선택한 예매 정보"
        description={summary ? "결제 진입 시 선택한 내용입니다. 최종 예매 상태는 위 결과와 내 티켓에서 확인해 주세요." : "저장된 예매 선택 정보가 없습니다."}
      >
        {summary ? (
          <div className="space-y-3">
            <div className="grid gap-2 text-sm text-ink-800 sm:grid-cols-2 lg:grid-cols-4">
              <p>좌석 수: {summary.seats.length}석</p>
              <p>총 금액: {formatCurrency(summary.totalAmount)}</p>
              <p>
                환불 기준:{" "}
                {summary.refundDeadlineMinutes === null
                  ? "마이 예매에서 확인"
                  : `경기 시작 ${summary.refundDeadlineMinutes}분 전까지`}
              </p>
            </div>

            {summary.seats.length > 0 ? (
              <ul className="grid gap-2 text-sm text-ink-800 sm:grid-cols-2">
                {summary.seats.map((seat) => (
                  <li key={seat.seatId} className="rounded-xl border border-line-200 bg-white/80 px-3 py-2">
                    <p>{seat.label} · {formatCurrency(seat.price)}</p>
                    <p className="mt-2 text-xs leading-6 text-ink-600">{TICKET_TYPE_OPTIONS.find((option) => option.value === seat.ticketType)?.label ?? "권종은 내 티켓에서 확인"} · {DELIVERY_METHOD_OPTIONS.find((option) => option.value === seat.deliveryMethod)?.label ?? "수령 방식은 내 티켓에서 확인"}{seat.promotionCode ? ` · 쿠폰 ${seat.promotionCode}` : ""}</p>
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
