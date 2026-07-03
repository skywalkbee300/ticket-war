import type { CSSProperties } from "react";
import type { SeatGroup } from "@/features/seat/model/seat-selection";
import type { SeatItem } from "@/features/seat/model/types";
import { Card } from "@/shared/ui";
import { formatCurrency, gradeDotColor, toSeatStatusLabel } from "../seat-display";

interface SeatMapPanelProps {
  allSeats: SeatItem[];
  groups: SeatGroup[];
  filteredSeatCount: number;
  selectedSection: string;
  selectedGrade: string;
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
  held: number;
  booked: number;
  minPrice: number;
  maxPrice: number;
  grades: string[];
}

interface SectionSummary extends SeatGroupSummary {
  section: string;
  dominantGrade: string;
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

function getGridColumnCount(seatCount: number): number {
  if (seatCount <= 12) {
    return Math.max(4, seatCount);
  }
  return Math.min(18, Math.max(8, Math.ceil(Math.sqrt(seatCount) * 1.25)));
}

function getSectionSummaries(seats: SeatItem[], selectedGrade: string): SectionSummary[] {
  const scopedSeats =
    selectedGrade === "ALL" ? seats : seats.filter((seat) => seat.grade === selectedGrade);
  const map = new Map<string, SeatItem[]>();
  scopedSeats.forEach((seat) => {
    const list = map.get(seat.section) ?? [];
    list.push(seat);
    map.set(seat.section, list);
  });

  return Array.from(map.entries())
    .map(([section, sectionSeats]) => {
      const summary = getGroupSummary(sectionSeats);
      const dominantGrade = summary.grades[0] ?? "R";
      return {
        ...summary,
        section,
        dominantGrade,
      };
    })
    .sort((a, b) => a.section.localeCompare(b.section));
}

function getSectionPosition(index: number, total: number): CSSProperties {
  const safeTotal = Math.max(total, 1);
  const angle = -160 + (320 / Math.max(safeTotal - 1, 1)) * index;
  const radian = (angle * Math.PI) / 180;
  const x = 50 + Math.cos(radian) * 38;
  const y = 60 + Math.sin(radian) * 42;

  return {
    left: `${x}%`,
    top: `${y}%`,
    transform: "translate(-50%, -50%)",
  };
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
  return gradeDotColor(seat.grade);
}

export function SeatMapPanel({
  allSeats,
  groups,
  filteredSeatCount,
  selectedSection,
  selectedGrade,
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
  const sectionSummaries = getSectionSummaries(allSeats, selectedGrade);
  const shouldShowSeatDetail = selectedSection !== "ALL" || allSeats.length <= 80;

  return (
    <section className="overflow-hidden rounded-2xl border border-line-200 bg-white shadow-sm">
      <div className="border-b border-line-200 bg-slate-50 px-4 py-3">
        <p className="text-xs font-black uppercase tracking-[0.18em] text-brand-700">seat map</p>
        <div className="mt-1 flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <h2 className="text-xl font-black tracking-[-0.04em] text-ink-900">좌석 배치도</h2>
            <p className="mt-1 text-sm text-ink-700">
              등급과 구역을 선택한 뒤 포도알 좌석을 눌러 원하는 좌석을 고르세요.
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
            <div className="relative h-[34rem] overflow-hidden rounded-[2rem] border border-line-200 bg-slate-800 shadow-inner">
              <div className="absolute inset-4 rounded-[2rem] bg-[radial-gradient(circle_at_center,#94d26b_0%,#80c85c_34%,#5c8f4a_35%,#4a5568_36%,#111827_72%)] opacity-95" />
              <div className="absolute left-1/2 top-[46%] h-44 w-56 -translate-x-1/2 -translate-y-1/2 rounded-b-[8rem] border-x-[3rem] border-b-[2.5rem] border-t-0 border-amber-200/80 bg-emerald-200/20" />
              <div className="absolute left-1/2 top-[53%] h-11 w-11 -translate-x-1/2 rotate-45 rounded-md bg-amber-100 shadow" />
              <div className="absolute left-1/2 top-[37%] h-4 w-4 -translate-x-1/2 rounded-full bg-white/80" />
              <div className="absolute left-8 top-8 rounded-xl bg-orange-500 px-5 py-3 text-sm font-black text-white shadow">
                원하는 좌석이 없다면?
              </div>
              <div className="absolute bottom-0 inset-x-0 bg-black/45 px-4 py-3 text-sm font-bold text-white">
                등급을 먼저 선택한 뒤, 좌석을 볼 구역을 선택해 주세요.
              </div>

              {sectionSummaries.map((summary, index) => {
                const isDisabled = summary.available <= 0;

                return (
                  <button
                    key={summary.section}
                    type="button"
                    className={`absolute min-w-20 rounded-md border border-white/40 px-2 py-1 text-center text-[11px] font-black text-white shadow transition ${
                      isDisabled ? "cursor-not-allowed bg-slate-400/70 opacity-60" : `${gradeDotColor(summary.dominantGrade)} hover:scale-110`
                    }`}
                    style={getSectionPosition(index, sectionSummaries.length)}
                    onClick={() => onSectionSelect(summary.section)}
                    disabled={isDisabled}
                    title={`${summary.section}, 선택 가능 ${summary.available}석, 등급 ${summary.grades.join(", ")}`}
                  >
                    <span className="block rotate-0">{summary.section}</span>
                    <span className="block text-[10px] font-bold">{summary.available}석</span>
                  </button>
                );
              })}

              <div className="absolute right-6 top-6 grid gap-2">
                {["⛶", "+", "-", "↻"].map((label) => (
                  <span
                    key={label}
                    className="grid h-10 w-10 place-items-center rounded-sm bg-white/25 text-lg font-black text-white"
                  >
                    {label}
                  </span>
                ))}
              </div>
            </div>

            <div className="mt-4 rounded-xl border border-line-200 bg-white px-4 py-3 text-sm text-ink-700">
              {selectedGrade === "ALL" ? (
                <p>오른쪽 등급 목록에서 원하는 등급을 먼저 선택하면 해당 구역만 빠르게 찾을 수 있습니다.</p>
              ) : (
                <p>
                  현재 <strong>{selectedGrade}</strong> 등급 기준으로 구역을 표시하고 있습니다. 구역을 누르면
                  해당 구역의 좌석만 포도알로 표시됩니다.
                </p>
              )}
            </div>
          </div>
        </div>
      ) : null}

      {filteredSeatCount > 0 && shouldShowSeatDetail ? (
        <div className="overflow-x-auto bg-gradient-to-b from-slate-100 to-white p-4">
          <div className="min-w-[46rem]">
            <div className="relative mb-5 h-40 overflow-hidden rounded-[2rem] border border-line-200 bg-[linear-gradient(135deg,#88c764_0%,#6fb44f_45%,#86cf67_100%)] shadow-inner">
              <div className="absolute inset-x-16 top-8 h-24 rounded-b-[6rem] border-x-[3rem] border-b-[2.6rem] border-t-0 border-amber-200/80 bg-emerald-200/20" />
              <div className="absolute left-1/2 top-12 h-3 w-3 -translate-x-1/2 rounded-full bg-white/80" />
              <div className="absolute bottom-8 left-1/2 h-8 w-8 -translate-x-1/2 rotate-45 rounded-sm bg-amber-100/90" />
              <div className="absolute left-6 top-6 rounded-xl bg-black/35 px-5 py-2 text-sm font-bold text-white">
                경기장/무대 방향
              </div>
              {selectedSection !== "ALL" ? (
                <button
                  type="button"
                  className="absolute right-4 top-4 rounded-xl bg-white/90 px-3 py-2 text-xs font-bold text-ink-800 shadow"
                  onClick={() => onSectionSelect("ALL")}
                >
                  전체 구장 보기
                </button>
              ) : null}
            </div>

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
                          선택 가능 {summary.available}석 · 가격 {formatPriceRange(summary)} · 등급{" "}
                          {summary.grades.join(", ") || "-"}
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
                            ? `, basePrice=${seat.basePrice ?? seat.price}, discount=${seat.discountAmount}, policy=${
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
                            )}, grade=${seat.grade}, price=${seat.price}${pricingTitle}${
                              disabledReason ? `, reason=${disabledReason}` : ""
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
