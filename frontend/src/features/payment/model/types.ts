export interface PaymentEntryRequest {
  gameId: number;
  seatId: number;
  amount: number;
  idempotencyKey: string;
}

export interface PaymentEntryResponse {
  paymentRequestId: string;
  reservationId: number;
  seatId: number;
  paymentStatus: string;
  reservationStatus: string;
  seatStatus: string;
  holdExpiresAt: string | null;
}

export interface PaymentFailRequest {
  reason?: string;
}

export interface PaymentResultResponse {
  paymentRequestId: string;
  paymentStatus: string;
  reservationStatus: string;
  seatStatus: string;
  respondedAt: string | null;
}
