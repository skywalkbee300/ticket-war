import type { ChangeEvent } from "react";
import type { SeatFilterState } from "@/features/seat/model/seat-selection";
import { Button, Card } from "@/shared/ui";
import { gradeDotColor } from "../seat-display";

interface SeatFilterOptions {
  sections: string[];
  grades: string[];
}

interface SeatFilterPanelProps {
  filters: SeatFilterState;
  options: SeatFilterOptions;
  gradeSummaries: SeatGradeSummary[];
  totalSeatCount: number;
  filteredSeatCount: number;
  availableSeatCount: number;
  onFilterChange: (key: keyof SeatFilterState, value: string | boolean) => void;
  onPriceSortChange: (event: ChangeEvent<HTMLSelectElement>) => void;
  onReset: () => void;
}

export interface SeatGradeSummary {
  grade: string;
  total: number;
  available: number;
}

const legendItems = [
  { label: "선택 가능", className: "bg-emerald-200 text-emerald-900" },
  { label: "내 선택", className: "bg-sky-600 text-white" },
  { label: "내 선점", className: "bg-blue-300 text-blue-900" },
  { label: "선점 중", className: "bg-amber-200 text-amber-900" },
  { label: "예매 완료", className: "bg-red-300 text-red-900" },
];

const seatGuideItems = [
  {
    title: "응원석",
    description: "구단 응원 구역입니다. 큰 응원 소리와 깃발 시야 방해가 있을 수 있습니다.",
  },
  {
    title: "가족석",
    description: "동반 관람에 적합한 구역입니다. 연석 추천을 먼저 확인해 보세요.",
  },
  {
    title: "휠체어석",
    description: "이동 편의가 필요한 관람객을 위한 좌석입니다. 현장 안내 기준을 확인해 주세요.",
  },
  {
    title: "테이블석",
    description: "공간이 넓은 프리미엄 좌석입니다. 일반 좌석보다 가격이 높을 수 있습니다.",
  },
];

export function SeatFilterPanel({
  filters,
  options,
  gradeSummaries,
  totalSeatCount,
  filteredSeatCount,
  availableSeatCount,
  onFilterChange,
  onPriceSortChange,
  onReset,
}: SeatFilterPanelProps) {
  return (
    <Card title="등급 선택" description="잔여석이 있는 등급을 먼저 고른 뒤 좌석을 선택해 주세요.">
      <div className="mb-4 rounded-xl border border-line-200 bg-white">
        <button
          type="button"
          className={`flex w-full items-center justify-between px-3 py-2 text-left text-sm font-semibold ${
            filters.grade === "ALL" ? "bg-slate-100 text-ink-900" : "text-ink-800 hover:bg-slate-50"
          }`}
          onClick={() => onFilterChange("grade", "ALL")}
        >
          <span>전체</span>
          <span className="text-brand-700">{availableSeatCount}석</span>
        </button>
        <div className="max-h-64 overflow-y-auto border-t border-line-200">
          {gradeSummaries.map((summary) => (
            <button
              key={summary.grade}
              type="button"
              className={`flex w-full items-center justify-between gap-3 px-3 py-2 text-left text-sm ${
                filters.grade === summary.grade
                  ? "bg-brand-50 font-bold text-brand-800"
                  : "text-ink-800 hover:bg-slate-50"
              }`}
              onClick={() => onFilterChange("grade", summary.grade)}
            >
              <span className="flex min-w-0 items-center gap-2">
                <span className={`h-3 w-3 shrink-0 rounded-sm ${gradeDotColor(summary.grade)}`} />
                <span className="truncate">{summary.grade}</span>
              </span>
              <span className="shrink-0 font-bold text-red-600">{summary.available}석</span>
            </button>
          ))}
        </div>
      </div>

      <div className="grid gap-3">
        <label className="text-sm font-medium text-ink-800">
          구역
          <select
            className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            value={filters.section}
            onChange={(event) => onFilterChange("section", event.target.value)}
          >
            <option value="ALL">전체 구역</option>
            {options.sections.map((section) => (
              <option key={section} value={section}>
                {section}
              </option>
            ))}
          </select>
        </label>

        <label className="text-sm font-medium text-ink-800">
          등급
          <select
            className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            value={filters.grade}
            onChange={(event) => onFilterChange("grade", event.target.value)}
          >
            <option value="ALL">전체 등급</option>
            {options.grades.map((grade) => (
              <option key={grade} value={grade}>
                {grade}
              </option>
            ))}
          </select>
        </label>

        <label className="text-sm font-medium text-ink-800">
          가격 정렬
          <select
            className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            value={filters.priceSort}
            onChange={onPriceSortChange}
          >
            <option value="NONE">좌석순</option>
            <option value="LOW_FIRST">낮은 가격순</option>
            <option value="HIGH_FIRST">높은 가격순</option>
          </select>
        </label>

        <label className="text-sm font-medium text-ink-800">
          최소 가격
          <input
            className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            inputMode="numeric"
            value={filters.minPrice}
            onChange={(event) => onFilterChange("minPrice", event.target.value)}
            placeholder="예: 50000"
          />
        </label>

        <label className="text-sm font-medium text-ink-800">
          최대 가격
          <input
            className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            inputMode="numeric"
            value={filters.maxPrice}
            onChange={(event) => onFilterChange("maxPrice", event.target.value)}
            placeholder="예: 120000"
          />
        </label>

        <div className="flex flex-col justify-end gap-2">
          <label className="flex items-center gap-2 text-sm font-medium text-ink-800">
            <input
              type="checkbox"
              checked={filters.availableOnly}
              onChange={(event) => onFilterChange("availableOnly", event.target.checked)}
            />
            선택 가능 좌석만
          </label>
          <Button type="button" variant="ghost" onClick={onReset}>
            필터 초기화
          </Button>
        </div>
      </div>

      <div className="mt-4 flex flex-wrap gap-2 text-xs text-ink-700">
        <span>전체 {totalSeatCount}석</span>
        <span>표시 {filteredSeatCount}석</span>
        <span>선택 가능 {availableSeatCount}석</span>
      </div>

      <div className="mt-4 flex flex-wrap gap-3 text-xs font-semibold" aria-label="좌석 상태 범례">
        {legendItems.map((item) => (
          <span key={item.label} className={`rounded-full px-3 py-1 ${item.className}`}>
            {item.label}
          </span>
        ))}
      </div>

      <div className="mt-4 grid gap-2 md:grid-cols-2" aria-label="좌석 구역 안내">
        {seatGuideItems.map((item) => (
          <div key={item.title} className="rounded-xl border border-line-200 bg-slate-50 px-3 py-2">
            <p className="text-xs font-semibold text-ink-900">{item.title}</p>
            <p className="mt-1 text-xs leading-5 text-ink-700">{item.description}</p>
          </div>
        ))}
      </div>
    </Card>
  );
}
