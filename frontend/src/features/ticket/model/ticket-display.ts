import type { TicketSummary } from "./types";

export function ticketMatchLabel(ticket: TicketSummary): string {
  return ticket.homeTeam?.trim() && ticket.awayTeam?.trim()
    ? `${ticket.homeTeam} vs ${ticket.awayTeam}`
    : "경기 정보 확인 필요";
}

export function ticketSeatLabel(ticket: TicketSummary): string {
  return ticket.section?.trim() && ticket.rowLabel?.trim() && Number.isSafeInteger(ticket.seatNumber) && ticket.seatNumber > 0
    ? `${ticket.section} · ${ticket.rowLabel}열 ${ticket.seatNumber}번`
    : "좌석 정보 확인 필요";
}

export function ticketTypeLabel(type?: string): string {
  return ({ ADULT: "성인", YOUTH: "청소년", CHILD: "어린이", SENIOR: "경로", DISABLED: "장애인", MERIT: "국가유공자" } as Record<string, string>)[type ?? "ADULT"] ?? type ?? "성인";
}
