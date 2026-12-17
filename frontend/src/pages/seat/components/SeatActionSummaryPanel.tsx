import type { SeatSelectionSummary } from "@/features/seat/model/seat-selection";
import { Button } from "@/shared/ui";
import { formatCurrency, formatSeatLabel } from "../seat-display";

type PaymentAction = "ENTRY" | "REFUND" | null;

interface RefundablePaymentRequest {
  seatId: number;
  paymentRequestId: string;
}

interface SeatActionSummaryPanelProps {
  maxSelectableSeatCount: number;
  selectedSeatIds: number[];
  selectedSeatSummary: SeatSelectionSummary;
  batchHolding: boolean;
  cancellingHoldSeatId: number | null;
  paymentAction: PaymentAction;
  queueReentrying: boolean;
  queueReentryRequired: boolean;
  isSeatRoomAdmitted: boolean;
  isGameCanceled: boolean;
  refundablePaymentRequests: RefundablePaymentRequest[];
  onBatchHold: () => void;
  onOpenPaymentRefundConfirm: () => void;
}

export function SeatActionSummaryPanel({
  maxSelectableSeatCount,
  selectedSeatIds,
  selectedSeatSummary,
  batchHolding,
  cancellingHoldSeatId,
  paymentAction,
  queueReentrying,
  queueReentryRequired,
  isSeatRoomAdmitted,
  isGameCanceled,
  refundablePaymentRequests,
  onBatchHold,
  onOpenPaymentRefundConfirm,
}: SeatActionSummaryPanelProps) {
  const hasVisibleAction = selectedSeatIds.length > 0 || refundablePaymentRequests.length > 0;

  if (!hasVisibleAction) {
    return null;
  }

  return (
    <div className="fixed inset-x-0 bottom-0 z-40 border-t border-line-200 bg-white/95 px-4 pb-[max(1rem,env(safe-area-inset-bottom))] pt-4 shadow-[0_-4px_16px_rgba(15,23,42,0.05)] backdrop-blur">
      <div className="mx-auto grid max-w-6xl gap-3">
        {selectedSeatIds.length > 0 ? (
          <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
            <div>
              <p className="text-sm font-black text-ink-900">
                선택 좌석 ({selectedSeatIds.length}/{maxSelectableSeatCount})
              </p>
              <p className="mt-1 max-w-2xl truncate text-xs text-ink-700" title={selectedSeatSummary.seats.map(formatSeatLabel).join(", ")}>
                {selectedSeatSummary.seats.map(formatSeatLabel).join(", ")}
              </p>
              <div className="mt-1 flex flex-wrap gap-x-3 gap-y-1 text-xs">
                <span className="font-semibold text-brand-700">
                  예상 금액 {formatCurrency(selectedSeatSummary.totalPrice)}
                </span>
                <span className="hidden text-ink-600 sm:inline">
                  다음 단계를 누르면 좌석을 먼저 선점한 뒤 권종/할인 단계로 이동합니다.
                </span>
              </div>
            </div>
            <Button
              type="button"
              className="min-h-12 w-full lg:w-auto lg:min-w-48"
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
