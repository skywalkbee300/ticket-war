export type SeatGrade = "VIP" | "R" | "S" | "A" | "B";

export type BookingChannel =
  | "ONLINE"
  | "BOX_OFFICE"
  | "SEASON_TICKET"
  | "INVITATION"
  | "ADMIN_HOLD"
  | "GROUP_BOOKING"
  | "RESALE";

export type TicketType = "ADULT" | "YOUTH" | "CHILD" | "SENIOR" | "DISABLED" | "MERIT";

export type DiscountType = "NONE" | "FIXED_AMOUNT" | "PERCENT";

export type BookingAudienceType =
  | "GENERAL"
  | "PRESALE"
  | "EARLY_PRESALE"
  | "SEASON_TICKET_HOLDER"
  | "RESERVED_SEAT_HOLDER"
  | "INVITATION_GUEST"
  | "GROUP_BOOKING_MANAGER";

export interface AdminPricingPolicy {
  id: number;
  name: string;
  gameId: number | null;
  section: string | null;
  grade: SeatGrade | null;
  bookingChannel: BookingChannel | null;
  ticketType: TicketType;
  basePriceOverride: number | null;
  discountType: DiscountType;
  discountValue: number;
  active: boolean;
  priority: number;
}

export interface AdminPricingPolicyListResponse {
  policies: AdminPricingPolicy[];
}

export interface AdminPricingPolicyRequest {
  name: string;
  gameId: number | null;
  section: string | null;
  grade: SeatGrade | null;
  bookingChannel: BookingChannel | null;
  ticketType: TicketType;
  basePriceOverride: number | null;
  discountType: DiscountType;
  discountValue: number;
  active: boolean;
  priority: number;
}

export interface AdminBookingAccessGrant {
  id: number;
  userId: number;
  gameId: number | null;
  audienceType: BookingAudienceType;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

export interface AdminBookingAccessGrantListResponse {
  grants: AdminBookingAccessGrant[];
}

export interface AdminBookingAccessGrantRequest {
  userId: number;
  gameId: number | null;
  audienceType: BookingAudienceType;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

export interface AdminPromotionCode {
  id: number;
  code: string;
  name: string;
  gameId: number | null;
  bookingChannel: BookingChannel | null;
  ticketType: TicketType | null;
  discountType: DiscountType;
  discountValue: number;
  startsAt: string | null;
  endsAt: string | null;
  active: boolean;
}

export interface AdminPromotionCodeListResponse {
  promotions: AdminPromotionCode[];
}

export interface AdminPromotionCodeRequest {
  code: string;
  name: string;
  gameId: number | null;
  bookingChannel: BookingChannel | null;
  ticketType: TicketType | null;
  discountType: DiscountType;
  discountValue: number;
  startsAt: string | null;
  endsAt: string | null;
  active: boolean;
}
