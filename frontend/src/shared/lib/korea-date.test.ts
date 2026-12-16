import { describe, expect, it } from "vitest";
import { formatKoreaDateTime } from "./korea-date";

describe("formatKoreaDateTime", () => {
  it("renders Korea calendar dates and Korean text across a UTC midnight boundary", () => {
    const text = formatKoreaDateTime("2026-10-15T15:30:00Z", { month: "long", day: "numeric", weekday: "short", hour: "numeric", minute: "2-digit" });
    expect(text).toContain("10월");
    expect(text).toContain("16일");
    expect(text).toContain("금");
    expect(text).not.toContain("October");
  });
  it("uses a safe fallback for missing or invalid values", () => {
    expect(formatKoreaDateTime(null)).toBe("-");
    expect(formatKoreaDateTime("invalid")).toBe("-");
  });
});
