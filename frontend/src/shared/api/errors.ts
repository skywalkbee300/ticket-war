export interface ApiFieldError {
  field: string;
  code: string;
  message: string;
}

export interface ProblemDetailResponse {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  code?: string;
  traceId?: string;
  errors?: ApiFieldError[];
  errorCount?: number;
  [key: string]: unknown;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;
  readonly detail?: string;
  readonly traceId?: string;
  readonly payload?: ProblemDetailResponse | unknown;

  constructor(
    status: number,
    message: string,
    options?: {
      code?: string;
      detail?: string;
      traceId?: string;
      payload?: ProblemDetailResponse | unknown;
    }
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = options?.code;
    this.detail = options?.detail;
    this.traceId = options?.traceId;
    this.payload = options?.payload;
  }
}

const ERROR_CODE_USER_MESSAGES: Record<string, string> = {
  QUEUE_UNAVAILABLE: "대기열에 일시적으로 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.",
  COMMON_UNAUTHORIZED: "세션이 만료되었습니다. 다시 로그인해 주세요.",
  COMMON_FORBIDDEN: "접근 권한이 없습니다. 필요한 관리자 권한을 확인해 주세요.",
  COMMON_NOT_FOUND: "요청한 대상을 찾을 수 없습니다.",
  COMMON_INVALID_REQUEST: "요청 값을 다시 확인해 주세요.",
  GAME_NOT_FOUND: "요청한 경기를 찾을 수 없습니다.",
  SEAT_NOT_FOUND: "요청한 좌석을 찾을 수 없습니다.",
  RESERVATION_NOT_CANCELLABLE: "현재 상태에서는 예약을 해제할 수 없습니다.",
  RESERVATION_NOT_FOUND: "예약 정보를 찾을 수 없습니다.",
  RESERVATION_NOT_OWNED: "본인 예약만 처리할 수 있습니다.",
  RESERVATION_BOOKING_NOT_OPEN: "아직 예매 오픈 전입니다.",
  RESERVATION_BOOKING_CLOSED: "예매 가능 시간이 종료되었습니다.",
  RESERVATION_CANCELLATION_DEADLINE_PASSED: "취소 가능 시간을 지나 처리할 수 없습니다.",
  RESERVATION_PURCHASE_LIMIT_EXCEEDED: "예매 가능 수량을 초과했습니다.",
  RESERVATION_PRICE_CHANGED: "좌석 가격이 변경되었습니다. 좌석을 다시 확인해 주세요.",
  SEAT_ALREADY_HELD: "이미 다른 사용자가 선점한 좌석입니다.",
  SEAT_ALREADY_BOOKED: "이미 예매 완료된 좌석입니다.",
  SEAT_NOT_HOLDABLE: "현재 선택할 수 없는 좌석입니다.",
  HOLD_LIMIT_EXCEEDED: "동시에 선점할 수 있는 좌석 수를 초과했습니다.",
  PAYMENT_NOT_FOUND: "결제 요청을 찾을 수 없습니다.",
  PAYMENT_ALREADY_FINALIZED: "이미 최종 처리된 결제입니다.",
  PAYMENT_INVALID_STATE: "현재 결제 상태에서는 처리할 수 없습니다.",
  PAYMENT_HOLD_EXPIRED: "좌석 선점 시간이 만료되었습니다.",
  PAYMENT_REFUND_DEADLINE_PASSED: "환불 가능 시간을 지나 취소할 수 없습니다.",
  PAYMENT_CHECKOUT_TOKEN_EXPIRED: "결제 세션이 만료되었습니다. 좌석을 다시 선택해 주세요.",
  PAYMENT_CHECKOUT_TOKEN_INVALID: "결제 세션 정보가 올바르지 않습니다.",
  PAYMENT_PROVIDER_NOT_SUPPORTED: "지원하지 않는 결제 제공자입니다.",
  PAYMENT_WEBHOOK_INVALID_SIGNATURE: "결제 웹훅 서명이 올바르지 않습니다.",
  PAYMENT_WEBHOOK_INVALID_TIMESTAMP: "결제 웹훅 시간이 유효하지 않습니다.",
  QUEUE_NOT_READY: "아직 입장 순서가 아닙니다. 잠시 후 다시 시도해 주세요.",
  TRAFFIC_RATE_LIMIT_EXCEEDED: "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.",
  TRAFFIC_QUEUE_TOKEN_REQUIRED: "대기열 입장 토큰이 필요합니다.",
  TRAFFIC_QUEUE_TOKEN_INVALID: "대기열 입장 토큰이 올바르지 않습니다.",
  TRAFFIC_QUEUE_TOKEN_EXPIRED: "대기열 입장 토큰이 만료되었습니다.",
  TRAFFIC_BOT_BLOCKED: "비정상 요청으로 감지되어 차단되었습니다.",
  TRAFFIC_CAPTCHA_REQUIRED: "자동 요청 방지를 위한 인증이 필요합니다.",
  RATE_LIMITED: "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.",
  BOT_PATTERN_DETECTED: "비정상 요청 패턴이 감지되어 요청이 차단되었습니다.",
  CAPTCHA_REQUIRED: "자동 요청 방지를 위한 CAPTCHA 인증이 필요합니다.",
  CAPTCHA_INVALID: "CAPTCHA 인증에 실패했습니다. 다시 시도해 주세요.",
  CAPTCHA_VERIFY_FAILED: "CAPTCHA 검증 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요.",
  QUEUE_REQUIRED: "좌석 선택방 입장 후 다시 시도해 주세요.",
  QUEUE_TOKEN_INVALID: "좌석 선택방 입장 세션이 유효하지 않습니다. 다시 진입해 주세요.",
  QUEUE_TOKEN_EXPIRED: "좌석 선택방 입장 세션이 만료되었습니다. 다시 진입해 주세요.",
  QUEUE_TOKEN_REUSED: "이미 사용된 입장 세션입니다. 다시 진입해 주세요.",
  TICKET_NOT_FOUND: "티켓을 찾을 수 없습니다.",
  TICKET_NOT_OWNED: "본인 티켓만 처리할 수 있습니다.",
  TICKET_QR_INVALID: "유효하지 않은 QR 토큰입니다.",
  TICKET_ALREADY_CHECKED_IN: "이미 검표 완료된 티켓입니다.",
  TICKET_CANCELLED: "취소된 티켓은 검표할 수 없습니다.",
  TICKET_NOT_GIFTABLE: "현재 상태에서는 선물할 수 없는 티켓입니다.",
  TICKET_GIFT_ALREADY_PENDING: "이미 수락 대기 중인 선물 요청이 있습니다.",
  TICKET_GIFT_NOT_PENDING: "처리할 수 있는 선물 요청이 없습니다.",
  TICKET_GIFT_RECIPIENT_ONLY: "선물 받는 사용자만 수락 또는 거절할 수 있습니다.",
  TICKET_GIFT_SENDER_ONLY: "선물 보낸 사용자만 요청을 회수할 수 있습니다.",
  TICKET_GIFT_EXPIRED: "선물 요청이 만료되었습니다.",
  TICKET_GIFT_RECIPIENT_NOT_FOUND: "선물 받을 사용자를 찾을 수 없습니다.",
  TICKET_GIFT_SELF_NOT_ALLOWED: "본인에게는 티켓을 선물할 수 없습니다.",
  GROUP_BOOKING_NOT_FOUND: "단체 관람 신청을 찾을 수 없습니다.",
  GROUP_BOOKING_INVALID_STATE: "현재 상태에서는 단체 관람 신청을 처리할 수 없습니다.",
  GROUP_BOOKING_GAME_NOT_AVAILABLE: "현재 단체 관람 신청/배정을 처리할 수 없는 경기입니다.",
  GROUP_BOOKING_SEAT_COUNT_MISMATCH: "배정 좌석 수가 신청 좌석 수와 일치하지 않습니다.",
  SPECIAL_BOOKING_CHANNEL_NOT_ALLOWED: "지원하지 않는 특수 예매 채널입니다.",
  SPECIAL_BOOKING_SEAT_ALREADY_ASSIGNED: "이미 배정되었거나 점유 중인 좌석입니다.",
  SPECIAL_BOOKING_GAME_NOT_AVAILABLE: "현재 특수/현장 예매를 처리할 수 없는 경기입니다.",
  SPECIAL_BOOKING_NOT_FOUND: "특수 예매를 찾을 수 없습니다.",
  SPECIAL_BOOKING_INVALID_STATE: "현재 상태에서는 특수 예매를 처리할 수 없습니다.",
};

