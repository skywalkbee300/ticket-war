export type TicketStatus = "ISSUED" | "CHECKED_IN" | "CANCELLED" | string;
export type TicketGiftStatus =
  | "NONE"
  | "PENDING"
  | "ACCEPTED"
  | "DECLINED"
  | "REVOKED"
  | "EXPIRED"
  | string;

export interface TicketSummary {
  ticketNumber: string;
  paymentRequestId: string;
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
  bookingChannel?: string;
  bookingChannelLabel?: string;
  bookingChannelGuide?: string;
  paymentDisplayText?: string;
  ticketType?: string;
  priceSnapshot?: number | null;
  basePriceSnapshot?: number | null;
  discountAmountSnapshot?: number | null;
  promotionCode?: string | null;
  promotionDiscountAmount?: number | null;
  deliveryMethod: "MOBILE_QR" | "PAPER_PICKUP" | "BOX_OFFICE_PAPER" | string;
  deliveryMethodLabel: string;
  deliveryMethodGuide: string;
  status: TicketStatus;
  issuedAt: string;
  checkedInAt: string | null;
  gifted: boolean;
  giftedFromUserId: number | null;
  giftedToUserId: number | null;
  giftStatus: TicketGiftStatus;
  giftRequestedAt: string | null;
  giftRespondedAt: string | null;
  giftExpiresAt: string | null;
  giftedAt: string | null;
  giftMessage: string | null;
  canAcceptGift: boolean;
  canDeclineGift: boolean;
  canRevokeGift: boolean;
  qrToken: string | null;
}

export interface TicketListResponse {
  tickets: TicketSummary[];
}

export interface TicketVerifyRequest {
  qrToken: string;
  gate?: string;
}

export interface TicketVerifyResponse {
  ticketNumber: string;
  verified: boolean;
  status: TicketStatus;
  gameId: number;
  seatId: number;
  gate: string | null;
  checkedInAt: string | null;
}

export interface TicketGiftRequest {
  recipientEmail: string;
  message?: string;
}
