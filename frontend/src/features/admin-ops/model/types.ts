import type { PaymentBatchResultResponse, PaymentResultResponse } from "@/features/payment/model/types";

export interface AdminForceReleaseRequest {
  reason: string;
}

export interface AdminForceReleaseResponse {
  adminId: number;
  reservationId: number;
  gameId: number;
  seatId: number;
  reservationStatus: string;
  seatStatus: string;
  reason: string;
  executedAt: string;
}

export interface AdminPaymentCancelRequest {
  reason: string;
}

export interface AdminPaymentBatchCancelRequest {
  paymentRequestIds: string[];
  reason: string;
}

export type AdminPaymentCancelResponse = PaymentResultResponse;
export type AdminPaymentBatchCancelResponse = PaymentBatchResultResponse;

export interface AdminAuditLogItem {
  id: number;
  actor: string;
  action: string;
  target: string;
  channel: string | null;
  scopeType: string | null;
  scopeId: string | null;
  reason: string | null;
  traceId: string | null;
  createdAt: string;
}

export interface AdminAuditLogListResponse {
  logs: AdminAuditLogItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminAuditLogSearchParams {
  from?: string;
  to?: string;
  action?: string;
  keyword?: string;
  page?: number;
  size?: number;
}
