import { describe, expect, it } from "vitest";
import { ApiError } from "@/shared/api/errors";
import { getRefundErrorMessage } from "./refund-error-message";

describe("getRefundErrorMessage", () => {
  it.each([
    ["PAYMENT_REFUND_DEADLINE_PASSED", "환불 가능 시간을 지나 취소할 수 없습니다."],
    ["PAYMENT_ALREADY_FINALIZED", "이미 종료된 결제라 추가 처리할 수 없습니다."],
    ["PAYMENT_INVALID_STATE", "현재 결제 상태에서는 해당 요청을 처리할 수 없습니다."],
    ["PAYMENT_NOT_FOUND", "결제 요청을 찾을 수 없습니다."],
    ["PAYMENT_NOT_OWNED", "본인 결제 요청만 취소할 수 있습니다."],
    ["COMMON_UNAUTHORIZED", "로그인이 필요합니다. 다시 로그인해 주세요."],
  ])("returns mapped message for code %s", (code, expected) => {
    const error = new ApiError(409, "error", { code });

    expect(getRefundErrorMessage(error)).toBe(expected);
  });

  it("returns fallback for ApiError with unknown code", () => {
    const error = new ApiError(500, "unknown", { code: "UNKNOWN_CODE" });

    expect(getRefundErrorMessage(error)).toBe("unknown");
  });

  it("returns fallback for unknown error", () => {
    expect(getRefundErrorMessage(new Error("boom"))).toBe("환불 처리 중 오류가 발생했습니다.");
  });
});
