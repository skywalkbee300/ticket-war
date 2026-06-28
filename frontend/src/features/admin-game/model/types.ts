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

export interface AdminStadiumSeatTemplateRule {
  ruleId: number | null;
  section: string;
  rowStart: number;
  rowEnd: number;
  seatStart: number;
  seatEnd: number;
  grade: string;
  price: number;
  seatCount: number;
}

export interface AdminStadiumSeatTemplate {
  templateId: number;
  name: string;
  stadiumName: string;
  description: string | null;
  active: boolean;
  totalSeatCount: number;
  rules: AdminStadiumSeatTemplateRule[];
}

export interface AdminStadiumSeatTemplateListResponse {
  templates: AdminStadiumSeatTemplate[];
}

export interface AdminStadiumSeatTemplateRuleRequest {
  section: string;
  rowStart: number;
  rowEnd: number;
  seatStart: number;
  seatEnd: number;
  grade: "VIP" | "R" | "S" | "A" | "B";
  price: number;
}

export interface AdminStadiumSeatTemplateUpsertRequest {
  name: string;
  stadiumName: string;
  description?: string | null;
  active?: boolean;
  rules: AdminStadiumSeatTemplateRuleRequest[];
}

export interface AdminSeatTemplateApplyRequest {
  templateId: number;
}

export interface AdminSeatTemplatePreviewResponse {
  gameId: number;
  templateId: number;
  templateName: string;
  totalSeatCount: number;
  blocked: boolean;
  blockedReason: string | null;
  rules: AdminStadiumSeatTemplateRule[];
}

export interface AdminSeatTemplateGenerateResponse {
  gameId: number;
  templateId: number;
  createdCount: number;
  seats: AdminSeatItem[];
}
