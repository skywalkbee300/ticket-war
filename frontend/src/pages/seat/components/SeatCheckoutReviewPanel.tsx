import type { SeatItem, TicketDeliveryMethod, TicketType } from "@/features/seat/model/types";
import { Button } from "@/shared/ui";
import { CouponPicker } from "@/features/coupon/CouponWallet";
import { getDiscountPolicies, quoteCoupon, type CouponQuote, type DiscountPolicy } from "@/features/coupon/api";
import { useEffect, useState } from "react";
import { formatCurrency, formatSeatLabel, toRemainingSeconds } from "../seat-display";
import {
  DELIVERY_METHOD_OPTIONS,
  TICKET_TYPE_OPTIONS,
} from "../seat-checkout-options";

type CheckoutStep = "DISCOUNT" | "DELIVERY";
type PaymentAction = "ENTRY" | "REFUND" | null;

interface SeatCheckoutReviewPanelProps {
  seats: SeatItem[];
  gameId: number;
  step: CheckoutStep;
  ticketType: TicketType;
  promotionCode: string;
  deliveryMethod: TicketDeliveryMethod;
  paymentAction: PaymentAction;
  cancellingHoldSeatId: number | null;
  batchHolding: boolean;
  refundDeadlineMinutes: number | null;
  onTicketTypeChange: (value: TicketType) => void;
  onPromotionCodeChange: (value: string) => void;
  onDeliveryMethodChange: (value: TicketDeliveryMethod) => void;
  onStepChange: (step: CheckoutStep) => void;
  onReleaseAll: () => void;
  onPaymentEntry: () => void;
}

function optionLabel<T extends string>(options: Array<{ value: T; label: string }>, value: T): string {
  return options.find((option) => option.value === value)?.label ?? "확인 필요";
}

