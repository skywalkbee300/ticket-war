import type { SeatGroup } from "@/features/seat/model/seat-selection";
import type { SeatItem } from "@/features/seat/model/types";
import { Card } from "@/shared/ui";
import { formatCurrency, gradeDotColor, toSeatStatusLabel } from "../seat-display";

interface SeatMapPanelProps {
  allSeats: SeatItem[];
  groups: SeatGroup[];
  filteredSeatCount: number;
  selectedSection: string;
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
  onSectionSelect: (section: string) => void;
  onSeatClick: (seat: SeatItem) => void;
}

interface SeatGroupSummary {
  total: number;
  available: number;
  minPrice: number;
  maxPrice: number;
}

function getGroupSummary(seats: SeatItem[]): SeatGroupSummary {
  const prices = seats.map((seat) => seat.price);
  return {
    total: seats.length,
    available: seats.filter((seat) => seat.status === "AVAILABLE").length,
    minPrice: prices.length > 0 ? Math.min(...prices) : 0,
    maxPrice: prices.length > 0 ? Math.max(...prices) : 0,
  };
}

function formatPriceRange(summary: SeatGroupSummary): string {
  if (summary.minPrice === summary.maxPrice) {
    return formatCurrency(summary.minPrice);
  }
  return `${formatCurrency(summary.minPrice)} ~ ${formatCurrency(summary.maxPrice)}`;
}

function getGridColumnCount(seatCount: number): number {
  if (seatCount <= 12) {
    return Math.max(4, seatCount);
  }
  return Math.min(18, Math.max(8, Math.ceil(Math.sqrt(seatCount) * 1.25)));
}

function getSeatDotClass(seat: SeatItem, isMine: boolean, isSelected: boolean): string {
  if (isSelected) {
    return "bg-red-600 ring-2 ring-red-300 ring-offset-1 ring-offset-white";
  }
  if (isMine) {
    return "bg-blue-500 ring-2 ring-blue-200 ring-offset-1 ring-offset-white";
  }
  if (seat.status === "HELD") {
    return "bg-amber-300";
  }
  if (seat.status === "BOOKED") {
    return "bg-slate-200";
  }
  if (seat.status !== "AVAILABLE") {
    return "bg-slate-300";
  }
  return gradeDotColor(seat.grade);
}

function SectionSelectionEmptyState({ totalSeatCount }: { totalSeatCount: number }) {
  return (
    <div className="grid min-h-[28rem] place-items-center rounded-2xl border border-dashed border-line-200 bg-white px-6 py-10 text-center">
      <div className="max-w-md">
        <p className="text-xs font-black uppercase tracking-[0.18em] text-red-600">구역 선택 필요</p>
        <h3 className="mt-2 text-2xl font-black tracking-[-0.04em] text-ink-900">
          오른쪽에서 구역을 선택해 주세요
        </h3>
        <p className="mt-3 text-sm leading-6 text-ink-700">
          구역을 선택하면 이 영역에 해당 위치의 포도알 좌석만 표시됩니다. 처음 화면에서는 전체 구역
          목록을 반복해서 보여주지 않습니다.
        </p>
        <div className="mt-5 rounded-2xl border border-line-200 bg-slate-50 px-4 py-3 text-sm font-bold text-ink-700">
          전체 좌석 {totalSeatCount.toLocaleString()}석
        </div>
      </div>
    </div>
  );
}

function SeatDetailHeader({
  selectedSection,
  onSectionSelect,
}: {
  selectedSection: string;
  onSectionSelect: (section: string) => void;
}) {
  return (
    <div className="mb-4 flex items-center justify-between gap-3 rounded-2xl border border-line-200 bg-white px-4 py-3 shadow-sm">
      <div>
        <p className="text-xs font-black uppercase tracking-[0.18em] text-red-600">좌석 상세</p>
        <p className="mt-1 text-sm font-bold text-ink-800">
          {selectedSection === "ALL" ? "전체 구역 좌석을 표시 중입니다." : `${selectedSection} 좌석을 표시 중입니다.`}
        </p>
      </div>
      {selectedSection !== "ALL" ? (
        <button
          type="button"
          className="rounded-xl border border-line-200 bg-white px-3 py-2 text-xs font-bold text-ink-800 shadow-sm hover:bg-slate-50"
          onClick={() => onSectionSelect("ALL")}
        >
          전체 구장 보기
        </button>
      ) : null}
    </div>
  );
}

