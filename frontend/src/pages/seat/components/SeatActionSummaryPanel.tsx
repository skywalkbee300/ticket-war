import type { SeatSelectionSummary } from "@/features/seat/model/seat-selection";
import type { SeatItem } from "@/features/seat/model/types";
import { Button } from "@/shared/ui";
import { formatCurrency, formatSeatLabel, toRemainingSeconds } from "../seat-display";

type PaymentAction = "ENTRY" | "REFUND" | null;

interface RefundablePaymentRequest {
  seatId: number;
  paymentRequestId: string;
}

interface SeatActionSummaryPanelProps {
  maxHoldCount: number;
  maxSelectableSeatCount: number;
  selectedSeatIds: number[];
  selectedSeatSummary: SeatSelectionSummary;
  myHeldSeats: SeatItem[];
  activeHoldSeat: SeatItem | null;
  batchHolding: boolean;
  cancellingHoldSeatId: number | null;
  paymentAction: PaymentAction;
  queueReentrying: boolean;
  queueReentryRequired: boolean;
  isSeatRoomAdmitted: boolean;
  isGameCanceled: boolean;
  refundDeadlineMinutes: number | null;
  refundablePaymentRequests: RefundablePaymentRequest[];
  onBatchHold: () => void;
  onReleaseHold: () => void;
  onPaymentEntry: () => void;
  onOpenPaymentRefundConfirm: () => void;
}

function toDeliveryMethodLabel(value: string | null | undefined): string {
  if (value === "MOBILE_QR") {
    return "모바일 QR";
  }
  if (value === "PAPER_PICKUP") {
    return "현장 종이 수령";
  }
  if (value === "BOX_OFFICE_PAPER") {
    return "현장 판매 종이 티켓";
  }
  return value ?? "-";
}