export function toApiError(status: number, payload: unknown): ApiError {
  const isProblemDetail =
    payload !== null &&
    typeof payload === "object" &&
    ("title" in payload || "detail" in payload || "code" in payload);

  if (!isProblemDetail) {
    return new ApiError(status, "요청 처리 중 오류가 발생했습니다.", { payload });
  }

  const problem = payload as ProblemDetailResponse;
  const message = problem.detail ?? problem.title ?? "요청 처리 중 오류가 발생했습니다.";

  return new ApiError(status, message, {
    code: problem.code,
    detail: problem.detail,
    traceId: problem.traceId,
    payload: problem,
  });
}

export function getApiErrorCodeMessage(code?: string): string | null {
  if (!code) {
    return null;
  }
  return ERROR_CODE_USER_MESSAGES[code] ?? null;
}

function getStatusFallbackMessage(status: number): string {
  switch (status) {
    case 400:
      return "요청 값을 다시 확인해 주세요.";
    case 401:
      return "세션이 만료되었습니다. 다시 로그인해 주세요.";
    case 403:
      return "접근 권한이 없습니다.";
    case 404:
      return "요청한 대상을 찾을 수 없습니다.";
    case 409:
      return "이미 존재하는 정보입니다.";
    case 408:
      return "요청 시간이 초과되었습니다.";
    case 500:
      return "서버 내부 오류가 발생했습니다.";
    default:
      return "요청 처리 중 오류가 발생했습니다.";
  }
}

function extractFieldErrors(error: ApiError): ApiFieldError[] {
  const payload = error.payload;
  if (!payload || typeof payload !== "object") {
    return [];
  }

  const problem = payload as ProblemDetailResponse;
  if (!Array.isArray(problem.errors)) {
    return [];
  }

  return problem.errors.filter((item): item is ApiFieldError => {
    return (
      item !== null &&
      typeof item === "object" &&
      typeof item.field === "string" &&
      typeof item.code === "string" &&
      typeof item.message === "string"
    );
  });
}

export function getApiFieldErrors(error: unknown): ApiFieldError[] {
  if (!(error instanceof ApiError)) {
    return [];
  }
  return extractFieldErrors(error);
}

export function getApiErrorMessage(error: unknown, fallback = "요청 처리 중 오류가 발생했습니다."): string {
  if (!(error instanceof ApiError)) {
    return fallback;
  }

  const fieldErrors = extractFieldErrors(error);
  if (fieldErrors.length > 0) {
    return fieldErrors[0].message;
  }

  const codeMessage = getApiErrorCodeMessage(error.code);
  if (codeMessage) {
    return codeMessage;
  }

  if (error.detail && error.detail.trim().length > 0) {
    return error.detail;
  }

  if (error.message && error.message.trim().length > 0) {
    return error.message;
  }

  return getStatusFallbackMessage(error.status);
}
