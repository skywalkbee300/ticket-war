export interface AdminGameItem {
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
  status: "SCHEDULED" | "POSTPONED" | "CANCELED" | string;
  statusReason: string | null;
}

export interface AdminGameListResponse {
  games: AdminGameItem[];
}

export interface AdminGameUpsertRequest {
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
  status?: string;
  statusReason?: string | null;
}

export type AdminGameUpsertResponse = AdminGameItem;

export interface AdminGameCancelRequest {
  reason: string;
}

export interface AdminGamePostponeRequest {
  startsAt: string;
  reason: string;
}

export interface AdminGameOperationResponse {
  game: AdminGameItem;
  operation: string;
  targetPaymentCount: number;
  cancelledPaymentCount: number;
  refundedPaymentCount: number;
  ticketCancelledCount: number;
  skippedPaymentCount: number;
}

export interface AdminSeatItem {
  seatId: number;
  section: string;
  rowLabel: string;
  seatNumber: number;
  grade: string;
  price: number;
  status: string;
}

export interface AdminSeatListResponse {
  gameId: number;
  seats: AdminSeatItem[];
}

export interface AdminSeatUpsertItemRequest {
  seatId?: number;
  section: string;
  rowLabel: string;
  seatNumber: number;
  grade: "VIP" | "R" | "S" | "A" | "B";
  price: number;
}

export interface AdminSeatBatchUpsertRequest {
  seats: AdminSeatUpsertItemRequest[];
}

export interface AdminSeatBatchUpsertResponse {
  gameId: number;
  createdCount: number;
  updatedCount: number;
  seats: AdminSeatItem[];
}

export interface AdminSeatGradePriceUpdateRequest {
  grade: "VIP" | "R" | "S" | "A" | "B";
  price: number;
}

export interface AdminSeatGradePriceUpdateResponse {
  gameId: number;
  grade: string;
  price: number;
  updatedCount: number;
}
