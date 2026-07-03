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

type StadiumZone = "home" | "firstBase" | "thirdBase" | "outfield" | "premium";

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

function getStadiumZone(section: string): StadiumZone {
  if (section.includes("1루")) {
    return "firstBase";
  }
  if (section.includes("3루")) {
    return "thirdBase";
  }
  if (section.includes("외야")) {
    return "outfield";
  }
  if (
    section.includes("네이비") ||
    section.includes("비싸") ||
    section.includes("테이블") ||
    section.includes("중앙") ||
    section.includes("하이파이브") ||
    section.includes("KT")
  ) {
    return "premium";
  }
  return "home";
}

function getZoneSlots(zone: StadiumZone): Array<{ x: number; y: number }> {
  switch (zone) {
    case "firstBase":
      return [
        { x: 79, y: 67 },
        { x: 86, y: 56 },
        { x: 88, y: 43 },
        { x: 84, y: 31 },
        { x: 75, y: 23 },
      ];
    case "thirdBase":
      return [
        { x: 21, y: 67 },
        { x: 14, y: 56 },
        { x: 12, y: 43 },
        { x: 16, y: 31 },
        { x: 25, y: 23 },
      ];
    case "outfield":
      return [
        { x: 27, y: 16 },
        { x: 38, y: 10 },
        { x: 50, y: 10 },
        { x: 62, y: 10 },
        { x: 73, y: 16 },
      ];
    case "premium":
      return [
        { x: 50, y: 87 },
        { x: 39, y: 84 },
        { x: 61, y: 84 },
        { x: 30, y: 79 },
        { x: 70, y: 79 },
      ];
    case "home":
      return [
        { x: 50, y: 78 },
        { x: 42, y: 73 },
        { x: 58, y: 73 },
      ];
  }
}