export function SeatMapPanel({
  allSeats,
  groups,
  filteredSeatCount,
  selectedSection,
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
  onSectionSelect,
  onSeatClick,
}: SeatMapPanelProps) {
  const shouldShowSeatDetail = selectedSection !== "ALL" || allSeats.length <= 80;

  return (
    <section className="overflow-hidden rounded-2xl border border-line-200 bg-white shadow-sm">
      <div className="border-b border-line-200 bg-slate-50 px-4 py-3">
        <p className="text-xs font-black uppercase tracking-[0.18em] text-brand-700">좌석 안내</p>
        <div className="mt-1 flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <h2 className="text-xl font-black tracking-[-0.04em] text-ink-900">좌석 배치도</h2>
            <p className="mt-1 text-sm text-ink-700">
              오른쪽 구역별 잔여석에서 위치를 고른 뒤 포도알 좌석을 선택해 주세요.
            </p>
          </div>
          <p className="rounded-full bg-white px-3 py-1 text-xs font-bold text-ink-700 shadow-sm">
            {shouldShowSeatDetail ? `표시 ${filteredSeatCount}석` : `전체 ${allSeats.length}석`}
          </p>
        </div>
      </div>

      {filteredSeatCount === 0 && shouldShowSeatDetail ? (
        <div className="p-4">
          <Card title="표시할 좌석이 없습니다">
            <p className="text-sm text-ink-700">
              현재 필터 조건에 맞는 좌석이 없습니다. 필터를 초기화하거나 다른 조건을 선택해 주세요.
            </p>
          </Card>
        </div>
      ) : null}

      {!shouldShowSeatDetail ? (
        <div className="overflow-x-auto bg-gradient-to-b from-slate-100 to-white p-4">
          <div className="min-w-[46rem]">
            <SectionSelectionEmptyState totalSeatCount={allSeats.length} />
          </div>
        </div>
      ) : null}

      {filteredSeatCount > 0 && shouldShowSeatDetail ? (
        <div className="overflow-x-auto bg-gradient-to-b from-slate-100 to-white p-4">
          <div className="min-w-[46rem]">
            <SeatDetailHeader selectedSection={selectedSection} onSectionSelect={onSectionSelect} />

            <div className="grid gap-4">
              {groups.map((group) => {
                const summary = getGroupSummary(group.seats);
                const columnCount = getGridColumnCount(group.seats.length);

                return (
                  <article key={group.key} className="rounded-2xl border border-line-200 bg-white/90 p-3">
                    <div className="mb-3 flex items-center justify-between gap-3">
                      <div>
                        <h3 className="text-base font-black text-ink-900">{group.key}</h3>
                        <p className="mt-1 text-xs text-ink-700">
                          선택 가능 {summary.available}석 · 가격 {formatPriceRange(summary)} · 전체{" "}
                          {summary.total}석
                        </p>
                      </div>
                      <div className="flex gap-2 text-[11px] font-bold text-ink-700">
                        <span className="rounded-full bg-emerald-50 px-2 py-1 text-emerald-800">
                          가능 {summary.available}
                        </span>
                        <span className="rounded-full bg-slate-100 px-2 py-1">전체 {summary.total}</span>
                      </div>
                    </div>

                    <div
                      className="grid w-fit gap-1"
                      style={{ gridTemplateColumns: `repeat(${columnCount}, minmax(0, 1fr))` }}
                    >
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
                            ? `, 정가 ${formatCurrency(seat.basePrice ?? seat.price)}, 할인 ${formatCurrency(
                                seat.discountAmount
                              )}, 정책 ${
                                seat.pricingPolicyName ?? "-"
                              }`
                            : "";

                        const disabledReason = batchHolding
                          ? "좌석 선점 처리 중"
                          : isGameCanceled
                            ? "취소된 경기"
                            : !isSeatRoomAdmitted
                              ? "좌석 선택방 입장 전"
                              : cancellingHoldSeatId !== null
                                ? "선점 해제 처리 중"
                                : paymentAction !== null
                                  ? "결제 처리 중"
                                  : !isMine && seat.status === "AVAILABLE" && holdLimitReached
                                    ? `최대 ${maxHoldCount}개 좌석까지 선점 가능`
                                    : isMine && seat.holdReservationId === null
                                      ? "해제 정보 없음"
                                      : seat.status !== "AVAILABLE" && !isMine
                                        ? "선택 불가 상태"
                                        : "";

                        return (
                          <button
                            key={seat.seatId}
                            type="button"
                            className={`h-4 w-4 rounded-[0.22rem] border border-white/70 shadow-sm transition-transform ${
                              getSeatDotClass(seat, isMine, isSelected)
                            } ${isActiveSeat ? "outline outline-2 outline-blue-600 outline-offset-1" : ""} ${
                              isDisabled ? "cursor-not-allowed opacity-70" : "hover:scale-125"
                            }`}
                            title={`${group.key} ${seat.seatNumber}번, ${toSeatStatusLabel(
                              seat.status
                            )}, 가격 ${formatCurrency(seat.price)}${pricingTitle}${
                              disabledReason ? `, ${disabledReason}` : ""
                            }`}
                            onClick={() => onSeatClick(seat)}
                            disabled={isDisabled}
                          >
                            <span className="sr-only">{seat.seatNumber}</span>
                          </button>
                        );
                      })}
                    </div>
                  </article>
                );
              })}
            </div>
          </div>
        </div>
      ) : null}
    </section>
  );
}
