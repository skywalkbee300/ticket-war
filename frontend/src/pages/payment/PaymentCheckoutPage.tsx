import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router";
import { paymentCheckoutCompleteApi } from "@/features/payment/api/payment-api";
import { storeCheckoutResult } from "@/features/payment/model/checkout-result-storage";
import { clearPendingCheckoutHoldReservationIds } from "@/features/payment/model/pending-checkout-holds";
import type { PaymentCheckoutOutcome } from "@/features/payment/model/types";
import { ApiError, getApiErrorMessage } from "@/shared/api";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { Button, Card } from "@/shared/ui";

function getCheckoutErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "PAYMENT_CHECKOUT_TOKEN_INVALID":
        return "결제창 세션이 유효하지 않습니다. 좌석 화면에서 결제를 다시 시작해 주세요.";
      case "PAYMENT_CHECKOUT_TOKEN_EXPIRED":
        return "결제창 세션이 만료되었습니다. 좌석 화면에서 결제를 다시 시작해 주세요.";
      case "PAYMENT_CHECKOUT_TOKEN_REUSED":
        return "이미 처리된 결제 세션입니다. 좌석 화면에서 상태를 확인해 주세요.";
      case "PAYMENT_NOT_FOUND":
        return "결제 요청을 찾을 수 없습니다. 좌석 화면에서 다시 시도해 주세요.";
      case "PAYMENT_PROVIDER_CONFIRMATION_REQUIRED":
        return "PG 승인 결과를 확인하고 있습니다. 잠시 후 마이 예매에서 최신 상태를 확인해 주세요.";
      case "PAYMENT_INVALID_STATE":
      case "PAYMENT_ALREADY_FINALIZED":
        return "현재 결제 상태에서는 해당 요청을 처리할 수 없습니다.";
      default:
        return getApiErrorMessage(error, "결제 콜백 처리 중 오류가 발생했습니다.");
    }
  }

  return getApiErrorMessage(error, "결제 콜백 처리 중 오류가 발생했습니다.");
}

function parseOutcome(value: string | null): PaymentCheckoutOutcome | null {
  switch ((value ?? "").trim().toUpperCase()) {
    case "SUCCESS":
      return "SUCCESS";
    case "FAIL":
      return "FAIL";
    case "CANCEL":
      return "CANCEL";
    default:
      return null;
  }
}

function isSuccessStatus(providerStatus: string): boolean {
  const normalized = providerStatus.trim().toUpperCase();
  return normalized === "SUCCESS" || normalized === "SUCCEEDED" || normalized === "PAID" || normalized === "APPROVED";
}

function processingLabel(outcome: PaymentCheckoutOutcome | null): string {
  switch (outcome) {
    case "SUCCESS":
      return "결제 승인 결과를 반영하고 있습니다...";
    case "FAIL":
      return "결제 실패 결과를 반영하고 있습니다...";
    case "CANCEL":
      return "결제 취소 결과를 반영하고 있습니다...";
    default:
      return "";
  }
}

