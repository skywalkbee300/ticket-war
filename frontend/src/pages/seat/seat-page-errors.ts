import { ApiError, getApiErrorMessage } from "@/shared/api";

export function getHoldErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "QUEUE_CAPACITY_EXCEEDED":
        return "현재 접속자가 많아 좌석 선점 대기 중입니다. 잠시 후 다시 시도해 주세요.";
      case "QUEUE_TOKEN_INVALID":
      case "QUEUE_TOKEN_EXPIRED":
      case "QUEUE_TOKEN_REUSED":
        return "입장 토큰이 유효하지 않습니다. 다시 시도해 주세요.";
      case "QUEUE_REQUIRED":
      case "QUEUE_NOT_READY":
        return "아직 입장 순서가 아닙니다. 순번이 될 때까지 잠시 기다려 주세요.";
      case "RATE_LIMITED":
        return "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.";
      case "BOT_PATTERN_DETECTED":
        return "비정상 요청 패턴이 감지되어 요청이 차단되었습니다. 잠시 후 다시 시도해 주세요.";
      case "CAPTCHA_REQUIRED":
        return "CAPTCHA 검증이 필요합니다. CAPTCHA를 완료한 뒤 다시 시도해 주세요.";
      case "CAPTCHA_INVALID":
        return "CAPTCHA 검증에 실패했습니다. 다시 시도해 주세요.";
      case "CAPTCHA_VERIFY_FAILED":
        return "CAPTCHA 검증 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요.";
      case "RESERVATION_SEAT_ALREADY_HELD":
        return "이미 다른 사용자가 선점한 좌석입니다. 다른 좌석을 선택해 주세요.";
      case "RESERVATION_SEAT_ALREADY_BOOKED":
        return "이미 예약이 확정된 좌석입니다.";
      case "RESERVATION_HOLD_LIMIT_EXCEEDED":
        return "선점 가능한 좌석 수를 초과했습니다. 기존 Hold가 만료되면 다시 시도해 주세요.";
      case "RESERVATION_SEAT_NOT_HOLDABLE":
        return "현재 선점할 수 없는 좌석 상태입니다.";
      case "COMMON_UNAUTHORIZED":
        return "로그인이 필요합니다. 다시 로그인해 주세요.";
      default:
        return getApiErrorMessage(error, "좌석 Hold 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "좌석 Hold 처리 중 오류가 발생했습니다.");
}

export function getReleaseErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "RESERVATION_NOT_OWNED":
        return "본인 예약만 해제할 수 있습니다.";
      case "RESERVATION_NOT_CANCELLABLE":
        return "현재 해제할 수 없는 예약 상태입니다.";
      case "RESERVATION_NOT_FOUND":
        return "해제할 예약을 찾을 수 없습니다.";
      case "COMMON_UNAUTHORIZED":
        return "로그인이 필요합니다. 다시 로그인해 주세요.";
      default:
        return getApiErrorMessage(error, "Hold 해제 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "Hold 해제 처리 중 오류가 발생했습니다.");
}

export function getPaymentErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "QUEUE_CAPACITY_EXCEEDED":
        return "현재 결제 진입 대기 인원이 많습니다. 잠시 후 다시 시도해 주세요.";
      case "QUEUE_TOKEN_INVALID":
      case "QUEUE_TOKEN_EXPIRED":
      case "QUEUE_TOKEN_REUSED":
        return "결제 진입 토큰이 유효하지 않습니다. 다시 시도해 주세요.";
      case "QUEUE_REQUIRED":
      case "QUEUE_NOT_READY":
        return "아직 결제 진입 순서가 아닙니다. 순번이 될 때까지 잠시 기다려 주세요.";
      case "RATE_LIMITED":
        return "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.";
      case "BOT_PATTERN_DETECTED":
        return "비정상 요청 패턴이 감지되어 요청이 차단되었습니다. 잠시 후 다시 시도해 주세요.";
      case "CAPTCHA_REQUIRED":
        return "CAPTCHA 검증이 필요합니다. CAPTCHA를 완료한 뒤 다시 시도해 주세요.";
      case "CAPTCHA_INVALID":
        return "CAPTCHA 검증에 실패했습니다. 다시 시도해 주세요.";
      case "CAPTCHA_VERIFY_FAILED":
        return "CAPTCHA 검증 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요.";
      case "PAYMENT_REFUND_DEADLINE_PASSED":
        return "환불 가능 시간을 지나 취소할 수 없습니다.";
      case "PAYMENT_NOT_FOUND":
        return "결제 요청을 찾을 수 없습니다.";
      case "PAYMENT_NOT_OWNED":
        return "본인 결제 요청만 취소할 수 있습니다.";
      case "PAYMENT_ALREADY_FINALIZED":
        return "이미 종료된 결제라 추가 처리할 수 없습니다.";
      case "PAYMENT_INVALID_STATE":
        return "현재 결제 상태에서는 해당 요청을 처리할 수 없습니다.";
      default:
        return getApiErrorMessage(error, "결제 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "결제 처리 중 오류가 발생했습니다.");
}

export function isQueueReentryRequiredError(error: unknown): boolean {
  if (!(error instanceof ApiError)) {
    return false;
  }
  return (
    error.code === "QUEUE_TOKEN_INVALID" ||
    error.code === "QUEUE_TOKEN_EXPIRED" ||
    error.code === "QUEUE_TOKEN_REUSED"
  );
}
