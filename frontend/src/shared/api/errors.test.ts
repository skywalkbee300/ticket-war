import { describe, expect, it } from "vitest";
import {
  ApiError,
  getApiErrorMessage,
  getApiFieldErrors,
  toApiError,
} from "./errors";

describe("api errors", () => {
  it("creates default api error for non-problem payload", () => {
    const error = toApiError(500, "unexpected");

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(500);
    expect(error.message).toBe("요청 처리 중 오류가 발생했습니다.");
  });

  it("maps problem detail payload fields to ApiError", () => {
    const error = toApiError(401, {
      code: "AUTH_001",
      detail: "세션이 만료되었습니다.",
      traceId: "trace-1",
    });

    expect(error.code).toBe("AUTH_001");
    expect(error.detail).toBe("세션이 만료되었습니다.");
    expect(error.traceId).toBe("trace-1");
    expect(error.message).toBe("세션이 만료되었습니다.");
  });

  it("extracts only valid field errors", () => {
    const error = new ApiError(400, "invalid", {
      payload: {
        errors: [
          { field: "email", code: "INVALID_EMAIL", message: "올바른 이메일 형식이 아닙니다." },
          null,
          { field: "password", code: 123, message: "x" },
        ],
      },
    });

    expect(getApiFieldErrors(error)).toEqual([
      { field: "email", code: "INVALID_EMAIL", message: "올바른 이메일 형식이 아닙니다." },
    ]);
  });

  it("prefers field error message over detail and status fallback", () => {
    const error = new ApiError(400, "요청 실패", {
      detail: "상세 메시지",
      payload: {
        errors: [{ field: "email", code: "INVALID", message: "필드 오류 메시지" }],
      },
    });

    expect(getApiErrorMessage(error)).toBe("필드 오류 메시지");
  });

  it("returns status fallback when detail and message are blank", () => {
    const error = new ApiError(404, "   ", { detail: " " });

    expect(getApiErrorMessage(error)).toBe("요청한 대상을 찾을 수 없습니다.");
  });

  it("prefers centralized code message over raw detail", () => {
    const error = new ApiError(403, "raw forbidden", {
      code: "COMMON_FORBIDDEN",
      detail: "서버 원문 권한 오류",
    });

    expect(getApiErrorMessage(error)).toBe("접근 권한이 없습니다. 필요한 관리자 권한을 확인해 주세요.");
  });

  it("returns detail when there is no field error and detail exists", () => {
    const error = new ApiError(400, "요청 실패", { detail: "상세 에러 메시지" });

    expect(getApiErrorMessage(error)).toBe("상세 에러 메시지");
  });

  it("returns message when detail is blank but message exists", () => {
    const error = new ApiError(400, "메시지 에러", { detail: " " });

    expect(getApiErrorMessage(error)).toBe("메시지 에러");
  });

  it("returns caller fallback for unknown error", () => {
    expect(getApiErrorMessage(new Error("boom"), "기본 오류")).toBe("기본 오류");
  });
});
