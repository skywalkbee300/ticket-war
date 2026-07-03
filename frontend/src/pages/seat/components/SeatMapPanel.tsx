import type { KeyboardEvent } from "react";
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

interface StadiumSectionSvgLayout {
  id: string;
  keywords: string[];
  path: string;
  labelX: number;
  labelY: number;
  fill: string;
}

interface ResolvedSectionLayout extends StadiumSectionSvgLayout {
  fallback: boolean;
}

const STADIUM_VIEW_BOX = "0 0 1000 720";

const SECTION_SVG_LAYOUTS: StadiumSectionSvgLayout[] = [
  {
    id: "outfield-left",
    keywords: ["3루 외야", "외야 자유"],
    path: "M100 520 C110 275 255 105 500 70 L500 150 C360 160 250 255 218 520 Z",
    labelX: 245,
    labelY: 210,
    fill: "#0f766e",
  },
  {
    id: "outfield-right",
    keywords: ["1루 외야"],
    path: "M500 70 C745 105 890 275 900 520 L782 520 C750 255 640 160 500 150 Z",
    labelX: 755,
    labelY: 210,
    fill: "#2563eb",
  },
  {
    id: "outfield-center",
    keywords: ["중앙", "외야"],
    path: "M365 92 C410 72 455 64 500 62 C545 64 590 72 635 92 L605 160 C535 142 465 142 395 160 Z",
    labelX: 500,
    labelY: 116,
    fill: "#475569",
  },
  {
    id: "third-sky",
    keywords: ["3루 스카이"],
    path: "M118 515 C132 350 200 228 315 160 L365 245 C285 295 244 394 238 515 Z",
    labelX: 208,
    labelY: 360,
    fill: "#ec4899",
  },
  {
    id: "first-sky",
    keywords: ["1루 스카이"],
    path: "M685 160 C800 228 868 350 882 515 L762 515 C756 394 715 295 635 245 Z",
    labelX: 792,
    labelY: 360,
    fill: "#0ea5e9",
  },
  {
    id: "third-cheer",
    keywords: ["3루 응원"],
    path: "M238 515 C244 394 285 295 365 245 L420 340 C370 377 350 443 350 515 Z",
    labelX: 318,
    labelY: 468,
    fill: "#334155",
  },
  {
    id: "first-cheer",
    keywords: ["1루 응원"],
    path: "M635 245 C715 295 756 394 762 515 L650 515 C650 443 630 377 580 340 Z",
    labelX: 682,
    labelY: 468,
    fill: "#334155",
  },
  {
    id: "third-premium",
    keywords: ["네이비", "KT", "3루", "가족"],
    path: "M350 515 C350 443 370 377 420 340 L472 430 L440 515 Z",
    labelX: 408,
    labelY: 590,
    fill: "#0f766e",
  },
  {
    id: "first-premium",
    keywords: ["비싸", "하이파이브", "1루 휠체어", "1루", "테이블"],
    path: "M580 340 C630 377 650 443 650 515 L560 515 L528 430 Z",
    labelX: 592,
    labelY: 590,
    fill: "#f97316",
  },
  {
    id: "home-premium",
    keywords: ["중앙 지정", "내야 테이블"],
    path: "M440 515 L560 515 L528 430 L500 404 L472 430 Z",
    labelX: 500,
    labelY: 620,
    fill: "#1d4ed8",
  },
];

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

