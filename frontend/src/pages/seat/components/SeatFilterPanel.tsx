import type { SeatFilterState } from "@/features/seat/model/seat-selection";
import { Card } from "@/shared/ui";
import { formatCurrency } from "../seat-display";

interface SeatFilterPanelProps {
  filters: SeatFilterState;
  sectionSummaries: SeatSectionSummary[];
  onFilterChange: (key: keyof SeatFilterState, value: string | boolean) => void;
}

export interface SeatSectionSummary {
  section: string;
  total: number;
  available: number;
  minPrice: number;
  maxPrice: number;
}

function formatPriceRange(summary: SeatSectionSummary): string {
  if (summary.minPrice === summary.maxPrice) {
    return formatCurrency(summary.minPrice);
  }
  return `${formatCurrency(summary.minPrice)}~${formatCurrency(summary.maxPrice)}`;
}

export function SeatFilterPanel({
  filters,
  sectionSummaries,
  onFilterChange,
}: SeatFilterPanelProps) {
  const allSectionTotal = sectionSummaries.reduce((sum, summary) => sum + summary.total, 0);
  const allSectionAvailable = sectionSummaries.reduce((sum, summary) => sum + summary.available, 0);

  return (
    <Card
      title="구역별 잔여석"
      description="관람할 위치를 먼저 선택하세요."
    >
      <div className="bg-white">
        <button
          type="button"
          aria-pressed={filters.section === "ALL"}
          className={`flex w-full items-center justify-between px-3 py-2 text-left text-sm font-semibold ${
            filters.section === "ALL" ? "bg-slate-100 text-ink-900" : "text-ink-800 hover:bg-slate-50"
          }`}
          onClick={() => onFilterChange("section", "ALL")}
        >
          <span>
            전체 구역
            <span className="ml-2 text-xs font-medium text-ink-500">잔여/전체</span>
          </span>
          <span className="text-brand-700">
            {allSectionAvailable}/{allSectionTotal}석
          </span>
        </button>

        <div className="mt-2 max-h-64 overflow-y-auto border-t border-line-200 lg:max-h-80">
          {sectionSummaries.map((summary) => (
            <button
              key={summary.section}
              type="button"
              aria-pressed={filters.section === summary.section}
              className={`flex w-full items-center justify-between gap-3 border-b border-line-200 border-l-2 px-3 py-3 text-left text-sm last:border-b-0 ${
                filters.section === summary.section
                  ? "border-l-brand-700 bg-brand-50 font-bold text-brand-700"
                  : "border-l-transparent text-ink-800 hover:bg-slate-50"
              }`}
              aria-label={`구역 선택 ${summary.section} 선택 가능 ${summary.available}석`}
              onClick={() => onFilterChange("section", summary.section)}
            >
              <span className="flex min-w-0 items-center gap-2">
                <span className="min-w-0">
                  <span className="block truncate">{summary.section}</span>
                  <span className="block truncate text-xs font-medium text-ink-500">
                    {formatPriceRange(summary)}
                  </span>
                </span>
              </span>
              <span className="shrink-0 text-right">
                <span className="block font-black tabular-nums text-ink-900">{summary.available}석</span>
                <span className="block text-[11px] font-medium text-ink-500">전체 {summary.total}석</span>
              </span>
            </button>
          ))}
        </div>
      </div>

      <div className="mt-4 text-xs leading-5 text-ink-600">
        가격과 권종은 결제 전 다시 확인할 수 있습니다.
      </div>
    </Card>
  );
}