export function SeatCheckoutReviewPanel({
  seats,
  gameId,
  step,
  ticketType,
  promotionCode,
  deliveryMethod,
  paymentAction,
  cancellingHoldSeatId,
  batchHolding,
  refundDeadlineMinutes,
  onTicketTypeChange,
  onPromotionCodeChange,
  onDeliveryMethodChange,
  onStepChange,
  onReleaseAll,
  onPaymentEntry,
}: SeatCheckoutReviewPanelProps) {
  const totalPrice = seats.reduce((sum, seat) => sum + seat.price, 0);
  const [policies,setPolicies]=useState<DiscountPolicy[]|null>(null);
  const quoteKey=JSON.stringify([seats.map(seat=>[seat.holdReservationId,seat.price]),ticketType,promotionCode.trim(),deliveryMethod]);
  const [priceResult,setPriceResult]=useState<{key:string;quote:CouponQuote}|null>(null);
  const priceQuote=priceResult?.key===quoteKey?priceResult.quote:null;
  useEffect(()=>{
    let active=true;
    const reservationIds=seats.map(seat=>seat.holdReservationId).filter((id):id is number=>id!==null);
    const timer=window.setTimeout(()=>{
      if(reservationIds.length!==seats.length||!reservationIds.length)return;
      void quoteCoupon({reservationIds,ticketType,code:promotionCode.trim()||null,deliveryMethod})
        .then(quote=>{if(active&&Number.isSafeInteger(quote.totalAmount)&&quote.totalAmount>0)setPriceResult({key:quoteKey,quote});})
        .catch(()=>{if(active)setPriceResult(null);});
    },250);
    return()=>{active=false;window.clearTimeout(timer);};
  },[seats,ticketType,promotionCode,deliveryMethod,quoteKey]);
  useEffect(()=>{let active=true;void getDiscountPolicies().then(response=>{if(active)setPolicies(response.policies);}).catch(()=>{});return()=>{active=false;};},[]);
  const requiresProof=policies?.find(p=>p.ticketType===ticketType)?.requiresProof ?? ticketType!=="ADULT";
  useEffect(()=>{if(requiresProof&&deliveryMethod!=="PAPER_PICKUP")onDeliveryMethodChange("PAPER_PICKUP");},[requiresProof,deliveryMethod,onDeliveryMethodChange]);
  const nearestHoldRemainingSeconds =
    seats.length > 0 ? Math.min(...seats.map((seat) => toRemainingSeconds(seat.holdExpiresAt))) : 0;
  const isBusy = paymentAction !== null || cancellingHoldSeatId !== null || batchHolding;
  const selectedSeatText = seats.map(formatSeatLabel).join(", ");
  const ticketTypeLabel = optionLabel(TICKET_TYPE_OPTIONS, ticketType);
  const deliveryMethodLabel = optionLabel(DELIVERY_METHOD_OPTIONS, deliveryMethod);

  return (
    <section className="checkout-workspace">
      <div className="space-y-5">
        <p className="rounded-lg border border-line-200 bg-white px-5 py-4 text-sm text-ink-700">선택하신 좌석이 선점되었습니다. 결제 가능 시간 안에 예매를 완료해 주세요.</p>
        <section className="checkout-step-panel">
          <h2 className="text-2xl font-black tracking-tight">{step === "DISCOUNT" ? "티켓종류, 할인, 매수 선택" : "수령 방법과 결제 확인"}</h2>
          <p className="mt-3 text-sm leading-6 text-ink-600">{step === "DISCOUNT" ? `${seats[0]?.section ?? "선택 구역"} ${seats.length}매입니다. 적용할 권종과 쿠폰을 선택하세요.` : "티켓을 어떻게 받을지 선택하고 결제 정보를 확인해 주세요."}</p>
          {step === "DISCOUNT" ? (
            <div className="mt-7 space-y-6">
              <label className="checkout-field">할인 대상 선택<select aria-label="권종" value={ticketType} onChange={(event) => { const value=event.target.value as TicketType; onTicketTypeChange(value); if(policies?.find(p=>p.ticketType===value)?.requiresProof ?? value!=="ADULT") onDeliveryMethodChange("PAPER_PICKUP"); }}>
                {TICKET_TYPE_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}{(policies?.find(p=>p.ticketType===option.value)?.percent ?? 0)>0?` · ${policies?.find(p=>p.ticketType===option.value)?.percent}% 할인`:""}</option>)}
              </select></label>
              {requiresProof?<p className="rounded-xl bg-amber-50 p-4 text-sm leading-6 text-amber-900">할인 대상 증빙은 경기장 수령처에서 확인합니다. 증빙 확인이 필요한 권종은 현장 수령으로 진행합니다. 온라인 자격 인증이 완료된 것은 아닙니다.</p>:null}
              <CouponPicker value={promotionCode} onChange={onPromotionCodeChange} gameId={gameId} ticketType={ticketType}/>
              <p className="text-xs leading-6 text-ink-600">등록된 할인 정책과 쿠폰을 서버에서 확인한 후 최종 금액을 표시합니다. 할인율이 등록되지 않은 권종은 기본 금액이 적용됩니다.</p>
            </div>
          ) : (
            <div className="mt-7 space-y-6">
              <label className="checkout-field">티켓 수령 방식<select value={requiresProof?"PAPER_PICKUP":deliveryMethod} disabled={requiresProof} onChange={(event) => onDeliveryMethodChange(event.target.value as TicketDeliveryMethod)}>
                {DELIVERY_METHOD_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select></label>
              <p className="text-sm leading-6 text-ink-600">{deliveryMethod === "MOBILE_QR" ? "발권 후 내 티켓의 QR로 입장할 수 있습니다." : "경기장 수령처에서 티켓을 받아 입장합니다."}</p>
            </div>
          )}
          <div className="mt-8 flex flex-col-reverse gap-3 border-t border-line-200 pt-5 sm:flex-row sm:justify-between">
            <Button variant="ghost" onClick={step === "DISCOUNT" ? onReleaseAll : () => onStepChange("DISCOUNT")} disabled={isBusy}>이전단계</Button>
            <Button className="min-h-12 sm:min-w-40" onClick={step === "DISCOUNT" ? () => onStepChange("DELIVERY") : onPaymentEntry} disabled={isBusy || nearestHoldRemainingSeconds <= 0}>
              {step === "DISCOUNT" ? "다음단계" : paymentAction === "ENTRY" ? "결제창 이동 중..." : "결제창으로 이동"}
            </Button>
          </div>
          {step === "DISCOUNT" ? <p className="mt-4 text-xs leading-6 text-ink-600">좌석 선택으로 돌아가면 선점이 해제되고 대기열에 다시 입장합니다.</p> : null}
        </section>
      </div>
      <aside className="checkout-order-summary" aria-label="예매 선택 요약">
        <h2 className="text-lg font-black">예매정보</h2>
        <p className="mt-5 text-xs font-semibold text-ink-600">선택 좌석 · {seats.length}석</p><p className="mt-2 text-sm font-bold leading-6">{selectedSeatText}</p>
        <dl className="mt-5 space-y-3 border-t border-line-200 pt-5 text-sm">
          <div className="grid grid-cols-[auto_minmax(0,1fr)] items-start gap-4"><dt className="text-ink-600">권종</dt><dd className="text-right font-semibold">{ticketTypeLabel}</dd></div>
          <div className="grid grid-cols-[auto_minmax(0,1fr)] items-start gap-4"><dt className="text-ink-600">쿠폰</dt><dd className="break-all text-right font-semibold">{promotionCode.trim() || "미사용"}</dd></div>
          <div className="grid grid-cols-[auto_minmax(0,1fr)] items-start gap-4"><dt className="text-ink-600">수령</dt><dd className="text-right font-semibold">{deliveryMethodLabel}</dd></div>
        </dl>
        <div className="mt-6 border-t border-line-200 pt-5"><p className="text-xs text-ink-600">{priceQuote?"할인 적용 예상 금액":"기본 예상 금액"}</p><p className="mt-2 text-3xl font-black tabular-nums">{formatCurrency(priceQuote?.totalAmount??totalPrice)}</p>{priceQuote&&priceQuote.discountAmount>0?<p className="mt-2 text-sm font-semibold text-emerald-800">{formatCurrency(priceQuote.discountAmount)} 할인 적용</p>:null}<p className="mt-3 text-xs leading-5 text-ink-600">최종 결제 금액은 서버 검증 후 결제창에 표시됩니다.</p></div>
        <p className="mt-6 text-xs leading-6 text-ink-600">취소/환불 기준: {refundDeadlineMinutes === null ? "서버 정책 확인 중" : `경기 시작 ${refundDeadlineMinutes}분 전까지 가능`}</p>
      </aside>
    </section>
  );
}
