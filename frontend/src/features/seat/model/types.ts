export interface GameSummary {
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
  status: "SCHEDULED" | "POSTPONED" | "CANCELED" | string;
  statusReason: string | null;
  generalOpenAt?: string;
  presaleOpenAt?: string;
  bookingCloseAt?: string;
}

export interface GameListResponse {
  games: GameSummary[];
}

export interface SeatItem {
  seatId: number;
  section: string;
  rowLabel: string;
  seatNumber: number;
  grade: string;
  price: number;
  basePrice?: number | null;
  discountAmount?: number | null;
  ticketType?: string | null;
  pricingPolicyName?: string | null;
  promotionCode?: string | null;
  promotionDiscountAmount?: number | null;
  deliveryMethod?: TicketDeliveryMethod | string | null;
  deliveryMethodLabel?: string | null;
  deliveryMethodGuide?: string | null;
  status: string;
  heldByMe: boolean;
  holdReservationId: number | null;
  holdExpiresAt: string | null;
}

export interface SeatListResponse {
  gameId: number;
  cancellationDeadlineMinutesBeforeGame?: number | null;
  gameStatus?: "SCHEDULED" | "POSTPONED" | "CANCELED" | string;
  gameStatusReason?: string | null;
  seats: SeatItem[];
}

export interface HoldSeatRequest {
  gameId: number;
  seatId: number;
  ticketType?: TicketType;
  promotionCode?: string | null;
  deliveryMethod?: TicketDeliveryMethod;
}

export interface HoldSeatBatchRequest {
  gameId: number;
  seatIds: number[];
  ticketType?: TicketType;
  promotionCode?: string | null;
  deliveryMethod?: TicketDeliveryMethod;
}

export interface HoldSeatResponse {
  reservationId: number;
  gameId: number;
  seatId: number;
  seatStatus: string;
  holdExpiresAt: string;
  price?: number | null;
  basePrice?: number | null;
  discountAmount?: number | null;
  ticketType?: string | null;
  pricingPolicyName?: string | null;
  promotionCode?: string | null;
  promotionDiscountAmount?: number | null;
  deliveryMethod?: TicketDeliveryMethod | string | null;
  deliveryMethodLabel?: string | null;
  deliveryMethodGuide?: string | null;
}

export interface HoldSeatBatchResponse {
  gameId: number;
  holds: HoldSeatResponse[];
}

export interface ReleaseHoldResponse {
  success: true;
}

export type SeatEventType =
  | "SEAT_HELD"
  | "SEAT_RELEASED"
  | "SEAT_HOLD_EXPIRED"
  | "RESERVATION_CONFIRMED"
  | "PAYMENT_FAILED";

export interface SeatStatusEvent {
  eventType: SeatEventType;
  eventId: string;
  gameId: number;
  seatId: number;
  seatStatus: string;
  reservationStatus: string | null;
  paymentStatus: string | null;
  actorUserId: number | null;
  holdExpiresAt: string | null;
  occurredAt: string;
}

export type TicketType = "ADULT" | "YOUTH" | "CHILD" | "SENIOR" | "DISABLED" | "MERIT";

export type TicketDeliveryMethod = "MOBILE_QR" | "PAPER_PICKUP" | "BOX_OFFICE_PAPER";
