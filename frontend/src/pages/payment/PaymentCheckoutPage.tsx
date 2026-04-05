import { useMemo, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { paymentCheckoutCompleteApi } from "@/features/payment/api/payment-api";
import { storeCheckoutResult } from "@/features/payment/model/checkout-result-storage";
import type { PaymentCheckoutOutcome } from "@/features/payment/model/types";
import { ApiError, getApiErrorMessage } from "@/shared/api";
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
      case "PAYMENT_INVALID_STATE":
      case "PAYMENT_ALREADY_FINALIZED":
        return "현재 결제 상태에서는 해당 요청을 처리할 수 없습니다.";
      default:
        return getApiErrorMessage(error, "결제창 처리 중 오류가 발생했습니다.");
    }
  }

  return getApiErrorMessage(error, "결제창 처리 중 오류가 발생했습니다.");
}

function outcomeLabel(outcome: PaymentCheckoutOutcome | null): string {
  switch (outcome) {
    case "SUCCESS":
      return "결제 승인 처리 중...";
    case "FAIL":
      return "결제 실패 처리 중...";
    case "CANCEL":
      return "결제 취소 처리 중...";
    default:
      return "";
  }
}

export function PaymentCheckoutPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const [processingOutcome, setProcessingOutcome] = useState<PaymentCheckoutOutcome | null>(null);
  const [error, setError] = useState<string | null>(null);

  const checkoutToken = searchParams.get("token")?.trim() ?? "";
  const gameId = Number(searchParams.get("gameId") ?? "0");
  const fallbackSeatPath =
    Number.isFinite(gameId) && gameId > 0 ? `/games/${gameId}/seats` : "/";

  const isTokenValid = checkoutToken.length > 0;

  const processingLabel = useMemo(() => outcomeLabel(processingOutcome), [processingOutcome]);

  const completeCheckout = async (outcome: PaymentCheckoutOutcome) => {
    if (!isTokenValid || processingOutcome !== null) {
      return;
    }
    setError(null);
    setProcessingOutcome(outcome);

    try {
      const response = await paymentCheckoutCompleteApi({
        checkoutToken,
        outcome,
      });
      storeCheckoutResult(response);
      await navigate(`/games/${response.gameId}/seats?checkout=done`, { replace: true });
    } catch (exception) {
      setError(getCheckoutErrorMessage(exception));
    } finally {
      setProcessingOutcome(null);
    }
  };

  return (
    <main className="app-shell">
      <header className="mb-6 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">payment checkout</p>
        <h1 className="section-title mt-3">결제창</h1>
        <p className="section-desc">실결제 연동 v1 결제 흐름(모의 PG) 화면입니다.</p>
      </header>

      <Card title="결제 진행">
        {!isTokenValid ? (
          <div className="space-y-3">
            <p className="text-sm text-red-600">
              결제창 세션 토큰이 없습니다. 좌석 화면에서 결제를 다시 시작해 주세요.
            </p>
            <Link to={fallbackSeatPath}>
              <Button type="button">좌석 화면으로 이동</Button>
            </Link>
          </div>
        ) : (
          <div className="space-y-3">
            <p className="text-sm text-ink-700">
              결제 결과를 선택하면 서버가 결제 상태를 반영하고 좌석 화면으로 돌아갑니다.
            </p>
            <div className="flex flex-wrap gap-2">
              <Button
                type="button"
                onClick={() => void completeCheckout("SUCCESS")}
                disabled={processingOutcome !== null}
              >
                {processingOutcome === "SUCCESS" ? "결제 승인 처리 중..." : "결제 승인"}
              </Button>
              <Button
                type="button"
                variant="ghost"
                onClick={() => void completeCheckout("FAIL")}
                disabled={processingOutcome !== null}
              >
                {processingOutcome === "FAIL" ? "결제 실패 처리 중..." : "결제 실패"}
              </Button>
              <Button
                type="button"
                variant="ghost"
                onClick={() => void completeCheckout("CANCEL")}
                disabled={processingOutcome !== null}
              >
                {processingOutcome === "CANCEL" ? "결제 취소 처리 중..." : "결제 취소"}
              </Button>
            </div>
            {processingLabel ? <p className="text-xs text-ink-600">{processingLabel}</p> : null}
            {error ? <p className="text-sm text-red-600">{error}</p> : null}
            <Link to={fallbackSeatPath}>
              <Button type="button" variant="ghost" disabled={processingOutcome !== null}>
                좌석 화면으로 돌아가기
              </Button>
            </Link>
          </div>
        )}
      </Card>
    </main>
  );
}
