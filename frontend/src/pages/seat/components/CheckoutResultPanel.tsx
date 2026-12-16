import { BookingLink as Link } from "@/features/seat/ui/BookingLink";
import { isBookingWindow } from "@/features/seat/ui/booking-window";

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
      : "일부 결제 결과가 반영되지 않았습니다. 중복 결제를 피하려면 마이 예매에서 최신 상태를 먼저 확인해 주세요.";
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
  const needsStatusCheck = result.checkoutResult === "SUCCESS" && !isFinalSuccess;

  return (
    <Card
      title={toResultTitle(result)}
      description={toResultDescription(result)}
      className={`mb-4 ${panelClass(result)}`}
    >
      <div className="space-y-6">
        <p className="text-lg font-black">{isFinalSuccess ? "이제 경기장에서 만나요." : needsStatusCheck ? "다시 결제하지 마세요. 예매 상태를 먼저 확인해 주세요." : "예매 상태를 확인한 후 다시 진행해 주세요."}</p>
        <div className="flex flex-wrap gap-3">
          {isFinalSuccess ? (
            <Link to="/tickets">
              <Button type="button">내 티켓 확인</Button>
            </Link>
          ) : needsStatusCheck ? (
            <Link to="/bookings">
              <Button type="button">예매 상태 확인</Button>
            </Link>
          ) : (
            <Link to="/sports" className="ticket-pass-action" onClick={onResetForRetry}>경기 목록으로</Link>
          )}
          {result.checkoutResult !== "SUCCESS" ? <Link to={seatPath}><Button type="button" variant="ghost" onClick={onResetForRetry}>좌석 다시 선택</Button></Link> : null}
          {!needsStatusCheck ? <>
          <Link to="/bookings">
            <Button type="button" variant="ghost">
              마이 예매 확인
            </Button>
          </Link>
          </> : null}
          {!isBookingWindow() ? <Link to="/notifications">
            <Button type="button" variant="ghost">
              알림 확인
            </Button>
          </Link> : null}
          {!isBookingWindow() ? <Link to="/">
            <Button type="button" variant="ghost">
              홈으로
            </Button>
          </Link> : null}
          <Button type="button" variant="ghost" onClick={onDismiss}>
            안내 닫기
          </Button>
        </div>
        {isBookingWindow() ? <p className="text-xs text-ink-600">내 티켓과 예매 내역은 원래 창에서 열립니다.</p> : null}
      </div>
    </Card>
  );
}
