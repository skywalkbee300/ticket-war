export interface PaymentEntryRequest {
  gameId: number;
  seatId: number;
  amount: number;
  idempotencyKey: string;
  ticketType?: string;
  promotionCode?: string | null;
  deliveryMethod?: string;
}

export interface PaymentBatchEntryItemRequest {
  reservationId?: number;
  seatId: number;
  amount: number;
  idempotencyKey: string;
  ticketType?: string;
  promotionCode?: string | null;
  deliveryMethod?: string;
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

export interface PaymentCheckoutPrepareRequest {
  gameId: number;
  paymentRequestIds: string[];
  paymentMethodType?: string;
  paymentMethodLabel?: string;
}

export interface PaymentCheckoutPrepareResponse {
  checkoutToken: string;
  expiresAt: string;
  provider: string;
  checkoutUrl: string;
  callbackUrl: string;
  paymentRequestCount: number;
  totalAmount: number;
}

export type PaymentCheckoutOutcome = "SUCCESS" | "FAIL" | "CANCEL";

export interface PaymentCheckoutCompleteRequest {
  checkoutToken: string;
  outcome?: PaymentCheckoutOutcome;
  provider?: string;
  providerStatus?: string;
  providerTransactionId?: string;
  reason?: string;
  paymentMethodType?: string;
  paymentMethodLabel?: string;
  receiptNumber?: string;
  supplyAmount?: number;
  vatAmount?: number;
  cashReceiptRequested?: boolean;
  taxInvoiceRequested?: boolean;
}

export interface PaymentCheckoutResultItem {
  paymentRequestId: string;
  seatId: number | null;
  paymentStatus: string | null;
  reservationStatus: string | null;
  seatStatus: string | null;
  reservationStatePending?: boolean;
  applied: boolean;
  ignoredReason: string | null;
}

export interface PaymentCheckoutCompleteResponse {
  gameId: number;
  checkoutResult: PaymentCheckoutOutcome;
  allApplied: boolean;
  appliedCount: number;
  payments: PaymentCheckoutResultItem[];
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

export interface RefundablePaymentItem {
  paymentRequestId: string;
  gameId: number;
  seatId: number;
  refundableUntil: string;
  respondedAt: string | null;
}

export interface RefundablePaymentListResponse {
  payments: RefundablePaymentItem[];
}
