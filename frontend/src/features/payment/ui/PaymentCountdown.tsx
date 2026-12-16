import { usePaymentRemainingSeconds } from "../model/payment-deadline";

export function PaymentCountdown({ deadline }: { deadline: string | null }) {
  const seconds = usePaymentRemainingSeconds(deadline);
  const value = seconds === null ? "확인 중" : `${Math.floor(seconds / 60).toString().padStart(2, "0")}:${(seconds % 60).toString().padStart(2, "0")}`;
  return <div className="payment-countdown" role="timer" aria-label="결제 가능 시간">
    <div><p className="text-xs font-semibold text-ink-600">결제 가능 시간</p><p className="text-2xl font-black tabular-nums text-brand-700">{value}</p></div>
    <p className="max-w-52 text-xs leading-5 text-ink-600">시간 내 결제하지 않으면<br />선점한 좌석이 해제됩니다.</p>
  </div>;
}
