import type { SeatItem, TicketDeliveryMethod, TicketType } from "@/features/seat/model/types";
import { Button } from "@/shared/ui";
import { formatCurrency, formatDuration, formatSeatLabel, toRemainingSeconds } from "../seat-display";
import {
  DELIVERY_METHOD_OPTIONS,
  PAYMENT_METHOD_OPTIONS,
  type CheckoutPaymentMethodType,
  TICKET_TYPE_OPTIONS,
} from "../seat-checkout-options";

type CheckoutStep = "DISCOUNT" | "DELIVERY";
type PaymentAction = "ENTRY" | "REFUND" | null;

interface SeatCheckoutReviewPanelProps {
  seats: SeatItem[];
  step: CheckoutStep;
  ticketType: TicketType;
  promotionCode: string;
  deliveryMethod: TicketDeliveryMethod;
  paymentMethodType: CheckoutPaymentMethodType;
  paymentAction: PaymentAction;
  cancellingHoldSeatId: number | null;
  batchHolding: boolean;
  refundDeadlineMinutes: number | null;
  onTicketTypeChange: (value: TicketType) => void;
  onPromotionCodeChange: (value: string) => void;
  onDeliveryMethodChange: (value: TicketDeliveryMethod) => void;
  onPaymentMethodTypeChange: (value: CheckoutPaymentMethodType) => void;
  onStepChange: (step: CheckoutStep) => void;
  onReleaseAll: () => void;
  onPaymentEntry: () => void;
}

function optionLabel<T extends string>(options: Array<{ value: T; label: string }>, value: T): string {
  return options.find((option) => option.value === value)?.label ?? value;
}

