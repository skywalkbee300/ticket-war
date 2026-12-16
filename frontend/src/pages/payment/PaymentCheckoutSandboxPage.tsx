import { BookingLink as Link } from "@/features/seat/ui/BookingLink";
import { useMemo } from "react";
import { useNavigate, useSearchParams } from "react-router";
import type { PaymentCheckoutOutcome } from "@/features/payment/model/types";
import { Button, Card } from "@/shared/ui";
import { readPaymentDeadline, usePaymentRemainingSeconds } from "@/features/payment/model/payment-deadline";
import { readCheckoutSummary } from "@/features/payment/model/checkout-result-storage";
import { PaymentCountdown } from "@/features/payment/ui/PaymentCountdown";

function buildProviderTransactionId(provider: string, outcome: PaymentCheckoutOutcome): string {
  const timestamp = Date.now();
  const random = Math.random().toString(36).slice(2, 8);
  return `${provider}-${outcome}-${timestamp}-${random}`.toLowerCase();
}

function mapProviderStatus(outcome: PaymentCheckoutOutcome): string {
  switch (outcome) {
    case "SUCCESS":
      return "PAID";
    case "FAIL":
      return "FAILED";
    case "CANCEL":
      return "CANCELED";
  }
}

function buildReceiptNumber(provider: string, txId: string): string {
  return `${provider}-receipt-${txId}`.toLowerCase();
}

function toPaymentMethodLabel(value: string): string {
  switch (value) {
    case "EASY_PAY":
      return "간편결제";
    case "BANK_TRANSFER":
      return "계좌이체";
    case "CARD":
      return "신용/체크카드";
    default:
      return value;
  }
}

export function PaymentCheckoutSandboxPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const checkoutToken = searchParams.get("token")?.trim() ?? "";
  const gameId = Number(searchParams.get("gameId") ?? "0");
  const deadline = readPaymentDeadline(gameId);
  const remaining = usePaymentRemainingSeconds(deadline);
  const summary = readCheckoutSummary(gameId);
  const provider = searchParams.get("provider")?.trim() || "TICKET_WAR_SANDBOX";
  const paymentMethodType = searchParams.get("method")?.trim() || "CARD";
  const paymentMethodLabel =
    searchParams.get("methodLabel")?.trim() || toPaymentMethodLabel(paymentMethodType);

  const isValid = checkoutToken.length > 0 && Number.isFinite(gameId) && gameId > 0;
  const seatPath = isValid ? `/games/${gameId}/seats` : "/";

  const callbackBase = useMemo(
    () => (isValid ? `/payments/checkout?token=${encodeURIComponent(checkoutToken)}&gameId=${gameId}&provider=${encodeURIComponent(provider)}` : ""),
    [checkoutToken, gameId, isValid, provider]
  );

  const completeByOutcome = async (outcome: PaymentCheckoutOutcome) => {
    if (!isValid || remaining === 0) {
      return;
    }
    const txId = buildProviderTransactionId(provider, outcome);
    const providerStatus = mapProviderStatus(outcome);
    const callbackUrl =
      `${callbackBase}&outcome=${outcome}` +
      `&status=${encodeURIComponent(providerStatus)}` +
      `&txId=${encodeURIComponent(txId)}` +
      (outcome === "SUCCESS"
        ? `&method=${encodeURIComponent(paymentMethodType)}&methodLabel=${encodeURIComponent(paymentMethodLabel)}&receiptNo=${encodeURIComponent(buildReceiptNumber(provider, txId))}`
        : "");
    await navigate(callbackUrl);
  };

  return (
    <main className="app-shell">
      <header className="mb-6 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <h1 className="section-title">PG 샌드박스 결제창</h1>
        <p className="section-desc">
          샌드박스 결제 결과를 선택하면 콜백 URL로 리다이렉트되어 서버 반영이 진행됩니다.
        </p>
      </header>

      <Card title="결제 시뮬레이션">
        {isValid ? <div className="mb-6"><PaymentCountdown deadline={deadline} />{summary ? <p className="mt-5 text-2xl font-black">{summary.totalAmount.toLocaleString()}원 · {summary.seats.length}석</p> : null}</div> : null}
        {!isValid ? (
          <div className="space-y-3">
            <p className="text-sm text-red-600">
              결제 세션 정보가 올바르지 않습니다. 좌석 화면에서 결제를 다시 시작해 주세요.
            </p>
            <Link to={seatPath}>
              <Button type="button">좌석 화면으로 이동</Button>
            </Link>
          </div>
        ) : (
          <div className="space-y-3">
            <p className="text-sm text-ink-700">provider: {provider}</p>
            <p className="text-sm text-ink-700">결제수단: {paymentMethodLabel}</p>
            {remaining === 0 ? <p role="alert" className="text-sm text-red-700">결제 가능 시간이 만료되었습니다. 좌석을 다시 선택해 주세요.</p> : null}
            <div className="flex flex-wrap gap-2">
              <Button type="button" disabled={remaining === 0} onClick={() => void completeByOutcome("SUCCESS")}>
                결제 승인 (샌드박스)
              </Button>
              <Button type="button" variant="ghost" disabled={remaining === 0} onClick={() => void completeByOutcome("FAIL")}>
                결제 실패 (샌드박스)
              </Button>
              <Button type="button" variant="ghost" disabled={remaining === 0} onClick={() => void completeByOutcome("CANCEL")}>
                결제 취소 (샌드박스)
              </Button>
            </div>
            <Link to={seatPath}>
              <Button type="button" variant="ghost">
                좌석 화면으로 돌아가기
              </Button>
            </Link>
          </div>
        )}
      </Card>
    </main>
  );
}
