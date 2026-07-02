export type BookingStatus =
  | "HOLDING"
  | "PAYMENT_PENDING"
  | "CONFIRMED"
  | "CANCELED"
  | "REFUNDED"
  | "EXPIRED"
  | string;

export interface BookingHistoryTimelineItem {
  type: string;
  label: string;
  occurredAt: string;
}

export interface BookingHistoryItem {
  reservationId: number;
  bookingStatus: BookingStatus;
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
  seatGrade: string;
  price: number;
  bookingChannel?: string;
  bookingChannelLabel?: string;
  bookingChannelGuide?: string;
  paymentDisplayText?: string;
  reservationStatus: string;
  holdExpiresAt: string | null;
  reservedAt: string | null;
  paymentRequestId: string | null;
  paymentStatus: string | null;
  paymentAmount: number | null;
  paymentRequestedAt: string | null;
  paymentRespondedAt: string | null;
  paymentProviderCode: string | null;
  providerTransactionId: string | null;
  paymentMethodType: string | null;
  paymentMethodLabel: string | null;
  receiptNumber: string | null;
  supplyAmount: number | null;
  vatAmount: number | null;
  cashReceiptRequested: boolean | null;
  taxInvoiceRequested: boolean | null;
  ticketNumber: string | null;
  ticketStatus: string | null;
  ticketIssuedAt: string | null;
  ticketCheckedInAt: string | null;
  refundable: boolean;
  refundableUntil: string | null;
  actionMessage: string;
  timeline: BookingHistoryTimelineItem[];
}

export interface BookingHistoryListResponse {
  bookings: BookingHistoryItem[];
}
