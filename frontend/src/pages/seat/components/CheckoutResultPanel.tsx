import { Link } from "react-router";
import type { PaymentCheckoutCompleteResponse } from "@/features/payment/model/types";
import { Button, Card } from "@/shared/ui";

interface CheckoutResultPanelProps {
  result: PaymentCheckoutCompleteResponse;
  onDismiss: () => void;
  onResetForRetry?: () => void;
}

function toResultTitle(result: PaymentCheckoutCompleteResponse): string {
  switch (result.checkoutResult) {
    case "SUCCESS":
      if (!result.allApplied) {
        return "예매 결과를 일부 확인해야 합니다";
      }
      return hasReservationSyncPending(result) ? "결제가 접수되었습니다" : "예매가 완료되었습니다";
    case "FAIL":
      return "결제가 실패 처리되었습니다";
    case "CANCEL":
      return "결제가 취소되었습니다";
  }
}

function toResultDescription(result: PaymentCheckoutCompleteResponse): string {
  if (result.checkoutResult === "SUCCESS") {
    if (hasReservationSyncPending(result)) {
      return "결제는 접수되었고 예매 확정 처리를 진행 중입니다. 잠시 후 내 티켓 또는 마이 예매에서 최신 상태를 확인하세요.";
    }
    return result.allApplied
      ? "결제와 예매 확정이 반영되었습니다. 내 티켓 또는 마이 예매에서 최신 상태를 확인하세요."
      : "일부 결제 결과가 반영되지 않았습니다. 마이 예매에서 최신 상태를 확인하고 필요하면 다시 시도하세요.";
  }

  if (result.checkoutResult === "FAIL") {
    return "결제가 실패되어 좌석 상태가 복구될 수 있습니다. 좌석 화면에서 다시 선택하거나 마이 예매에서 처리 상태를 확인하세요.";
  }

  return "결제가 취소되었습니다. 다시 예매하려면 좌석을 새로 선택해 주세요.";
}

function panelClass(result: PaymentCheckoutCompleteResponse): string {
  if (
    result.checkoutResult === "SUCCESS" &&
    result.allApplied &&
    !hasReservationSyncPending(result)
  ) {
    return "border-emerald-200 bg-emerald-50";
  }
  if (result.checkoutResult === "SUCCESS") {
    return "border-amber-200 bg-amber-50";
  }
  return "border-red-100 bg-red-50";
}

function hasReservationSyncPending(result: PaymentCheckoutCompleteResponse): boolean {
  return result.payments.some((payment) => payment.reservationStatePending === true);
}

export function CheckoutResultPanel({
  result,
  onDismiss,
  onResetForRetry,
}: CheckoutResultPanelProps) {
  const seatPath = `/games/${result.gameId}/seats`;
  const isFinalSuccess =
    result.checkoutResult === "SUCCESS" && result.allApplied && !hasReservationSyncPending(result);
  const isConfirmationPending =
    result.checkoutResult === "SUCCESS" && result.allApplied && hasReservationSyncPending(result);

  return (
    <Card
      title={toResultTitle(result)}
      description={toResultDescription(result)}
      className={`mb-4 ${panelClass(result)}`}
    >
      <div className="space-y-3">
        <div className="grid gap-2 text-sm text-ink-800 sm:grid-cols-3">
          <p>처리 결과: {result.checkoutResult}</p>
          <p>
            반영 완료: {result.appliedCount}/{result.payments.length}건
          </p>
          <p>전체 반영: {result.allApplied ? "예" : "아니오"}</p>
        </div>

        {result.payments.length > 0 ? (
          <ul className="space-y-1 rounded-xl border border-white/70 bg-white/70 p-3 text-xs text-ink-700">
            {result.payments.map((payment) => (
              <li key={payment.paymentRequestId}>
                {payment.seatId ? `${payment.seatId}번 좌석 · ` : ""}
                {payment.paymentRequestId} · payment={payment.paymentStatus ?? "-"} · reservation=
                {payment.reservationStatus ?? "-"} · seat={payment.seatStatus ?? "-"}
                {payment.reservationStatePending ? " · 예매 확정 처리 중" : ""}
                {!payment.applied && payment.ignoredReason ? ` · ${payment.ignoredReason}` : ""}
              </li>
            ))}
          </ul>
        ) : null}

        <div className="flex flex-wrap gap-2">
          {isFinalSuccess ? (
            <Link to="/tickets">
              <Button type="button">내 티켓 확인</Button>
            </Link>
          ) : isConfirmationPending ? (
            <Link to="/bookings">
              <Button type="button">예매 상태 확인</Button>
            </Link>
          ) : (
            <Link to={seatPath}>
              <Button type="button" onClick={onResetForRetry}>
                좌석 다시 선택
              </Button>
            </Link>
          )}
          <Link to="/bookings">
            <Button type="button" variant="ghost">
              마이 예매 확인
            </Button>
          </Link>
          <Link to="/notifications">
            <Button type="button" variant="ghost">
              알림 확인
            </Button>
          </Link>
          <Link to="/">
            <Button type="button" variant="ghost">
              홈으로
            </Button>
          </Link>
          <Button type="button" variant="ghost" onClick={onDismiss}>
            안내 닫기
          </Button>
        </div>
      </div>
    </Card>
  );
}