export function SeatActionSummaryPanel({
  maxHoldCount,
  maxSelectableSeatCount,
  selectedSeatIds,
  selectedSeatSummary,
  myHeldSeats,
  activeHoldSeat,
  batchHolding,
  cancellingHoldSeatId,
  paymentAction,
  queueReentrying,
  queueReentryRequired,
  isSeatRoomAdmitted,
  isGameCanceled,
  refundDeadlineMinutes,
  refundablePaymentRequests,
  onBatchHold,
  onReleaseHold,
  onPaymentEntry,
  onOpenPaymentRefundConfirm,
}: SeatActionSummaryPanelProps) {
  const heldSeatTotalPrice = myHeldSeats.reduce((sum, seat) => sum + seat.price, 0);
  const selectedDiscountTotal = selectedSeatSummary.seats.reduce(
    (sum, seat) => sum + (seat.discountAmount ?? 0),
    0
  );
  const heldDiscountTotal = myHeldSeats.reduce((sum, seat) => sum + (seat.discountAmount ?? 0), 0);
  const nearestHoldRemainingSeconds =
    myHeldSeats.length > 0
      ? Math.min(...myHeldSeats.map((seat) => toRemainingSeconds(seat.holdExpiresAt)))
      : 0;
  const isHoldExpiringSoon =
    myHeldSeats.length > 0 && nearestHoldRemainingSeconds > 0 && nearestHoldRemainingSeconds <= 30;
  const hasVisibleAction =
    selectedSeatIds.length > 0 || myHeldSeats.length > 0 || refundablePaymentRequests.length > 0;

  if (!hasVisibleAction) {
    return null;
  }

  return (
    <div className="fixed inset-x-0 bottom-0 z-40 border-t border-line-200 bg-white/95 px-4 py-3 shadow-[0_-12px_30px_rgba(15,23,42,0.12)] backdrop-blur">
      <div className="mx-auto grid max-w-6xl gap-3">
        {selectedSeatIds.length > 0 && myHeldSeats.length === 0 ? (
          <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
            <div>
              <p className="text-sm font-semibold text-ink-900">
                선택 좌석 ({selectedSeatIds.length}/{maxSelectableSeatCount})
              </p>
              <p className="mt-1 text-xs text-ink-700">
                {selectedSeatSummary.seats.map(formatSeatLabel).join(", ")}
              </p>
              <div className="mt-1 flex flex-wrap gap-x-3 gap-y-1 text-xs">
                <span className="font-semibold text-brand-700">
                  예상 금액 {formatCurrency(selectedSeatSummary.totalPrice)}
                </span>
                <span className="text-ink-600">권종/쿠폰/수령 방식은 결제 단계에서 확인</span>
                {selectedDiscountTotal > 0 ? (
                  <span className="text-emerald-700">
                    가격 정책 할인 -{formatCurrency(selectedDiscountTotal)}
                  </span>
                ) : null}
              </div>
            </div>
            <Button
              type="button"
              className="w-full lg:w-auto"
              onClick={onBatchHold}
              disabled={
                batchHolding ||
                cancellingHoldSeatId !== null ||
                paymentAction !== null ||
                queueReentrying ||
                queueReentryRequired ||
                !isSeatRoomAdmitted ||
                isGameCanceled
              }
            >
              {batchHolding ? "좌석 선점 중..." : `다음 단계 (${selectedSeatIds.length}석)`}
            </Button>
          </div>
        ) : null}

        {myHeldSeats.length > 0 ? (
          <div className="flex flex-col gap-3 rounded-2xl border border-blue-100 bg-blue-50/80 p-3 lg:flex-row lg:items-start lg:justify-between">
            <div>
              <p className="text-sm font-semibold text-blue-900">
                결제 전 확인 ({myHeldSeats.length}/{maxHoldCount}석 선점 중)
              </p>
              <p className="mt-1 text-xs text-ink-700">
                {myHeldSeats
                  .map((seat) => `${formatSeatLabel(seat)} · ${toRemainingSeconds(seat.holdExpiresAt)}초 남음`)
                  .join(", ")}
              </p>
              <div className="mt-3 grid gap-1 text-xs text-ink-700 sm:grid-cols-2">
                <p>결제 대상 좌석: {myHeldSeats.map(formatSeatLabel).join(", ")}</p>
                <p>총 결제 예정 금액: {formatCurrency(heldSeatTotalPrice)}</p>
                <p>
                  수령 방식:{" "}
                  {Array.from(
                    new Set(
                      myHeldSeats.map((seat) =>
                        seat.deliveryMethodLabel ?? toDeliveryMethodLabel(seat.deliveryMethod)
                      )
                    )
                  ).join(", ")}
                </p>
                {myHeldSeats.some((seat) => seat.promotionCode) ? (
                  <p>
                    쿠폰:{" "}
                    {Array.from(
                      new Set(myHeldSeats.map((seat) => seat.promotionCode).filter(Boolean))
                    ).join(", ")}
                  </p>
                ) : null}
                {heldDiscountTotal > 0 ? (
                  <p>총 할인 반영: -{formatCurrency(heldDiscountTotal)}</p>
                ) : null}
                <p>
                  결제 가능 남은 시간:{" "}
                  <span className={isHoldExpiringSoon ? "font-semibold text-red-700" : "font-semibold text-blue-800"}>
                    {nearestHoldRemainingSeconds}초
                  </span>
                </p>
                <p>
                  취소/환불 기준:{" "}
                  {refundDeadlineMinutes === null
                    ? "서버 정책 확인 중"
                    : `경기 시작 ${refundDeadlineMinutes}분 전까지 가능`}
                </p>
              </div>
              {isHoldExpiringSoon ? (
                <p className="mt-2 rounded-xl border border-red-100 bg-white/80 px-3 py-2 text-xs font-medium text-red-700">
                  결제 가능 시간이 얼마 남지 않았습니다. 결제창으로 이동하거나 좌석을 다시 선택해 주세요.
                </p>
              ) : (
                <p className="mt-2 text-xs text-ink-700">
                  좌석 선점 후 8분 안에 결제를 완료해 주세요.
                </p>
              )}
              <p className="mt-1 text-xs text-ink-700">내가 선점한 좌석을 다시 클릭하면 선점을 해제합니다.</p>
            </div>

            <div className="flex flex-wrap gap-2 lg:justify-end">
              <Button
                type="button"
                variant="ghost"
                onClick={onReleaseHold}
                disabled={
                  activeHoldSeat === null ||
                  cancellingHoldSeatId !== null ||
                  batchHolding ||
                  paymentAction !== null
                }
              >
                {cancellingHoldSeatId !== null ? "해제 중..." : "선택 좌석 선점 취소"}
              </Button>
              <Button
                type="button"
                onClick={onPaymentEntry}
                disabled={
                  paymentAction !== null ||
                  cancellingHoldSeatId !== null ||
                  batchHolding ||
                  myHeldSeats.length === 0 ||
                  selectedSeatIds.length > 0 ||
                  isGameCanceled
                }
              >
                {paymentAction === "ENTRY" ? "결제창 이동 중..." : `결제창 이동 (${myHeldSeats.length}석)`}
              </Button>
            </div>
          </div>
        ) : null}

        {refundablePaymentRequests.length > 0 ? (
        <div className="flex flex-wrap items-center gap-2 rounded-xl border border-line-200 bg-white/70 p-3">
          <p className="text-sm font-medium text-ink-900">
            최근 결제 완료 좌석 ({refundablePaymentRequests.length}석):{" "}
            {refundablePaymentRequests.map((entry) => `${entry.seatId}번`).join(", ")}
          </p>
          <Button
            type="button"
            variant="ghost"
            onClick={onOpenPaymentRefundConfirm}
            disabled={paymentAction !== null}
          >
            {paymentAction === "REFUND" ? "환불 처리 중..." : "최근 결제 취소/환불"}
          </Button>
          <p className="text-xs text-ink-700">환불 마감 시간이 지나면 취소가 거절될 수 있습니다.</p>
        </div>
        ) : null}
      </div>
    </div>
  );
}
