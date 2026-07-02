import type { SeatGroup } from "@/features/seat/model/seat-selection";
import type { SeatItem } from "@/features/seat/model/types";
import { Card } from "@/shared/ui";
import { formatCurrency, seatColor, toSeatStatusLabel } from "../seat-display";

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

interface SeatGroupSummary {
  total: number;
  available: number;
  held: number;
  booked: number;
  minPrice: number;
  maxPrice: number;
  grades: string[];
}

function getGroupSummary(seats: SeatItem[]): SeatGroupSummary {
  const prices = seats.map((seat) => seat.price);
  return {
    total: seats.length,
    available: seats.filter((seat) => seat.status === "AVAILABLE").length,
    held: seats.filter((seat) => seat.status === "HELD").length,
    booked: seats.filter((seat) => seat.status === "BOOKED").length,
    minPrice: prices.length > 0 ? Math.min(...prices) : 0,
    maxPrice: prices.length > 0 ? Math.max(...prices) : 0,
    grades: Array.from(new Set(seats.map((seat) => seat.grade))).sort(),
  };
}

function formatPriceRange(summary: SeatGroupSummary): string {
  if (summary.minPrice === summary.maxPrice) {
    return formatCurrency(summary.minPrice);
  }
  return `${formatCurrency(summary.minPrice)} ~ ${formatCurrency(summary.maxPrice)}`;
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
      {filteredSeatCount > 0 ? (
        <Card title="좌석맵 이용 팁" description="구역별 요약을 보고 원하는 좌석을 빠르게 선택하세요.">
          <div className="grid gap-3 text-sm text-ink-700 md:grid-cols-3">
            <div className="rounded-xl border border-line-200 bg-slate-50 p-3">
              <p className="font-semibold text-ink-900">1. 구역/행 요약 확인</p>
              <p className="mt-1 text-xs leading-5">
                각 카드 상단에서 선택 가능 좌석, 가격 범위, 등급을 먼저 확인할 수 있습니다.
              </p>
            </div>
            <div className="rounded-xl border border-line-200 bg-slate-50 p-3">
              <p className="font-semibold text-ink-900">2. 모바일 선택</p>
              <p className="mt-1 text-xs leading-5">
                좌석 버튼은 엄지로 누르기 쉽도록 크게 표시됩니다. 선택 후 상단 요약에서 금액을 확인하세요.
              </p>
            </div>
            <div className="rounded-xl border border-line-200 bg-slate-50 p-3">
              <p className="font-semibold text-ink-900">3. 시야/주의사항</p>
              <p className="mt-1 text-xs leading-5">
                응원석, 가족석, 휠체어석, 테이블석 안내와 시야 이미지는 상단 구역 안내에서 확인하세요.
              </p>
            </div>
          </div>
        </Card>
      ) : null}
      {filteredSeatCount === 0 ? (
        <Card title="표시할 좌석이 없습니다">
          <p className="text-sm text-ink-700">
            현재 필터 조건에 맞는 좌석이 없습니다. 필터를 초기화하거나 다른 조건을 선택해 주세요.
          </p>
        </Card>
      ) : null}
      {groups.map((group) => {
        const summary = getGroupSummary(group.seats);

        return (
          <Card
            key={group.key}
            title={group.key}
            description={`선택 가능 ${summary.available}석 · 가격 ${formatPriceRange(summary)} · 등급 ${
              summary.grades.join(", ") || "-"
            }`}
          >
            <div className="mb-4 grid gap-2 text-xs text-ink-700 sm:grid-cols-4">
              <div className="rounded-xl border border-emerald-100 bg-emerald-50 px-3 py-2">
                <p className="font-semibold text-emerald-900">선택 가능</p>
                <p className="mt-1">{summary.available}/{summary.total}석</p>
              </div>
              <div className="rounded-xl border border-amber-100 bg-amber-50 px-3 py-2">
                <p className="font-semibold text-amber-900">선점 중</p>
                <p className="mt-1">{summary.held}석</p>
              </div>
              <div className="rounded-xl border border-red-100 bg-red-50 px-3 py-2">
                <p className="font-semibold text-red-900">예매 완료</p>
                <p className="mt-1">{summary.booked}석</p>
              </div>
              <div className="rounded-xl border border-line-200 bg-slate-50 px-3 py-2">
                <p className="font-semibold text-ink-900">등급/가격</p>
                <p className="mt-1">
                  {summary.grades.join(", ") || "-"} · {formatPriceRange(summary)}
                </p>
              </div>
            </div>

            <div className="grid grid-cols-[repeat(auto-fill,minmax(3rem,1fr))] gap-2 sm:flex sm:flex-wrap">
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
        );
      })}
    </section>
  );
}