function createFallbackLayout(summary: SectionSummary, index: number): ResolvedSectionLayout {
  const column = index % 4;
  const row = Math.floor(index / 4);
  const x = 260 + column * 165;
  const y = 585 + row * 44;
  const width = 130;
  const height = 30;

  return {
    id: `fallback-${summary.section}`,
    keywords: [summary.section],
    path: `M${x} ${y} h${width} a10 10 0 0 1 10 10 v${height} a10 10 0 0 1 -10 10 h-${width} a10 10 0 0 1 -10 -10 v-${height} a10 10 0 0 1 10 -10 Z`,
    labelX: x + width / 2,
    labelY: y + 26,
    fill: gradeDotColor(summary.dominantGrade)
      .replace("bg-red-500", "#ef4444")
      .replace("bg-emerald-600", "#059669")
      .replace("bg-sky-600", "#0284c7")
      .replace("bg-pink-500", "#ec4899")
      .replace("bg-slate-600", "#475569")
      .replace("bg-teal-600", "#0d9488")
      .replace("bg-orange-500", "#f97316")
      .replace("bg-violet-500", "#8b5cf6")
      .replace("bg-cyan-600", "#0891b2")
      .replace("bg-stone-700", "#44403c"),
    fallback: true,
  };
}

function resolveSectionLayout(summary: SectionSummary, index: number): ResolvedSectionLayout {
  const layout = SECTION_SVG_LAYOUTS.find((item) =>
    item.keywords.some((keyword) => summary.section.includes(keyword))
  );

  if (!layout) {
    return createFallbackLayout(summary, index);
  }

  return {
    ...layout,
    fallback: false,
  };
}

function SectionLabel({ summary, layout }: { summary: SectionSummary; layout: ResolvedSectionLayout }) {
  const sectionLabel =
    summary.section.length > 9 ? `${summary.section.slice(0, 8)}...` : summary.section;

  return (
    <text
      x={layout.labelX}
      y={layout.labelY}
      textAnchor="middle"
      dominantBaseline="middle"
      className="pointer-events-none select-none fill-white text-[18px] font-black drop-shadow"
    >
      <tspan x={layout.labelX}>{sectionLabel}</tspan>
      <tspan x={layout.labelX} dy="22" className="text-[15px]">
        {summary.available}석
      </tspan>
    </text>
  );
}

