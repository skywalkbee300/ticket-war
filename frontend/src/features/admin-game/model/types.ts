export interface AdminGameItem {
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
}

export interface AdminGameListResponse {
  games: AdminGameItem[];
}

export interface AdminGameUpsertRequest {
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
}

export type AdminGameUpsertResponse = AdminGameItem;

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
