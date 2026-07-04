import { useMemo } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
import type { PaymentCheckoutOutcome } from "@/features/payment/model/types";
import { Button, Card } from "@/shared/ui";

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
    if (!isValid) {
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
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">pg sandbox</p>
        <h1 className="section-title mt-3">PG 샌드박스 결제창</h1>
        <p className="section-desc">
          샌드박스 결제 결과를 선택하면 콜백 URL로 리다이렉트되어 서버 반영이 진행됩니다.
        </p>
      </header>

      <Card title="결제 시뮬레이션">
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
            <p className="text-xs text-ink-600">token: {checkoutToken.slice(0, 12)}...</p>
            <div className="flex flex-wrap gap-2">
              <Button type="button" onClick={() => void completeByOutcome("SUCCESS")}>
                결제 승인 (샌드박스)
              </Button>
              <Button type="button" variant="ghost" onClick={() => void completeByOutcome("FAIL")}>
                결제 실패 (샌드박스)
              </Button>
              <Button type="button" variant="ghost" onClick={() => void completeByOutcome("CANCEL")}>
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
