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
  teamCode: string;
  teamName: string;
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
  seasonYear?: number;
  seasonStartsAt?: string;
  seasonEndsAt?: string;
}

export interface MembershipPlanListResponse {
  plans: MembershipPlan[];
}

export interface MembershipSubscription {
  teamCode: string;
  teamName: string;
  seasonYear?: number;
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

export interface SeasonPassTicket {
  ticketNumber: string;
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  stadiumName: string;
  startsAt: string;
  gameStatus: string;
  seatId: number;
  section: string;
  rowLabel: string;
  seatNumber: number;
  ticketStatus: string;
  used: boolean;
  transferable: boolean;
  policyGuide: string;
}

export interface SeasonPassPortalResponse {
  totalTicketCount: number;
  usedTicketCount: number;
  unusedTicketCount: number;
  tickets: SeasonPassTicket[];
}
