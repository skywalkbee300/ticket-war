export type GroupBookingStatus =
  | "REQUESTED"
  | "ASSIGNED"
  | "CONFIRMED"
  | "REJECTED"
  | "CANCELED"
  | "EXPIRED"
  | string;

export type BookingChannel =
  | "ONLINE"
  | "BOX_OFFICE"
  | "SEASON_TICKET"
  | "INVITATION"
  | "ADMIN_HOLD"
  | "GROUP_BOOKING"
  | "RESALE"
  | string;

export interface GroupBookingRequestPayload {
  gameId: number;
  requestedSeatCount: number;
  preferredSection?: string | null;
  preferredGrade?: string | null;
  budgetPerSeat?: number | null;
  contactName: string;
  contactPhone: string;
  memo?: string | null;
}

export interface GroupBookingRequestItem {
  requestId: number;
  userId: number;
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  startsAt: string;
  stadiumName: string;
  requestedSeatCount: number;
  preferredSection: string | null;
  preferredGrade: string | null;
  budgetPerSeat: number | null;
  contactName: string;
  contactPhone: string;
  memo: string | null;
  status: GroupBookingStatus;
  assignedReservationIds: number[];
  assignedAt: string | null;
  assignedByAdminId: number | null;
  expiresAt: string | null;
  rejectedAt: string | null;
  rejectionReason: string | null;
  canceledAt: string | null;
  cancelReason: string | null;
  createdAt: string | null;
}

export interface GroupBookingListResponse {
  requests: GroupBookingRequestItem[];
}

export interface AdminGroupBookingSeatCandidate {
  seatId: number;
  section: string;
  rowLabel: string;
  seatNumber: number;
  grade: string;
  price: number;
}

export interface AdminGroupBookingRecommendationOption {
  optionId: string;
  summary: string;
  split: boolean;
  totalPrice: number;
  seats: AdminGroupBookingSeatCandidate[];
}

export interface AdminGroupBookingRecommendationResponse {
  requestId: number;
  requestedSeatCount: number;
  options: AdminGroupBookingRecommendationOption[];
}

export interface AdminGroupBookingAssignPayload {
  seatIds: number[];
  price?: number | null;
  reason: string;
}

export interface AdminGroupBookingBlockPayload {
  seatIds: number[];
  price?: number | null;
  expiresInMinutes?: number | null;
  reason: string;
}

export interface AdminGroupBookingBlockExtendPayload {
  expiresInMinutes?: number | null;
  reason: string;
}

export interface AdminGroupBookingActionReasonPayload {
  reason: string;
}

export interface AdminGroupBookingRejectPayload {
  reason: string;
}

export interface AdminSpecialBookingCreatePayload {
  gameId: number;
  seatId: number;
  userId: number;
  channel: BookingChannel;
  price?: number | null;
  reason: string;
}

export interface AdminSpecialBookingCancelPayload {
  reason: string;
}

export interface AdminSpecialBookingItem {
  reservationId: number;
  reservationStatus: string;
  paymentId: number | null;
  paymentRequestId: string | null;
  paymentStatus: string | null;
  ticketNumber: string | null;
  ticketStatus: string | null;
  gameId: number;
  seatId: number;
  userId: number;
  channel: BookingChannel;
  audienceType: string;
  priceSnapshot: number;
  amount: number | null;
  seatStatus: string;
  holdExpiresAt: string | null;
  confirmedAt: string | null;
  cancelledAt: string | null;
}

export interface AdminSpecialBookingListResponse {
  bookings: AdminSpecialBookingItem[];
}
