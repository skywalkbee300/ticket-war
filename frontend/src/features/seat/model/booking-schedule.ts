import type { GameSummary } from "./types";

export function koreaDate(value: number): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Seoul", year: "numeric", month: "2-digit", day: "2-digit" }).format(new Date(value));
}

export function inUpcomingFortnight(game: GameSummary, now: number): boolean {
  const start = Date.parse(game.startsAt);
  const cutoff = Date.parse(`${koreaDate(now)}T00:00:00+09:00`) + 14 * 86400000;
  return Number.isFinite(start) && start > now && start < cutoff;
}

export function bookingTimes(game: GameSummary) {
  const start = Date.parse(game.startsAt);
  const fallback = Date.parse(`${koreaDate(start - 7 * 86400000)}T11:00:00+09:00`);
  return { general: game.generalOpenAt ? Date.parse(game.generalOpenAt) : fallback,
    presale: game.presaleOpenAt ? Date.parse(game.presaleOpenAt) : fallback - 3600000,
    close: game.bookingCloseAt ? Date.parse(game.bookingCloseAt) : start };
}

export function bookingPhase(game: GameSummary, now: number): "UPCOMING" | "PRESALE" | "OPEN" | "CLOSED" {
  const times = bookingTimes(game);
  if (now >= times.close) return "CLOSED";
  if (now < times.presale) return "UPCOMING";
  return now < times.general ? "PRESALE" : "OPEN";
}
