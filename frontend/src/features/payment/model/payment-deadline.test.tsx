import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { clearPaymentDeadline, readPaymentDeadline, storePaymentDeadline, usePaymentRemainingSeconds } from "./payment-deadline";

describe("payment deadline", () => {
  beforeEach(() => { window.sessionStorage.clear(); vi.useFakeTimers(); vi.setSystemTime(new Date("2026-10-14T00:00:00Z")); });
  afterEach(() => vi.useRealTimers());
  it("preserves the original hold deadline across remounts", () => {
    storePaymentDeadline(1, "2026-10-14T00:08:00Z");
    const first = renderHook(() => usePaymentRemainingSeconds(readPaymentDeadline(1)));
    expect(first.result.current).toBe(480);
    act(() => vi.advanceTimersByTime(180000));
    expect(first.result.current).toBe(300);
    first.unmount();
    const refreshed = renderHook(() => usePaymentRemainingSeconds(readPaymentDeadline(1)));
    expect(refreshed.result.current).toBe(300);
    act(() => vi.advanceTimersByTime(301000));
    expect(refreshed.result.current).toBe(0);
  });
  it("clears the old payment session before seat reentry", () => {
    storePaymentDeadline(1, "2026-10-14T00:08:00Z");
    clearPaymentDeadline(1);
    expect(readPaymentDeadline(1)).toBeNull();
    storePaymentDeadline(1, "invalid");
    expect(readPaymentDeadline(1)).toBeNull();
  });
});
