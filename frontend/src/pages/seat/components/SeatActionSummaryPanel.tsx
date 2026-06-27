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
  refundablePaymentRequests: RefundablePaymentRequest[];
  onBatchHold: () => void;
  onReleaseHold: () => void;
  onPaymentEntry: () => void;
  onOpenPaymentRefundConfirm: () => void;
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
  refundablePaymentRequests,
  onBatchHold,
  onReleaseHold,
  onPaymentEntry,
  onOpenPaymentRefundConfirm,
}: SeatActionSummaryPanelProps) {
  return (
    <>
      <div className="mt-4 rounded-2xl border border-brand-100 bg-white/80 p-4 shadow-sm">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div>
            <p className="text-sm font-semibold text-ink-900">
              선택 좌석 ({selectedSeatIds.length}/{maxSelectableSeatCount})
            </p>
            <p className="mt-1 text-xs text-ink-700">
              {selectedSeatSummary.seats.length > 0
                ? selectedSeatSummary.seats.map(formatSeatLabel).join(", ")
                : "좌석을 선택하면 이곳에 표시됩니다."}
            </p>
            <p className="mt-1 text-xs font-semibold text-brand-700">
              결제 예정 금액: {formatCurrency(selectedSeatSummary.totalPrice)}
            </p>
          </div>
          <Button
            type="button"
            className="w-full lg:w-auto"
            onClick={onBatchHold}
            disabled={
              selectedSeatIds.length === 0 ||
              batchHolding ||
              cancellingHoldSeatId !== null ||
              paymentAction !== null ||
              queueReentrying ||
              queueReentryRequired ||
              !isSeatRoomAdmitted ||
              isGameCanceled
            }
          >
            {batchHolding ? "선택 좌석 Hold 처리 중..." : `선택 좌석 Hold 확정 (${selectedSeatIds.length}석)`}
          </Button>
        </div>
      </div>

      {myHeldSeats.length > 0 ? (
        <div className="mt-2 flex flex-wrap items-center gap-2 rounded-xl border border-blue-100 bg-blue-50/70 p-3">
          <p className="text-sm font-medium text-blue-900">
            내 Hold 좌석 ({myHeldSeats.length}/{maxHoldCount}):{" "}
            {myHeldSeats
              .map((seat) => `${seat.seatId}번 (${toRemainingSeconds(seat.holdExpiresAt)}초)`)
              .join(", ")}
          </p>
          <p className="text-xs text-ink-700">내 Hold 좌석을 다시 클릭하면 해당 Hold를 해제합니다.</p>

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
            {cancellingHoldSeatId !== null ? "해제 중..." : "선택 Hold 취소"}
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
      ) : null}

      {refundablePaymentRequests.length > 0 ? (
        <div className="mt-2 flex flex-wrap items-center gap-2 rounded-xl border border-line-200 bg-white/70 p-3">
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

      {refundablePaymentRequests.length > 0 ? (
        <p className="mt-1 text-xs text-ink-600">
          환불 가능 요청 ID:{" "}
          {refundablePaymentRequests
            .map((entry) => `${entry.seatId}번(${entry.paymentRequestId.slice(0, 12)}...)`)
            .join(", ")}
        </p>
      ) : null}
    </>
  );
}
