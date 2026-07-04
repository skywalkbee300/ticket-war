import { describe, expect, it } from "vitest";
import { seatColor, toSeatStatusLabel } from "./seat-display";

describe("seat-display", () => {
  it("maps operational seat statuses to user-facing labels", () => {
    expect(toSeatStatusLabel("BLOCKED")).toBe("판매 제외");
    expect(toSeatStatusLabel("RESERVED")).toBe("예약석");
    expect(toSeatStatusLabel("SEASON_LOCKED")).toBe("시즌권석");
    expect(toSeatStatusLabel("INVITATION_LOCKED")).toBe("초대권석");
    expect(toSeatStatusLabel("ADMIN_HELD")).toBe("운영 선점");
    expect(toSeatStatusLabel("GROUP_LOCKED")).toBe("단체 배정");
  });

  it("renders locked operational seats as unavailable colors", () => {
    expect(seatColor("BLOCKED", false)).toContain("bg-slate-200");
    expect(seatColor("RESERVED", false)).toContain("bg-slate-200");
  });
});
