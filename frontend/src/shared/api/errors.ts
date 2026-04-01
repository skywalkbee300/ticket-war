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

  if (error.detail && error.detail.trim().length > 0) {
    return error.detail;
  }

  if (error.message && error.message.trim().length > 0) {
    return error.message;
  }

  return getStatusFallbackMessage(error.status);
}
