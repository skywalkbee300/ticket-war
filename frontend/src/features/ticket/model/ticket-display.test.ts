import { describe, expect, it } from "vitest";
import type { TicketSummary } from "./types";
import { ticketMatchLabel, ticketSeatLabel, ticketTypeLabel } from "./ticket-display";

describe("ticket display", () => {
  it("does not present incomplete snapshots as an empty matchup or seat", () => {
    const ticket = { homeTeam: "", awayTeam: "", section: "", rowLabel: "", seatNumber: 0 } as TicketSummary;
    expect(ticketMatchLabel(ticket)).toBe("경기 정보 확인 필요");
    expect(ticketSeatLabel(ticket)).toBe("좌석 정보 확인 필요");
  });
  it("formats game, seat and ticket type for spectators", () => {
    const ticket = { homeTeam: "LG 트윈스", awayTeam: "두산 베어스", section: "101구역", rowLabel: "A", seatNumber: 12 } as TicketSummary;
    expect(ticketMatchLabel(ticket)).toBe("LG 트윈스 vs 두산 베어스");
    expect(ticketSeatLabel(ticket)).toBe("101구역 · A열 12번");
    expect(ticketTypeLabel("ADULT")).toBe("성인");
  });
});
