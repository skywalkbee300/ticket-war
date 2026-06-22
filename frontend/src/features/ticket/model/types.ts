export type TicketStatus = "ISSUED" | "CHECKED_IN" | "CANCELLED" | string;

export interface TicketSummary {
  ticketNumber: string;
  paymentRequestId: string;
  gameId: number;
  stadiumName: string;
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  gameStatus: "SCHEDULED" | "POSTPONED" | "CANCELED" | string;
  gameStatusReason: string | null;
  seatId: number;
  section: string;
  rowLabel: string;
  seatNumber: number;
  status: TicketStatus;
  issuedAt: string;
  checkedInAt: string | null;
  qrToken: string | null;
}

export interface TicketListResponse {
  tickets: TicketSummary[];
}

export interface TicketVerifyRequest {
  qrToken: string;
  gate?: string;
}

export interface TicketVerifyResponse {
  ticketNumber: string;
  verified: boolean;
  status: TicketStatus;
  gameId: number;
  seatId: number;
  gate: string | null;
  checkedInAt: string | null;
}