export function SeatCheckoutReviewPanel({
  seats,
  step,
  ticketType,
  promotionCode,
  deliveryMethod,
  paymentMethodType,
  paymentAction,
  cancellingHoldSeatId,
  batchHolding,
  refundDeadlineMinutes,
  onTicketTypeChange,
  onPromotionCodeChange,
  onDeliveryMethodChange,
  onPaymentMethodTypeChange,
  onStepChange,
  onReleaseAll,
  onPaymentEntry,
}: SeatCheckoutReviewPanelProps) {
  const totalPrice = seats.reduce((sum, seat) => sum + seat.price, 0);
  const nearestHoldRemainingSeconds =
    seats.length > 0 ? Math.min(...seats.map((seat) => toRemainingSeconds(seat.holdExpiresAt))) : 0;
  const isBusy = paymentAction !== null || cancellingHoldSeatId !== null || batchHolding;
  const selectedSeatText = seats.map(formatSeatLabel).join(", ");
  const ticketTypeLabel = optionLabel(TICKET_TYPE_OPTIONS, ticketType);
  const deliveryMethodLabel = optionLabel(DELIVERY_METHOD_OPTIONS, deliveryMethod);
  const paymentMethodLabel = optionLabel(PAYMENT_METHOD_OPTIONS, paymentMethodType);

  return (
    <section className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_18rem]">
      <div className="space-y-4">
        <div className="rounded-2xl border border-red-200 bg-white px-5 py-4 text-sm font-bold text-red-700">
          선택하신 좌석이 선점되었습니다.{" "}
          <span className="font-black">{formatDuration(nearestHoldRemainingSeconds)}</span> 안에
          결제를 완료하지 않으면 선점된 좌석이 해제됩니다.
        </div>

        <nav className="grid overflow-hidden rounded-2xl border border-line-200 bg-white text-sm font-black sm:grid-cols-3">
          <div className="bg-slate-100 px-4 py-3 text-center text-ink-600">등급/좌석선택</div>
          <div
            className={`px-4 py-3 text-center ${
              step === "DISCOUNT" ? "bg-ink-900 text-white" : "bg-slate-100 text-ink-600"
            }`}
          >
            권종/할인/매수선택
          </div>
          <div
            className={`px-4 py-3 text-center ${
              step === "DELIVERY" ? "bg-ink-900 text-white" : "bg-slate-100 text-ink-600"
            }`}
          >
            수령선택/예매확인
          </div>
        </nav>

        {step === "DISCOUNT" ? (
          <section className="rounded-2xl border border-line-200 bg-white p-5">
            <p className="text-xs font-black uppercase tracking-[0.14em] text-brand-700">
              ticket type & discount
            </p>
            <h2 className="mt-2 text-xl font-black tracking-[-0.04em] text-ink-900">
              티켓종류, 할인, 매수 선택
            </h2>
            <p className="mt-2 text-sm text-ink-700">
              {seats[0]?.section ?? "선택 구역"} {seats.length}매를 선택했습니다. 권종과 쿠폰은
              다음 결제 진입 시 서버에서 다시 검증됩니다.
            </p>

            <div className="mt-5 overflow-hidden rounded-xl border border-line-200">
              <div className="grid grid-cols-[8rem_minmax(0,1fr)_8rem] bg-slate-50 px-4 py-3 text-sm font-black text-ink-900">
                <span>구분</span>
                <span>항목</span>
                <span className="text-right">금액</span>
              </div>
              <label className="grid grid-cols-[8rem_minmax(0,1fr)_8rem] items-center border-t border-line-200 px-4 py-3 text-sm">
                <span className="font-bold text-ink-900">일반/권종</span>
                <select
                  aria-label="권종"
                  className="h-10 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={ticketType}
                  onChange={(event) => onTicketTypeChange(event.target.value as TicketType)}
                  disabled={isBusy}
                >
                  {TICKET_TYPE_OPTIONS.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
                <span className="text-right font-black text-ink-900">{formatCurrency(totalPrice)}</span>
              </label>
              <label className="grid grid-cols-[8rem_minmax(0,1fr)_8rem] items-center border-t border-line-200 px-4 py-3 text-sm">
                <span className="font-bold text-ink-900">쿠폰할인</span>
                <input
                  aria-label="쿠폰/프로모션 코드"
                  className="h-10 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={promotionCode}
                  onChange={(event) => onPromotionCodeChange(event.target.value)}
                  placeholder="쿠폰/프로모션 코드 입력"
                  disabled={isBusy}
                />
                <span className="text-right font-black text-red-600">검증 전</span>
              </label>
            </div>

            <div className="mt-5 rounded-xl bg-slate-50 p-4 text-sm leading-6 text-ink-700">
              할인 권종과 쿠폰은 결제 진입 시 실제 정책 기준으로 검증됩니다. 이미 사용한 쿠폰이거나
              대상 조건에 맞지 않으면 결제 진입이 거절될 수 있습니다.
            </div>
          </section>
        ) : (
          <section className="rounded-2xl border border-line-200 bg-white p-5">
            <p className="text-xs font-black uppercase tracking-[0.14em] text-brand-700">
              delivery & payment
            </p>
            <h2 className="mt-2 text-xl font-black tracking-[-0.04em] text-ink-900">
              수령선택/예매확인
            </h2>
            <div className="mt-5 grid gap-4">
              <label className="grid gap-2 text-sm font-bold text-ink-900">
                티켓 수령 방식
                <select
                  aria-label="티켓 수령 방식"
                  className="h-11 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={deliveryMethod}
                  onChange={(event) => onDeliveryMethodChange(event.target.value as TicketDeliveryMethod)}
                  disabled={isBusy}
                >
                  {DELIVERY_METHOD_OPTIONS.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </label>
              <label className="grid gap-2 text-sm font-bold text-ink-900">
                결제수단
                <select
                  aria-label="결제수단"
                  className="h-11 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={paymentMethodType}
                  onChange={(event) =>
                    onPaymentMethodTypeChange(event.target.value as CheckoutPaymentMethodType)
                  }
                  disabled={isBusy}
                >
                  {PAYMENT_METHOD_OPTIONS.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </label>
              <div className="rounded-xl border border-line-200 bg-slate-50 p-4 text-sm leading-6 text-ink-700">
                모바일 QR은 경기장 입장 시 QR 티켓을 사용합니다. 현장 종이 수령을 선택하면 입장
                방식이 현장 수령 기준으로 처리됩니다.
              </div>
              <div className="rounded-xl border border-line-200 bg-white p-4 text-sm">
                <p className="font-black text-ink-900">예매자 확인</p>
                <p className="mt-2 text-ink-700">
                  예매 확인, 취소처리 및 입장을 위해 개인정보 처리와 예매 유의사항에 동의한 것으로
                  간주합니다.
                </p>
              </div>
            </div>
          </section>
        )}
      </div>

      <aside className="rounded-2xl border border-line-200 bg-white p-5 shadow-sm">
        <p className="text-xs font-black uppercase tracking-[0.14em] text-brand-700">booking info</p>
        <h2 className="mt-2 text-lg font-black tracking-[-0.03em] text-ink-900">예매정보</h2>
        <div className="mt-4 space-y-3 text-sm">
          <div>
            <p className="text-xs font-bold text-ink-500">선택 좌석</p>
            <p className="mt-1 font-bold text-ink-900">{selectedSeatText}</p>
          </div>
          <div className="grid gap-2 border-t border-line-200 pt-3">
            <p className="flex justify-between">
              <span>권종</span>
              <strong>{ticketTypeLabel}</strong>
            </p>
            <p className="flex justify-between">
              <span>쿠폰</span>
              <strong>{promotionCode.trim() || "미사용"}</strong>
            </p>
            <p className="flex justify-between">
              <span>수령</span>
              <strong>{deliveryMethodLabel}</strong>
            </p>
            <p className="flex justify-between">
              <span>결제수단</span>
              <strong>{paymentMethodLabel}</strong>
            </p>
          </div>
          <div className="grid gap-2 border-t border-line-200 pt-3">
            <p className="flex justify-between">
              <span>티켓금액</span>
              <strong>{formatCurrency(totalPrice)}</strong>
            </p>
            <p className="flex justify-between">
              <span>쿠폰할인</span>
              <strong>결제 진입 시 검증</strong>
            </p>
            <p className="flex justify-between text-base font-black text-red-600">
              <span>총결제</span>
              <span>{formatCurrency(totalPrice)}</span>
            </p>
          </div>
          <p className="rounded-xl bg-red-50 px-3 py-2 text-xs font-bold text-red-700">
            취소/환불 기준:{" "}
            {refundDeadlineMinutes === null
              ? "서버 정책 확인 중"
              : `경기 시작 ${refundDeadlineMinutes}분 전까지 가능`}
          </p>
        </div>
        <div className="mt-5 grid gap-2">
          {step === "DISCOUNT" ? (
            <>
              <Button type="button" onClick={() => onStepChange("DELIVERY")} disabled={isBusy}>
                다음단계
              </Button>
              <Button type="button" variant="ghost" onClick={onReleaseAll} disabled={isBusy}>
                이전단계
              </Button>
            </>
          ) : (
            <>
              <Button type="button" onClick={onPaymentEntry} disabled={isBusy}>
                {paymentAction === "ENTRY" ? "결제창 이동 중..." : "결제하기"}
              </Button>
              <Button type="button" variant="ghost" onClick={() => onStepChange("DISCOUNT")} disabled={isBusy}>
                이전단계
              </Button>
            </>
          )}
        </div>
      </aside>
    </section>
  );
}
