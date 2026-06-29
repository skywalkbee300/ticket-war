export type BookingAudienceType =
  | "GENERAL"
  | "PRESALE"
  | "EARLY_PRESALE"
  | "SEASON_TICKET_HOLDER"
  | "RESERVED_SEAT_HOLDER"
  | "INVITATION_GUEST"
  | "GROUP_BOOKING_MANAGER";

export type MembershipSubscriptionStatus = "ACTIVE" | "EXPIRED" | "CANCELED";

export interface MembershipPlan {
  id: number;
  code: string;
  name: string;
  description: string | null;
  price: number;
  durationDays: number;
  active: boolean;
  benefits: BookingAudienceType[];
  subscribed: boolean;
  subscriptionEndsAt: string | null;
}

export interface MembershipPlanListResponse {
  plans: MembershipPlan[];
}

export interface MembershipSubscription {
  id: number | null;
  planCode: string;
  planName: string;
  startsAt: string;
  endsAt: string;
  status: MembershipSubscriptionStatus;
  benefits: BookingAudienceType[];
}

export interface MyMembershipListResponse {
  memberships: MembershipSubscription[];
}

export interface MembershipSubscribeRequest {
  planCode: string;
}
