import { describe, expect, it } from "vitest";
import { ApiError } from "@/shared/api/errors";
import { getRefundErrorMessage } from "./refund-error-message";

describe("getRefundErrorMessage", () => {
  it("returns mapped message for deadline passed code", () => {
    const error = new ApiError(409, "deadline", { code: "PAYMENT_REFUND_DEADLINE_PASSED" });

    expect(getRefundErrorMessage(error)).toBe("환불 가능 시간을 지나 취소할 수 없습니다.");
  });

  it("returns fallback for unknown error", () => {
    expect(getRefundErrorMessage(new Error("boom"))).toBe("환불 처리 중 오류가 발생했습니다.");
  });
});
