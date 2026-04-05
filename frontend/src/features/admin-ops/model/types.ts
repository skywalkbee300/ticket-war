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
