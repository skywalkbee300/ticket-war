import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import type {
  AdminPricingPolicy,
  AdminPromotionCode,
  BookingAudienceType,
  BookingChannel,
  DiscountType,
  SeatGrade,
  TicketType,
} from "@/features/admin-pricing/model/types";

export const GRADES: SeatGrade[] = ["VIP", "R", "S", "A", "B"];
export const BOOKING_CHANNELS: BookingChannel[] = [
  "ONLINE",
  "BOX_OFFICE",
  "SEASON_TICKET",
  "INVITATION",
  "ADMIN_HOLD",
  "GROUP_BOOKING",
  "RESALE",
];
export const TICKET_TYPES: TicketType[] = ["ADULT", "YOUTH", "CHILD", "SENIOR", "DISABLED", "MERIT"];
export const DISCOUNT_TYPES: DiscountType[] = ["NONE", "FIXED_AMOUNT", "PERCENT"];
export const AUDIENCE_TYPES: BookingAudienceType[] = [
  "GENERAL",
  "PRESALE",
  "EARLY_PRESALE",
  "SEASON_TICKET_HOLDER",
  "RESERVED_SEAT_HOLDER",
  "INVITATION_GUEST",
  "GROUP_BOOKING_MANAGER",
];

export interface PricingFormState {
  name: string;
  gameId: string;
  section: string;
  grade: "" | SeatGrade;
  bookingChannel: "" | BookingChannel;
  ticketType: TicketType;
  basePriceOverride: string;
  discountType: DiscountType;
  discountValue: string;
  active: boolean;
  priority: string;
}

export interface AccessGrantFormState {
  userId: string;
  gameId: string;
  audienceType: BookingAudienceType;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

export interface PromotionFormState {
  code: string;
  name: string;
  gameId: string;
  bookingChannel: "" | BookingChannel;
  ticketType: "" | TicketType;
  discountType: DiscountType;
  discountValue: string;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

export const EMPTY_PRICING_FORM: PricingFormState = {
  name: "",
  gameId: "",
  section: "",
  grade: "",
  bookingChannel: "",
  ticketType: "ADULT",
  basePriceOverride: "",
  discountType: "NONE",
  discountValue: "0",
  active: true,
  priority: "0",
};

export const EMPTY_GRANT_FORM: AccessGrantFormState = {
  userId: "",
  gameId: "",
  audienceType: "PRESALE",
  startsAt: "",
  endsAt: "",
  active: true,
};

export const EMPTY_PROMOTION_FORM: PromotionFormState = {
  code: "",
  name: "",
  gameId: "",
  bookingChannel: "",
  ticketType: "",
  discountType: "FIXED_AMOUNT",
  discountValue: "0",
  startsAt: "",
  endsAt: "",
  active: true,
};

export function toNullableInteger(value: string): number | null {
  if (!value.trim()) {
    return null;
  }
  const parsed = Number(value);
  if (!Number.isInteger(parsed)) {
    return null;
  }
  return parsed;
}

export function toRequiredInteger(value: string, fallback: number): number {
  const parsed = Number(value);
  if (!Number.isInteger(parsed)) {
    return fallback;
  }
  return parsed;
}

export function toNullableText(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

export function toPayloadDateTime(value: string): string | null {
  if (!value) {
    return null;
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return null;
  }
  return parsed.toISOString();
}

export function formatNumber(value: number | null): string {
  if (value === null) {
    return "-";
  }
  return value.toLocaleString();
}

export function formatDateTime(value: string): string {
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return formatKoreaDateTime(parsed);
}

export function toPricingForm(policy: AdminPricingPolicy): PricingFormState {
  return {
    name: policy.name,
    gameId: policy.gameId === null ? "" : String(policy.gameId),
    section: policy.section ?? "",
    grade: policy.grade ?? "",
    bookingChannel: policy.bookingChannel ?? "",
    ticketType: policy.ticketType,
    basePriceOverride: policy.basePriceOverride === null ? "" : String(policy.basePriceOverride),
    discountType: policy.discountType,
    discountValue: String(policy.discountValue),
    active: policy.active,
    priority: String(policy.priority),
  };
}

export function toPromotionForm(promotion: AdminPromotionCode): PromotionFormState {
  return {
    code: promotion.code,
    name: promotion.name,
    gameId: promotion.gameId === null ? "" : String(promotion.gameId),
    bookingChannel: promotion.bookingChannel ?? "",
    ticketType: promotion.ticketType ?? "",
    discountType: promotion.discountType,
    discountValue: String(promotion.discountValue),
    startsAt: promotion.startsAt ? promotion.startsAt.slice(0, 16) : "",
    endsAt: promotion.endsAt ? promotion.endsAt.slice(0, 16) : "",
    active: promotion.active,
  };
}
