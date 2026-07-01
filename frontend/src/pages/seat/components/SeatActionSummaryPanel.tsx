import type { SeatSelectionSummary } from "@/features/seat/model/seat-selection";
import type { SeatItem, TicketDeliveryMethod, TicketType } from "@/features/seat/model/types";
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
  ticketType: TicketType;
  promotionCode: string;
  deliveryMethod: TicketDeliveryMethod;
  onTicketTypeChange: (ticketType: TicketType) => void;
  onPromotionCodeChange: (promotionCode: string) => void;
  onDeliveryMethodChange: (deliveryMethod: TicketDeliveryMethod) => void;
  onBatchHold: () => void;
  onReleaseHold: () => void;
  onPaymentEntry: () => void;
  onOpenPaymentRefundConfirm: () => void;
}

const TICKET_TYPE_OPTIONS: Array<{ value: TicketType; label: string; guide: string }> = [
  { value: "ADULT", label: "성인", guide: "기본 권종" },
  { value: "YOUTH", label: "청소년", guide: "청소년 할인 정책 적용 가능" },
  { value: "CHILD", label: "어린이", guide: "어린이 할인 정책 적용 가능" },
  { value: "SENIOR", label: "경로", guide: "경로 우대 정책 적용 가능" },
  { value: "DISABLED", label: "장애인", guide: "우대 권종 증빙 확인 대상" },
  { value: "MERIT", label: "국가유공자", guide: "우대 권종 증빙 확인 대상" },
];

const DELIVERY_METHOD_OPTIONS: Array<{
  value: TicketDeliveryMethod;
  label: string;
  guide: string;
}> = [
  {
    value: "MOBILE_QR",
    label: "모바일 QR",
    guide: "QR 티켓으로 입장하며 현장 종이 출력은 지원하지 않습니다.",
  },
  {
    value: "PAPER_PICKUP",
    label: "현장 종이 수령",
    guide: "온라인 예매 후 현장에서 종이 티켓을 수령합니다. 모바일 QR은 비활성화됩니다.",
  },
];

function toTicketTypeLabel(value: string | null | undefined): string {
  return TICKET_TYPE_OPTIONS.find((option) => option.value === value)?.label ?? value ?? "-";
}

function toDeliveryMethodLabel(value: string | null | undefined): string {
  return DELIVERY_METHOD_OPTIONS.find((option) => option.value === value)?.label ?? value ?? "-";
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
  ticketType,
  promotionCode,
  deliveryMethod,
  onTicketTypeChange,
  onPromotionCodeChange,
  onDeliveryMethodChange,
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
  const selectedTicketType = TICKET_TYPE_OPTIONS.find((option) => option.value === ticketType);
  const selectedDeliveryMethod = DELIVERY_METHOD_OPTIONS.find(
    (option) => option.value === deliveryMethod
  );

  return (
    <>
      <div className="mt-4 rounded-2xl border border-amber-100 bg-amber-50/70 p-4 shadow-sm">
        <div className="grid gap-3 lg:grid-cols-[1fr_1fr_1.2fr]">
          <label className="text-xs font-semibold text-ink-800">
            권종
            <select
              className="mt-1 h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
              value={ticketType}
              onChange={(event) => onTicketTypeChange(event.target.value as TicketType)}
              disabled={myHeldSeats.length > 0}
            >
              {TICKET_TYPE_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
          <label className="text-xs font-semibold text-ink-800">
            쿠폰/프로모션 코드
            <input
              className="mt-1 h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm uppercase text-ink-900"
              value={promotionCode}
              onChange={(event) => onPromotionCodeChange(event.target.value)}
              placeholder="예: OPENING10"
              disabled={myHeldSeats.length > 0}
            />
          </label>
          <label className="text-xs font-semibold text-ink-800">
            티켓 수령 방식
            <select
              className="mt-1 h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
              value={deliveryMethod}
              onChange={(event) => onDeliveryMethodChange(event.target.value as TicketDeliveryMethod)}
              disabled={myHeldSeats.length > 0}
            >
              {DELIVERY_METHOD_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
        </div>
        <div className="mt-3 grid gap-2 text-xs text-ink-700 lg:grid-cols-3">
          <p>{selectedTicketType?.guide ?? "권종 기준으로 가격 정책이 적용됩니다."}</p>
          <p>
            쿠폰은 Hold 확정 시 검증되며, 이미 사용 중이거나 사용 완료된 코드는 거절됩니다.
            {promotionCode.trim() ? ` 입력값: ${promotionCode.trim().toUpperCase()}` : ""}
          </p>
          <p>{selectedDeliveryMethod?.guide ?? "선택한 수령 방식이 티켓에 저장됩니다."}</p>
        </div>
        {myHeldSeats.length > 0 ? (
          <p className="mt-2 text-xs font-medium text-amber-800">
            Hold 이후에는 권종/쿠폰/수령 방식을 변경할 수 없습니다. 변경하려면 Hold를 해제하고 다시 선택해 주세요.
          </p>
        ) : null}
      </div>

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
              기본 예상 금액: {formatCurrency(selectedSeatSummary.totalPrice)}
            </p>
            <p className="mt-1 text-xs text-ink-600">
              권종/쿠폰/수령 방식은 Hold 확정 시 서버에서 검증되며, 최종 결제 금액은 Hold 후 확정됩니다.
            </p>
            {selectedDiscountTotal > 0 ? (
              <p className="mt-1 text-xs text-emerald-700">
                가격 정책 할인 반영: -{formatCurrency(selectedDiscountTotal)}
              </p>
            ) : null}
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
        <div className="mt-2 rounded-2xl border border-blue-100 bg-blue-50/70 p-4">
          <div className="flex flex-col gap-3 lg:flex-row lg:items-start lg:justify-between">
            <div>
              <p className="text-sm font-semibold text-blue-900">
                결제 전 확인 ({myHeldSeats.length}/{maxHoldCount}석 Hold 중)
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
                  권종:{" "}
                  {Array.from(new Set(myHeldSeats.map((seat) => toTicketTypeLabel(seat.ticketType))))
                    .join(", ")}
                </p>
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
                  가장 짧은 Hold 남은 시간:{" "}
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
                  Hold 만료가 임박했습니다. 결제창으로 이동하거나 좌석을 다시 선택해 주세요.
                </p>
              ) : (
                <p className="mt-2 text-xs text-ink-700">
                  결제창으로 이동하면 좌석 선택방 슬롯은 반환되고, 결제 세션 기준으로 진행됩니다.
                </p>
              )}
              <p className="mt-1 text-xs text-ink-700">내 Hold 좌석을 다시 클릭하면 해당 Hold를 해제합니다.</p>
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
          </div>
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
