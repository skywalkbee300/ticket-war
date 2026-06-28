interface BookingFlowPanelProps {
  isSeatRoomAdmitted: boolean;
  isWaitingForSeatRoom: boolean;
  selectedSeatCount: number;
  heldSeatCount: number;
  hasCheckoutResult: boolean;
}

type StepTone = "done" | "current" | "pending";

interface BookingStep {
  label: string;
  description: string;
  tone: StepTone;
}

function stepClass(tone: StepTone): string {
  switch (tone) {
    case "done":
      return "border-emerald-200 bg-emerald-50 text-emerald-900";
    case "current":
      return "border-brand-200 bg-brand-50 text-brand-900";
    case "pending":
      return "border-line-200 bg-white/80 text-ink-700";
  }
}

export function BookingFlowPanel({
  isSeatRoomAdmitted,
  isWaitingForSeatRoom,
  selectedSeatCount,
  heldSeatCount,
  hasCheckoutResult,
}: BookingFlowPanelProps) {
  const hasHeldSeats = heldSeatCount > 0;
  const hasSelectedSeats = selectedSeatCount > 0;
  const hasEnteredSeatRoom = isSeatRoomAdmitted || hasHeldSeats || hasCheckoutResult;

  const steps: BookingStep[] = [
    {
      label: "1. 입장",
      description: hasEnteredSeatRoom
        ? "좌석 선택방 입장 완료"
        : isWaitingForSeatRoom
          ? "대기열 순번 대기 중"
          : "입장 세션 확인 중",
      tone: hasEnteredSeatRoom ? "done" : "current",
    },
    {
      label: "2. 좌석 선택",
      description:
        hasHeldSeats
          ? "선택 좌석 Hold 완료"
          : hasSelectedSeats
          ? `${selectedSeatCount}석 선택됨`
          : "원하는 좌석을 고르세요",
      tone: hasHeldSeats || hasCheckoutResult ? "done" : hasSelectedSeats || hasEnteredSeatRoom ? "current" : "pending",
    },
    {
      label: "3. Hold",
      description: heldSeatCount > 0 ? `${heldSeatCount}석 선점 완료` : "선택 좌석을 Hold 확정",
      tone: hasHeldSeats || hasCheckoutResult ? "done" : hasSelectedSeats ? "current" : "pending",
    },
    {
      label: "4. 결제",
      description: heldSeatCount > 0 ? "결제창 이동 가능" : "Hold 후 결제 가능",
      tone: hasCheckoutResult ? "done" : hasHeldSeats ? "current" : "pending",
    },
    {
      label: "5. 확인",
      description: hasCheckoutResult ? "결과 확인 가능" : "내 티켓/마이 예매 확인",
      tone: hasCheckoutResult ? "current" : "pending",
    },
  ];

  return (
    <section className="mt-4 rounded-2xl border border-line-200 bg-white/70 p-4">
      <div className="flex flex-col gap-1 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.12em] text-brand-700">
            booking flow
          </p>
          <h2 className="mt-1 text-sm font-semibold text-ink-900">예매 진행 흐름</h2>
        </div>
        <p className="text-xs text-ink-600">
          결제 단계에서는 대기열이 아니라 checkout 세션 기준으로 처리됩니다.
        </p>
      </div>
      <ol className="mt-3 grid gap-2 md:grid-cols-5">
        {steps.map((step) => (
          <li
            key={step.label}
            className={`rounded-xl border px-3 py-2 text-xs ${stepClass(step.tone)}`}
          >
            <p className="font-semibold">{step.label}</p>
            <p className="mt-1">{step.description}</p>
          </li>
        ))}
      </ol>
    </section>
  );
}
