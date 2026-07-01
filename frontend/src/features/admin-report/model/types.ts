export type GameStatus = "SCHEDULED" | "POSTPONED" | "CANCELED";

export type BookingChannel =
  | "ONLINE"
  | "BOX_OFFICE"
  | "SEASON_TICKET"
  | "INVITATION"
  | "ADMIN_HOLD"
  | "GROUP_BOOKING"
  | "RESALE";

export type SeatGrade = "VIP" | "R" | "S" | "A" | "B";

export interface AdminOpsReportSearchParams {
  from?: string;
  to?: string;
  status?: GameStatus | "";
}

export interface AdminOpsReportTotals {
  gameCount: number;
  soldTicketCount: number;
  cancelledTicketCount: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
}

export interface AdminOpsChannelReport {
  channel: BookingChannel;
  soldTicketCount: number;
  cancelledTicketCount: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
}

export interface AdminOpsSeatGradeReport {
  grade: SeatGrade;
  totalSeatCount: number;
  soldSeatCount: number;
  salesRate: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
}

export interface AdminOpsGameReport {
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  stadiumName: string;
  startsAt: string;
  status: GameStatus;
  totalSeatCount: number;
  soldTicketCount: number;
  cancelledTicketCount: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
  channelReports: AdminOpsChannelReport[];
  seatGradeReports: AdminOpsSeatGradeReport[];
}

export interface AdminOpsReportResponse {
  from: string | null;
  to: string | null;
  gameStatus: GameStatus | null;
  totals: AdminOpsReportTotals;
  games: AdminOpsGameReport[];
}
