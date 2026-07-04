import type {
  AdjacentSeatRecommendation,
  SeatSelectionSummary,
} from "@/features/seat/model/seat-selection";
import type { SeatItem } from "@/features/seat/model/types";
import { Button, Card } from "@/shared/ui";
import { formatCurrency } from "../seat-display";

interface AdjacentRecommendationsPanelProps {
  maxHoldCount: number;
  maxSelectableSeatCount: number;
  selectedSection: string;
  desiredAdjacentCount: number;
  selectedSeatSummary: SeatSelectionSummary;
  recommendations: AdjacentSeatRecommendation[];
  onDesiredAdjacentCountChange: (value: number) => void;
  onSelectRecommendation: (seats: SeatItem[]) => void;
}

export function AdjacentRecommendationsPanel({
  maxHoldCount,
  maxSelectableSeatCount,
  selectedSection,
  desiredAdjacentCount,
  selectedSeatSummary,
  recommendations,
  onDesiredAdjacentCountChange,
  onSelectRecommendation,
}: AdjacentRecommendationsPanelProps) {
  const hasSelectedSection = selectedSection !== "ALL";

  return (
    <Card
      title="연석 추천"
      description={
        hasSelectedSection
          ? `${selectedSection} 안에서 연속된 좌석을 최대 ${maxHoldCount}석까지 추천합니다.`
          : "구역을 먼저 선택하면 해당 구역 안에서 연속 좌석을 추천합니다."
      }
    >
      {!hasSelectedSection ? (
        <p className="rounded-xl border border-line-200 bg-slate-50 px-3 py-2 text-sm text-ink-700">
          오른쪽 구역별 잔여석에서 원하는 구역을 먼저 선택해 주세요. 연석 추천은 선택한 구역 안에서만
          표시됩니다.
        </p>
      ) : null}

      <div className="rounded-xl border border-brand-100 bg-brand-50 px-3 py-2 text-xs text-brand-800">
        현재 선택: {selectedSeatSummary.seats.length}석 · 결제 예정{" "}
        {formatCurrency(selectedSeatSummary.totalPrice)}
      </div>

      <div className="mt-3 flex flex-wrap items-center gap-2">
        <label className="text-sm font-medium text-ink-800">
          원하는 좌석 수
          <select
            className="ml-2 h-10 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
            value={desiredAdjacentCount}
            onChange={(event) => onDesiredAdjacentCountChange(Number(event.target.value))}
            disabled={!hasSelectedSection || maxSelectableSeatCount === 0}
          >
            {Array.from({ length: Math.max(1, maxSelectableSeatCount) }, (_, index) => index + 1).map(
              (count) => (
                <option key={count} value={count}>
                  {count}석
                </option>
              )
            )}
          </select>
        </label>
        <span className="text-xs text-ink-600">남은 선택 가능 수: {maxSelectableSeatCount}석</span>
      </div>

      {!hasSelectedSection ? null : maxSelectableSeatCount === 0 ? (
        <p className="mt-3 text-sm text-ink-700">
          이미 최대 {maxHoldCount}석을 선점 중입니다. 선점 좌석을 해제하면 추천을 다시 볼 수 있습니다.
        </p>
      ) : recommendations.length === 0 ? (
        <p className="mt-3 text-sm text-ink-700">조건에 맞는 연석 후보가 없습니다.</p>
      ) : (
        <ul className="mt-3 space-y-2">
          {recommendations.map((recommendation) => (
            <li key={recommendation.key} className="rounded-xl border border-line-200 bg-slate-50 p-3">
              <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                <div>
                  <p className="text-sm font-semibold text-ink-900">
                    {recommendation.section}-{recommendation.rowLabel}행 ·{" "}
                    {recommendation.seats.map((seat) => `${seat.seatNumber}번`).join(", ")}
                  </p>
                  <p className="text-xs text-ink-700">
                    총 {formatCurrency(recommendation.totalPrice)}
                  </p>
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  aria-label={`${recommendation.section}-${recommendation.rowLabel}행 ${recommendation.seats
                    .map((seat) => `${seat.seatNumber}번`)
                    .join(", ")} 추천 좌석 선택`}
                  onClick={() => onSelectRecommendation(recommendation.seats)}
                >
                  추천 좌석 선택
                </Button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
