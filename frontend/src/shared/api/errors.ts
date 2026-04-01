export interface ProblemDetailResponse {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  code?: string;
  traceId?: string;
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
