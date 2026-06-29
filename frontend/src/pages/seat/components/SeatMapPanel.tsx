import type { SeatGroup } from "@/features/seat/model/seat-selection";
import type { SeatItem } from "@/features/seat/model/types";
import { Card } from "@/shared/ui";
import { seatColor, toSeatStatusLabel } from "../seat-display";

interface SeatMapPanelProps {
  groups: SeatGroup[];
  filteredSeatCount: number;
  maxHoldCount: number;
  myHeldSeatCount: number;
  selectedSeatIds: number[];
  selectedSeatIdSet: Set<number>;
  activeHoldSeat: SeatItem | null;
  batchHolding: boolean;
  cancellingHoldSeatId: number | null;
  paymentAction: "ENTRY" | "REFUND" | null;
  isSeatRoomAdmitted: boolean;
  isGameCanceled: boolean;
  onSeatClick: (seat: SeatItem) => void;
}

export function SeatMapPanel({
  groups,
  filteredSeatCount,
  maxHoldCount,
  myHeldSeatCount,
  selectedSeatIds,
  selectedSeatIdSet,
  activeHoldSeat,
  batchHolding,
  cancellingHoldSeatId,
  paymentAction,
  isSeatRoomAdmitted,
  isGameCanceled,
  onSeatClick,
}: SeatMapPanelProps) {
  return (
    <section className="grid gap-4">
      {filteredSeatCount === 0 ? (
        <Card title="표시할 좌석이 없습니다">
          <p className="text-sm text-ink-700">
            현재 필터 조건에 맞는 좌석이 없습니다. 필터를 초기화하거나 다른 조건을 선택해 주세요.
          </p>
        </Card>
      ) : null}
      {groups.map((group) => (
        <Card key={group.key} title={group.key}>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(2.75rem,1fr))] gap-2 sm:flex sm:flex-wrap">
            {group.seats.map((seat) => {
              const isMine = seat.heldByMe;
              const isActiveSeat = activeHoldSeat?.seatId === seat.seatId;
              const isSelected = selectedSeatIdSet.has(seat.seatId);
              const holdLimitReached = myHeldSeatCount + selectedSeatIds.length >= maxHoldCount;

              const canToggleMyHold =
                isMine &&
                seat.status === "HELD" &&
                seat.holdReservationId !== null &&
                !batchHolding &&
                cancellingHoldSeatId === null &&
                paymentAction === null &&
                isSeatRoomAdmitted &&
                !isGameCanceled;

              const canHoldNewSeat =
                !isMine &&
                seat.status === "AVAILABLE" &&
                (!holdLimitReached || isSelected) &&
                !batchHolding &&
                cancellingHoldSeatId === null &&
                paymentAction === null &&
                isSeatRoomAdmitted &&
                !isGameCanceled;

              const canSelect = canToggleMyHold || canHoldNewSeat;
              const isDisabled = !canSelect;
              const pricingTitle =
                seat.discountAmount && seat.discountAmount > 0
                  ? `, basePrice=${seat.basePrice ?? seat.price}, discount=${seat.discountAmount}, policy=${
                      seat.pricingPolicyName ?? "-"
                    }`
                  : "";

              const disabledReason = batchHolding
                ? "Batch Hold 처리 중"
                : isGameCanceled
                  ? "취소된 경기"
                  : !isSeatRoomAdmitted
                    ? "좌석 선택방 입장 전"
                    : cancellingHoldSeatId !== null
                      ? "Hold 해제 처리 중"
                      : paymentAction !== null
                        ? "결제 처리 중"
                        : !isMine && seat.status === "AVAILABLE" && holdLimitReached
                          ? `최대 ${maxHoldCount}개 Hold까지 가능`
                          : isMine && seat.holdReservationId === null
                            ? "해제 정보 없음"
                            : seat.status !== "AVAILABLE" && !isMine
                              ? "선택 불가 상태"
                              : "";

              return (
                <button
                  key={seat.seatId}
                  type="button"
                  className={`min-h-11 min-w-11 rounded-xl px-3 py-2 text-xs font-semibold transition-opacity ${
                    isSelected ? "bg-sky-600 text-white" : seatColor(seat.status, isMine)
                  } ${
                    isMine || isSelected || isActiveSeat
                      ? "ring-2 ring-blue-600 ring-offset-2 ring-offset-white"
                      : ""
                  } ${isDisabled ? "cursor-not-allowed opacity-70" : "hover:opacity-90"}`}
                  title={`status=${toSeatStatusLabel(seat.status)}, grade=${seat.grade}, price=${seat.price}${pricingTitle}${
                    disabledReason ? `, reason=${disabledReason}` : ""
                  }`}
                  onClick={() => onSeatClick(seat)}
                  disabled={isDisabled}
                >
                  {seat.seatNumber}
                </button>
              );
            })}
          </div>
        </Card>
      ))}
    </section>
  );
}
