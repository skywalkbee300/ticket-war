import { describe, expect, it } from "vitest";
import { bookingPhase, bookingTimes, inUpcomingFortnight } from "./booking-schedule";
import type { GameSummary } from "./types";

const game: GameSummary = { gameId: 1, homeTeam: "두산", awayTeam: "LG", stadiumName: "잠실", startsAt: "2026-10-21T18:30:00+09:00", status: "SCHEDULED", statusReason: null };
describe("baseball schedule", () => {
  it("opens seven calendar days before the game at 10 and 11 Korea time", () => {
    expect(bookingTimes(game).general).toBe(Date.parse("2026-10-14T11:00:00+09:00"));
    expect(bookingPhase(game, Date.parse("2026-10-14T09:59:59+09:00"))).toBe("UPCOMING");
    expect(bookingPhase(game, Date.parse("2026-10-14T10:00:00+09:00"))).toBe("PRESALE");
    expect(bookingPhase(game, Date.parse("2026-10-14T11:00:00+09:00"))).toBe("OPEN");
  });
  it("excludes past games and dates outside the fourteen-day Korea date window", () => {
    const now = Date.parse("2026-10-14T12:00:00+09:00");
    expect(inUpcomingFortnight(game, now)).toBe(true);
    expect(inUpcomingFortnight({ ...game, startsAt: "2026-10-14T11:00:00+09:00" }, now)).toBe(false);
    expect(inUpcomingFortnight({ ...game, startsAt: "2026-10-28T00:00:00+09:00" }, now)).toBe(false);
    expect(inUpcomingFortnight({ ...game, startsAt: "2026-10-27T23:59:59+09:00" }, now)).toBe(true);
  });
});
