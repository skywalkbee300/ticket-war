import { describe, expect, it } from "vitest";
import { ApiError } from "@/shared/api";
import {
  getHoldErrorMessage,
  getPaymentErrorMessage,
  getReleaseErrorMessage,
  isQueueReentryRequiredError,
} from "./seat-page-errors";

describe("seat page errors", () => {
  it("maps hold errors to user friendly messages", () => {
    expect(
      getHoldErrorMessage(new ApiError(409, "conflict", { code: "RESERVATION_SEAT_ALREADY_HELD" }))
    ).toBe("이미 다른 사용자가 선점한 좌석입니다. 다른 좌석을 선택해 주세요.");
  });

  it("maps release errors to user friendly messages", () => {
    expect(
      getReleaseErrorMessage(new ApiError(403, "forbidden", { code: "RESERVATION_NOT_OWNED" }))
    ).toBe("본인 예약만 해제할 수 있습니다.");
  });

  it("maps payment errors to user friendly messages", () => {
    expect(
      getPaymentErrorMessage(
        new ApiError(409, "deadline", { code: "PAYMENT_REFUND_DEADLINE_PASSED" })
      )
    ).toBe("환불 가능 시간을 지나 취소할 수 없습니다.");
  });

  it("detects queue reentry errors", () => {
    expect(
      isQueueReentryRequiredError(new ApiError(401, "expired", { code: "QUEUE_TOKEN_EXPIRED" }))
    ).toBe(true);
    expect(isQueueReentryRequiredError(new Error("boom"))).toBe(false);
  });
});
