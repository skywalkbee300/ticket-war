import { BookingLink as Link } from "@/features/seat/ui/BookingLink";
import { isBookingWindow } from "@/features/seat/ui/booking-window";
import { useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router";
import { getTossContext, confirmToss, type TossContext } from "@/features/payment/api/toss-api";
import { loadTossSdk, type TossWidgets } from "@/features/payment/model/toss-sdk";
import { storeCheckoutResult } from "@/features/payment/model/checkout-result-storage";
import { clearPendingCheckoutHoldReservationIds } from "@/features/payment/model/pending-checkout-holds";
import { getApiErrorMessage } from "@/shared/api/errors";
import { Button, Card } from "@/shared/ui";
import { clearPaymentDeadline, readPaymentDeadline, storePaymentDeadline, usePaymentRemainingSeconds } from "@/features/payment/model/payment-deadline";
import { PaymentCountdown } from "@/features/payment/ui/PaymentCountdown";
import { readCheckoutSummary } from "@/features/payment/model/checkout-result-storage";
import { readCheckoutDraft } from "@/features/payment/model/checkout-draft";
import { DELIVERY_METHOD_OPTIONS, TICKET_TYPE_OPTIONS } from "@/pages/seat/seat-checkout-options";

export function PaymentCheckoutTossPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const token = params.get("token") ?? "";
  const result = params.get("result");
  const paymentKey = params.get("paymentKey") ?? "";
  const orderId = params.get("orderId") ?? "";
  const amount = Number(params.get("amount"));
  const gameId = Number(params.get("gameId"));
  const [deadline, setDeadline] = useState(() => readPaymentDeadline(gameId));
  const remaining = usePaymentRemainingSeconds(deadline);
  const summary = readCheckoutSummary(gameId);
  const draft = readCheckoutDraft(gameId);
  const [context, setContext] = useState<TossContext | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [ready, setReady] = useState(false);
  const [confirmed, setConfirmed] = useState(false);
  const [retry, setRetry] = useState(0);
  const widgetsRef = useRef<TossWidgets | null>(null);
  const confirmationRef = useRef<Promise<void> | null>(null);

  useEffect(() => {
    if (result !== "success" || !token || !paymentKey || !orderId || !Number.isSafeInteger(amount) || amount <= 0) return;
    if (confirmationRef.current) return;
    confirmationRef.current = confirmToss({ checkoutToken: token, paymentKey, orderId, amount })
      .then(async (response) => {
        setConfirmed(true);
        clearPendingCheckoutHoldReservationIds(response.gameId);
        clearPaymentDeadline(response.gameId);
        let storageUnavailable = false;
        try { storeCheckoutResult(response); } catch { storageUnavailable = true; }
        try {
          await navigate(`/payments/complete?gameId=${response.gameId}`, {
            replace: true, state: { checkoutResult: response, storageUnavailable },
          });
        } catch {
          setError("결제 응답은 확인했지만 결과 화면으로 이동하지 못했습니다. 다시 결제하지 말고 내 예매 상태를 확인해 주세요.");
        }
      }).catch((exception: unknown) => {
        setError(getApiErrorMessage(exception, "결제 승인 상태를 확인하지 못했습니다. 다시 확인해 주세요."));
        confirmationRef.current = null;
      });
  }, [amount, navigate, orderId, paymentKey, result, retry, token]);

  useEffect(() => {
    if (!token || result) return;
    let stopped = false;
    const rendered: Array<{ destroy(): Promise<void> }> = [];
    setReady(false);
    setError(null);
    void (async () => {
      try {
        const info = await getTossContext(token);
        if (info.expiresAt) {
          storePaymentDeadline(gameId, info.expiresAt);
          if (!stopped) setDeadline(info.expiresAt);
        }
        const sdk = await loadTossSdk();
        if (stopped) return;
        const widgets = sdk(info.clientKey).widgets({ customerKey: info.orderId });
        await widgets.setAmount({ currency: "KRW", value: info.amount });
        if (stopped) return;
        rendered.push(await widgets.renderPaymentMethods({ selector: "#toss-payment-methods", variantKey: "DEFAULT" }));
        if (stopped) { await rendered[0].destroy(); return; }
        rendered.push(await widgets.renderAgreement({ selector: "#toss-agreement", variantKey: "AGREEMENT" }));
        if (stopped) { await Promise.all(rendered.map((view) => view.destroy())); return; }
        widgetsRef.current = widgets;
        setContext(info);
        setReady(true);
      } catch (exception) {
        if (!stopped) setError(getApiErrorMessage(exception, "토스 결제창을 준비하지 못했습니다."));
      }
    })();
    return () => {
      stopped = true;
      widgetsRef.current = null;
      void Promise.all(rendered.map((view) => view.destroy())).catch(() => {});
    };
  }, [result, retry, token, gameId]);

  const pay = async () => {
    if (!widgetsRef.current || !context || busy || remaining === 0) return;
    setBusy(true);
    setError(null);
    try { await widgetsRef.current.requestPayment({ orderId: context.orderId, orderName: context.orderName,
      successUrl: context.successUrl, failUrl: context.failUrl });
    } catch (exception) { setError(getApiErrorMessage(exception, "결제가 취소되었거나 진행되지 않았습니다.")); }
    finally { setBusy(false); }
  };
  const callbackInvalid = result === "success" && (!paymentKey || !orderId || !Number.isSafeInteger(amount) || amount <= 0);
  return (
    <main className="app-shell">
      {!result ? <div className="mb-5 flex flex-wrap items-center justify-between gap-4"><div><h1 className="text-2xl font-black">주문 확인과 결제</h1></div><PaymentCountdown deadline={deadline} /></div> : null}
      <Card title="토스 테스트 결제" description="테스트 환경입니다. 실제 금액은 청구되지 않습니다.">
        <div className="space-y-5">
        {!token || callbackInvalid ? <p role="alert">유효하지 않은 결제 요청입니다.</p> : result === "fail" ? (
          <p role="alert">결제를 완료하지 못했습니다. 좌석 화면에서 예매 상태를 확인해 주세요.</p>
        ) : result === "success" ? <p>{confirmed ? "결제 응답을 확인했습니다. 예매 내역에서 최종 상태를 확인해 주세요." : "서버에서 결제 승인과 주문 금액을 확인하고 있습니다."}</p> : (
          <div className="space-y-4">
            <div className="flex flex-wrap items-end justify-between gap-3 border-b border-line-200 pb-5"><div><p className="text-sm font-semibold text-ink-700">{context?.orderName ?? "결제창 준비 중..."}</p>{summary ? <p className="mt-2 text-xs leading-6 text-ink-600">{summary.seats.map((seat) => seat.label).join(", ")}</p> : null}</div><p className="text-3xl font-black tabular-nums">{context ? `${context.amount.toLocaleString()}원` : "-"}</p></div>
            {draft ? <div className="rounded-xl bg-surface-50 p-4 text-sm"><dl className="grid gap-3 sm:grid-cols-3"><div><dt className="text-xs text-ink-600">권종</dt><dd className="mt-1 font-bold">{TICKET_TYPE_OPTIONS.find((option) => option.value === draft.ticketType)?.label}</dd></div><div><dt className="text-xs text-ink-600">쿠폰</dt><dd className="mt-1 break-all font-bold">{draft.promotionCode || "미사용"}</dd></div><div><dt className="text-xs text-ink-600">수령 방식</dt><dd className="mt-1 font-bold">{DELIVERY_METHOD_OPTIONS.find((option) => option.value === draft.deliveryMethod)?.label}</dd></div></dl>
              <p className="mt-3 text-xs leading-6 text-ink-600">결제 주문이 준비된 뒤에는 할인·쿠폰을 바꿀 수 없습니다. 변경하려면 아래의 좌석 선택으로 돌아가기를 이용해 주세요.</p></div> : null}
            <div id="toss-payment-methods" />
            <div id="toss-agreement" />
          </div>
        )}
        {error ? (
          <div className="flex flex-col gap-3 rounded-xl border border-red-200 bg-red-50 p-4 sm:flex-row sm:items-center sm:justify-between">
            <p role="alert" className="min-w-0 text-sm leading-6 text-red-700">{error}</p>
            {!confirmed ? <Button variant="ghost" className="shrink-0 self-start sm:self-auto" type="button" onClick={() => {setError(null);setRetry((value) => value + 1);}}>다시 확인</Button> : null}
          </div>
        ) : null}
        {!result && remaining === 0 ? <p role="alert" className="rounded-lg bg-red-50 p-4 text-sm text-red-700">결제 가능 시간이 만료되었습니다. 좌석 선택으로 돌아가 다시 입장해 주세요.</p> : null}
        <div className="flex flex-col gap-4 border-t border-line-200 pt-5 sm:flex-row sm:items-center sm:justify-between">
          <nav aria-label="결제 화면 이동" className="flex flex-wrap gap-x-5 gap-y-2 text-sm font-semibold text-ink-700">
            <Link className="inline-flex min-h-10 items-center underline underline-offset-4 hover:text-brand-700" to={Number.isSafeInteger(gameId) && gameId > 0 ? `/games/${gameId}/seats?reenter=1` : "/sports"}>좌석 선택으로 돌아가기</Link>
            {!isBookingWindow() || confirmed ? <Link className="inline-flex min-h-10 items-center underline underline-offset-4 hover:text-brand-700" to="/bookings">내 예매 상태 확인</Link> : null}
          </nav>
          {token && !result ? (
            <Button className="w-full shrink-0 sm:w-auto sm:min-w-40" type="button" disabled={!ready || busy || remaining === 0} onClick={() => void pay()}>{busy ? "결제 진행 중..." : "결제하기"}</Button>
          ) : null}
        </div>
        <p className="text-xs leading-6 text-ink-600">좌석 선택으로 돌아가면 선점이 해제되고 대기열에 다시 입장합니다.</p>
        </div>
      </Card>
    </main>
  );
}