export function PaymentCheckoutPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const hasSubmittedRef = useRef(false);

  const checkoutToken = searchParams.get("token")?.trim() ?? "";
  const gameId = Number(searchParams.get("gameId") ?? "0");
  const outcome = parseOutcome(searchParams.get("outcome"));
  const provider = searchParams.get("provider")?.trim() || "TICKET_WAR_SANDBOX";
  const providerStatus = searchParams.get("status")?.trim() ?? "";
  const providerTransactionId = searchParams.get("txId")?.trim() ?? "";
  const paymentMethodType = searchParams.get("method")?.trim() ?? "";
  const paymentMethodLabel = searchParams.get("methodLabel")?.trim() ?? "";
  const receiptNumber = searchParams.get("receiptNo")?.trim() ?? "";

  const fallbackSeatPath =
    Number.isFinite(gameId) && gameId > 0 ? `/games/${gameId}/seats` : "/";
  const fallbackSandboxPath =
    Number.isFinite(gameId) && gameId > 0 && checkoutToken.length > 0
      ? `/payments/checkout/sandbox?token=${encodeURIComponent(checkoutToken)}&gameId=${gameId}&provider=${encodeURIComponent(provider)}`
      : fallbackSeatPath;

  const isTokenValid = checkoutToken.length > 0;
  const isOutcomeValid = outcome !== null;
  const hasProviderStatus = providerStatus.length > 0;
  const shouldSubmit = isTokenValid && (isOutcomeValid || hasProviderStatus);

  const submitCheckout = useCallback(async () => {
    if (!isTokenValid || (!outcome && !hasProviderStatus)) {
      return;
    }
    setProcessing(true);
    setError(null);

    const reason =
      (outcome && outcome !== "SUCCESS") || (!outcome && !isSuccessStatus(providerStatus))
        ? providerTransactionId
          ? `${provider} callback tx=${providerTransactionId}`
          : `${provider} callback`
        : undefined;

    try {
      const response = await paymentCheckoutCompleteApi({
        checkoutToken,
        ...(outcome ? { outcome } : {}),
        ...(provider ? { provider } : {}),
        ...(providerStatus ? { providerStatus } : {}),
        ...(providerTransactionId ? { providerTransactionId } : {}),
        ...(paymentMethodType ? { paymentMethodType } : {}),
        ...(paymentMethodLabel ? { paymentMethodLabel } : {}),
        ...(receiptNumber ? { receiptNumber } : {}),
        ...(reason ? { reason } : {}),
      });
      clearPendingCheckoutHoldReservationIds(response.gameId);
      storeCheckoutResult(response);
      await navigate(`/payments/complete?gameId=${response.gameId}`, { replace: true });
    } catch (exception) {
      setError(getCheckoutErrorMessage(exception));
      hasSubmittedRef.current = false;
    } finally {
      setProcessing(false);
    }
  }, [
    checkoutToken,
    hasProviderStatus,
    isTokenValid,
    navigate,
    outcome,
    provider,
    providerStatus,
    providerTransactionId,
    paymentMethodLabel,
    paymentMethodType,
    receiptNumber,
  ]);

  useEffect(() => {
    if (!shouldSubmit || hasSubmittedRef.current) {
      return;
    }
    hasSubmittedRef.current = true;
    void submitCheckout();
  }, [shouldSubmit, submitCheckout]);

  const label = useMemo(() => processingLabel(outcome), [outcome]);

  return (
    <main className="app-shell">
      <NoticeBanner screen="PAYMENT" />

      <header className="mb-6 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">payment callback</p>
        <h1 className="section-title mt-3">결제 콜백 처리</h1>
        <p className="section-desc">
          PG 콜백 파라미터를 받아 결제 상태를 서버에 반영합니다. 처리 후 좌석 화면에서 결과와
          다음 행동을 안내합니다.
        </p>
      </header>

      <Card title="결제 결과 반영">
        {!isTokenValid ? (
          <div className="space-y-3">
            <p className="text-sm text-red-600">
              결제창 세션 토큰이 없습니다. 좌석 화면에서 결제를 다시 시작해 주세요.
            </p>
            <Link to={fallbackSeatPath}>
              <Button type="button">좌석 화면으로 이동</Button>
            </Link>
            <Link to="/bookings">
              <Button type="button" variant="ghost">마이 예매로 이동</Button>
            </Link>
          </div>
        ) : !isOutcomeValid && !hasProviderStatus ? (
          <div className="space-y-3">
            <p className="text-sm text-red-600">
              결제 콜백 결과(outcome/status)가 없어 처리할 수 없습니다. PG 화면에서 다시 시도해 주세요.
            </p>
            <div className="flex flex-wrap gap-2">
              <Link to={fallbackSandboxPath}>
                <Button type="button">샌드박스로 돌아가기</Button>
              </Link>
              <Link to={fallbackSeatPath}>
                <Button type="button" variant="ghost">좌석 화면으로 이동</Button>
              </Link>
              <Link to="/bookings">
                <Button type="button" variant="ghost">마이 예매로 이동</Button>
              </Link>
            </div>
          </div>
        ) : (
          <div className="space-y-3">
            <p className="text-sm text-ink-700">
              {label || "결제 결과를 반영 중입니다..."}
            </p>
            <p className="text-xs text-ink-600">
              provider: {provider}
              {providerTransactionId ? ` · txId: ${providerTransactionId}` : ""}
              {paymentMethodType ? ` · method: ${paymentMethodType}` : ""}
            </p>
            {error ? <p className="text-sm text-red-600">{error}</p> : null}
            {error ? (
              <div className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
                이미 결제가 반영되었거나 세션이 만료된 경우, 마이 예매에서 최신 예약/결제 상태를
                먼저 확인해 주세요.
              </div>
            ) : (
              <div className="rounded-xl border border-line-200 bg-slate-50 px-3 py-2 text-xs text-ink-700">
                처리 완료 후 예매 결과 화면으로 이동하며, 내 티켓/마이 예매 확인 버튼이 함께 제공됩니다.
              </div>
            )}
            <div className="flex flex-wrap gap-2">
              <Button
                type="button"
                onClick={() => void submitCheckout()}
                disabled={processing}
              >
                {processing ? "재처리 중..." : "다시 반영 시도"}
              </Button>
              <Link to={fallbackSandboxPath}>
                <Button type="button" variant="ghost" disabled={processing}>
                  샌드박스로 돌아가기
                </Button>
              </Link>
              <Link to={fallbackSeatPath}>
                <Button type="button" variant="ghost" disabled={processing}>
                  좌석 화면으로 이동
                </Button>
              </Link>
              <Link to="/bookings">
                <Button type="button" variant="ghost" disabled={processing}>
                  마이 예매로 이동
                </Button>
              </Link>
            </div>
          </div>
        )}
      </Card>
    </main>
  );
}