function getSectionPosition(summary: SectionSummary, summaries: SectionSummary[]): CSSProperties {
  const zone = getStadiumZone(summary.section);
  const zoneSummaries = summaries.filter((item) => getStadiumZone(item.section) === zone);
  const index = Math.max(
    0,
    zoneSummaries.findIndex((item) => item.section === summary.section)
  );
  const slots = getZoneSlots(zone);
  const slot = slots[index % slots.length];

  return {
    left: `${slot.x}%`,
    top: `${slot.y}%`,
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

function StadiumIllustration() {
  const seatBandClass = "fill-slate-600 stroke-slate-900/50";

  return (
    <svg
      className="absolute inset-0 h-full w-full"
      viewBox="0 0 720 520"
      role="img"
      aria-label="야구장 전체 좌석 배치도"
      preserveAspectRatio="xMidYMid meet"
    >
      <defs>
        <linearGradient id="fieldGradient" x1="0" x2="1" y1="0" y2="1">
          <stop offset="0%" stopColor="#8ad265" />
          <stop offset="52%" stopColor="#69b64c" />
          <stop offset="100%" stopColor="#4f943c" />
        </linearGradient>
        <linearGradient id="standGradient" x1="0" x2="1" y1="0" y2="1">
          <stop offset="0%" stopColor="#64748b" />
          <stop offset="100%" stopColor="#334155" />
        </linearGradient>
        <filter id="softShadow" x="-20%" y="-20%" width="140%" height="140%">
          <feDropShadow dx="0" dy="8" stdDeviation="10" floodColor="#020617" floodOpacity="0.32" />
        </filter>
      </defs>

      <rect width="720" height="520" rx="34" fill="#111827" />
      <path
        d="M68 456 C72 190 195 64 360 52 C525 64 648 190 652 456 Z"
        fill="url(#standGradient)"
        filter="url(#softShadow)"
      />
      <path
        d="M116 430 C125 208 225 108 360 98 C495 108 595 208 604 430 Z"
        fill="#475569"
        stroke="#1f2937"
        strokeWidth="3"
      />

      {[
        "M118 432 C128 230 220 128 338 108",
        "M154 432 C162 238 240 143 348 117",
        "M190 432 C196 252 264 158 356 126",
        "M602 432 C592 230 500 128 382 108",
        "M566 432 C558 238 480 143 372 117",
        "M530 432 C524 252 456 158 364 126",
      ].map((path) => (
        <path key={path} d={path} fill="none" stroke="#0f172a" strokeOpacity="0.42" strokeWidth="2" />
      ))}

      <path
        d="M185 388 L360 132 L535 388 C492 426 432 446 360 446 C288 446 228 426 185 388 Z"
        fill="url(#fieldGradient)"
        stroke="#2f6f3e"
        strokeWidth="5"
      />
      <path d="M360 135 L212 382" stroke="#f7e6a6" strokeWidth="5" opacity="0.85" />
      <path d="M360 135 L508 382" stroke="#f7e6a6" strokeWidth="5" opacity="0.85" />
      <path
        d="M278 370 C282 295 312 248 360 222 C408 248 438 295 442 370 C418 390 390 402 360 402 C330 402 302 390 278 370 Z"
        fill="#e7d383"
        opacity="0.93"
      />
      <path
        d="M360 306 L405 351 L360 396 L315 351 Z"
        fill="#f4e7b1"
        stroke="#e0c46e"
        strokeWidth="3"
      />
      <circle cx="360" cy="214" r="7" fill="#f8fafc" />
      <rect x="351" y="388" width="18" height="8" rx="2" fill="#f8fafc" />
      <rect x="400" y="346" width="12" height="12" rx="2" fill="#f8fafc" />
      <rect x="308" y="346" width="12" height="12" rx="2" fill="#f8fafc" />
      <rect x="354" y="296" width="12" height="12" rx="2" fill="#f8fafc" />

      <text x="482" y="338" fill="#f8fafc" fontSize="18" fontWeight="800" opacity="0.9">
        1루
      </text>
      <text x="218" y="338" fill="#f8fafc" fontSize="18" fontWeight="800" opacity="0.9">
        3루
      </text>
      <text x="320" y="92" fill="#f8fafc" fontSize="18" fontWeight="900" opacity="0.9">
        외야
      </text>

      <path
        className={seatBandClass}
        d="M126 414 C134 258 198 160 284 126 L302 168 C230 202 188 286 180 414 Z"
        opacity="0.95"
      />
      <path
        className={seatBandClass}
        d="M594 414 C586 258 522 160 436 126 L418 168 C490 202 532 286 540 414 Z"
        opacity="0.95"
      />
      <path
        className={seatBandClass}
        d="M286 124 C330 104 390 104 434 124 L418 168 C384 154 336 154 302 168 Z"
        opacity="0.95"
      />
      <path
        className={seatBandClass}
        d="M218 430 C250 462 300 482 360 482 C420 482 470 462 502 430 L458 398 C432 420 398 432 360 432 C322 432 288 420 262 398 Z"
        opacity="0.95"
      />
    </svg>
  );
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
            <div className="relative h-[34rem] overflow-hidden rounded-[2rem] border border-line-200 bg-slate-900 shadow-inner">
              <StadiumIllustration />
              <div className="absolute left-8 top-8 rounded-xl bg-orange-500 px-5 py-3 text-sm font-black text-white shadow">
                원하는 좌석이 없다면?
              </div>
              <div className="absolute bottom-0 inset-x-0 bg-black/45 px-4 py-3 text-sm font-bold text-white">
                등급을 먼저 선택한 뒤, 좌석을 볼 구역을 선택해 주세요.
              </div>

              {sectionSummaries.map((summary) => {
                const isDisabled = summary.available <= 0;

                return (
                  <button
                    key={summary.section}
                    type="button"
                    className={`absolute min-w-20 rounded-md border border-white/40 px-2 py-1 text-center text-[11px] font-black text-white shadow transition ${
                      isDisabled
                        ? "cursor-not-allowed bg-slate-400/70 opacity-60"
                        : `${gradeDotColor(summary.dominantGrade)} hover:scale-110`
                    }`}
                    style={getSectionPosition(summary, sectionSummaries)}
                    onClick={() => onSectionSelect(summary.section)}
                    disabled={isDisabled}
                    title={`${summary.section}, 선택 가능 ${summary.available}석, 등급 ${summary.grades.join(", ")}`}
                  >
                    <span className="block">{summary.section}</span>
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
