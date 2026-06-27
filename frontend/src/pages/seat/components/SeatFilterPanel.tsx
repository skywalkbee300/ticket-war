import type { ChangeEvent } from "react";
import type { SeatFilterState } from "@/features/seat/model/seat-selection";
import { Button, Card } from "@/shared/ui";

interface SeatFilterOptions {
  sections: string[];
  grades: string[];
}

interface SeatFilterPanelProps {
  filters: SeatFilterState;
  options: SeatFilterOptions;
  totalSeatCount: number;
  filteredSeatCount: number;
  availableSeatCount: number;
  onFilterChange: (key: keyof SeatFilterState, value: string | boolean) => void;
  onPriceSortChange: (event: ChangeEvent<HTMLSelectElement>) => void;
  onReset: () => void;
}

const legendItems = [
  { label: "선택 가능", className: "bg-emerald-200 text-emerald-900" },
  { label: "내 선택", className: "bg-sky-600 text-white" },
  { label: "내 Hold", className: "bg-blue-300 text-blue-900" },
  { label: "선점 중", className: "bg-amber-200 text-amber-900" },
  { label: "예매 완료", className: "bg-red-300 text-red-900" },
];

export function SeatFilterPanel({
  filters,
  options,
  totalSeatCount,
  filteredSeatCount,
  availableSeatCount,
  onFilterChange,
  onPriceSortChange,
  onReset,
}: SeatFilterPanelProps) {
  return (
    <Card title="좌석 필터" description="구역, 등급, 가격 기준으로 좌석을 빠르게 좁혀봅니다.">
      <div className="grid gap-3 md:grid-cols-4">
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
    </Card>
  );
}