function StadiumSectionMap({
  sectionSummaries,
  onSectionSelect,
}: {
  sectionSummaries: SectionSummary[];
  onSectionSelect: (section: string) => void;
}) {
  const seatBandClass = "fill-slate-600 stroke-slate-900/50";
  const handleKeyDown = (
    event: KeyboardEvent<SVGGElement>,
    summary: SectionSummary,
    isDisabled: boolean
  ) => {
    if (isDisabled || (event.key !== "Enter" && event.key !== " ")) {
      return;
    }
    event.preventDefault();
    onSectionSelect(summary.section);
  };

  return (
    <svg
      className="absolute inset-0 h-full w-full"
      viewBox={STADIUM_VIEW_BOX}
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

      <rect width="1000" height="720" rx="44" fill="#111827" />
      <path
        d="M90 640 C104 320 278 98 500 70 C722 98 896 320 910 640 Z"
        fill="url(#standGradient)"
        filter="url(#softShadow)"
      />
      <path
        d="M150 600 C165 350 310 155 500 120 C690 155 835 350 850 600 Z"
        fill="#475569"
        stroke="#1f2937"
        strokeWidth="5"
      />

      {[
        "M160 600 C178 365 295 190 470 130",
        "M220 600 C232 378 330 212 485 145",
        "M280 600 C286 398 365 242 500 160",
        "M840 600 C822 365 705 190 530 130",
        "M780 600 C768 378 670 212 515 145",
        "M720 600 C714 398 635 242 500 160",
      ].map((path) => (
        <path key={path} d={path} fill="none" stroke="#0f172a" strokeOpacity="0.42" strokeWidth="2" />
      ))}

      <path
        d="M245 560 L500 158 L755 560 C690 615 604 650 500 650 C396 650 310 615 245 560 Z"
        fill="url(#fieldGradient)"
        stroke="#2f6f3e"
        strokeWidth="7"
      />
      <path d="M500 160 L285 548" stroke="#f7e6a6" strokeWidth="7" opacity="0.85" />
      <path d="M500 160 L715 548" stroke="#f7e6a6" strokeWidth="7" opacity="0.85" />
      <path
        d="M380 535 C386 420 430 350 500 312 C570 350 614 420 620 535 C585 566 544 585 500 585 C456 585 415 566 380 535 Z"
        fill="#e7d383"
        opacity="0.93"
      />
      <path
        d="M500 430 L568 500 L500 570 L432 500 Z"
        fill="#f4e7b1"
        stroke="#e0c46e"
        strokeWidth="4"
      />
      <circle cx="500" cy="312" r="10" fill="#f8fafc" />
      <rect x="488" y="558" width="24" height="10" rx="2" fill="#f8fafc" />
      <rect x="560" y="493" width="16" height="16" rx="2" fill="#f8fafc" />
      <rect x="424" y="493" width="16" height="16" rx="2" fill="#f8fafc" />
      <rect x="492" y="422" width="16" height="16" rx="2" fill="#f8fafc" />

      <text x="690" y="492" fill="#f8fafc" fontSize="24" fontWeight="800" opacity="0.9">
        1루
      </text>
      <text x="280" y="492" fill="#f8fafc" fontSize="24" fontWeight="800" opacity="0.9">
        3루
      </text>
      <text x="458" y="120" fill="#f8fafc" fontSize="24" fontWeight="900" opacity="0.9">
        외야
      </text>

      <path
        className={seatBandClass}
        d="M150 600 C165 350 310 155 470 130 L500 210 C360 255 286 390 280 600 Z"
        opacity="0.95"
      />
      <path
        className={seatBandClass}
        d="M850 600 C835 350 690 155 530 130 L500 210 C640 255 714 390 720 600 Z"
        opacity="0.95"
      />
      <path
        className={seatBandClass}
        d="M470 130 C490 124 510 124 530 130 L500 210 Z"
        opacity="0.95"
      />
      <path
        className={seatBandClass}
        d="M335 600 C385 636 440 654 500 654 C560 654 615 636 665 600 L620 535 C585 566 544 585 500 585 C456 585 415 566 380 535 Z"
        opacity="0.95"
      />

      {sectionSummaries.map((summary, index) => {
        const layout = resolveSectionLayout(summary, index);
        const isDisabled = summary.available <= 0;

        return (
          <g
            key={summary.section}
            role="button"
            tabIndex={isDisabled ? -1 : 0}
            aria-label={`${summary.section} 선택 가능 ${summary.available}석`}
            aria-disabled={isDisabled}
            className={isDisabled ? "cursor-not-allowed" : "cursor-pointer outline-none"}
            onClick={() => {
              if (!isDisabled) {
                onSectionSelect(summary.section);
              }
            }}
            onKeyDown={(event) => handleKeyDown(event, summary, isDisabled)}
          >
            <title>{`${summary.section}, 선택 가능 ${summary.available}석, 등급 ${summary.grades.join(", ")}`}</title>
            <path
              d={layout.path}
              fill={isDisabled ? "#64748b" : layout.fill}
              opacity={isDisabled ? 0.45 : 0.9}
              stroke="#f8fafc"
              strokeOpacity={layout.fallback ? 0.8 : 0.5}
              strokeWidth={layout.fallback ? 2 : 4}
              className="transition hover:opacity-100 focus:opacity-100"
            />
            <SectionLabel summary={summary} layout={layout} />
          </g>
        );
      })}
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
              <StadiumSectionMap
                sectionSummaries={sectionSummaries}
                onSectionSelect={onSectionSelect}
              />
              <div className="absolute left-8 top-8 rounded-xl bg-orange-500 px-5 py-3 text-sm font-black text-white shadow">
                원하는 좌석이 없다면?
              </div>
              <div className="absolute bottom-0 inset-x-0 bg-black/45 px-4 py-3 text-sm font-bold text-white">
                등급을 먼저 선택한 뒤, 좌석을 볼 구역을 선택해 주세요.
              </div>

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
