import { ApiError, getApiErrorMessage } from "@/shared/api";

export function getRefundErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "PAYMENT_REFUND_DEADLINE_PASSED":
        return "환불 가능 시간을 지나 취소할 수 없습니다.";
      case "PAYMENT_ALREADY_FINALIZED":
        return "이미 종료된 결제라 추가 처리할 수 없습니다.";
      case "PAYMENT_INVALID_STATE":
        return "현재 결제 상태에서는 해당 요청을 처리할 수 없습니다.";
      case "PAYMENT_NOT_FOUND":
        return "결제 요청을 찾을 수 없습니다.";
      case "PAYMENT_NOT_OWNED":
        return "본인 결제 요청만 취소할 수 있습니다.";
      case "COMMON_UNAUTHORIZED":
        return "로그인이 필요합니다. 다시 로그인해 주세요.";
      default:
        return getApiErrorMessage(error, "환불 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "환불 처리 중 오류가 발생했습니다.");
}
