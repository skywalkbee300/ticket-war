export interface PaymentEntryRequest {
  gameId: number;
  seatId: number;
  amount: number;
  idempotencyKey: string;
}

export interface PaymentBatchEntryItemRequest {
  seatId: number;
  amount: number;
  idempotencyKey: string;
}

export interface PaymentBatchEntryRequest {
  gameId: number;
  items: PaymentBatchEntryItemRequest[];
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

export interface PaymentBatchEntryResponse {
  payments: PaymentEntryResponse[];
}

export interface PaymentFailRequest {
  reason?: string;
}

export interface PaymentBatchActionRequest {
  paymentRequestIds: string[];
  reason?: string;
}

export interface PaymentResultResponse {
  paymentRequestId: string;
  paymentStatus: string;
  reservationStatus: string;
  seatStatus: string;
  respondedAt: string | null;
}

export interface PaymentBatchResultResponse {
  payments: PaymentResultResponse[];
}
