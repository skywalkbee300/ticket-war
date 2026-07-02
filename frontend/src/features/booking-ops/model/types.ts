export type BookingNoticeTargetScreen = "GLOBAL" | "HOME" | "SEAT" | "PAYMENT" | "TICKET";

export interface AdminBookingCalendarItem {
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  stadiumName: string;
  gameStartsAt: string;
  gameStatus: string;
  statusReason: string | null;
  earlyPresaleOpenAt: string;
  presaleOpenAt: string;
  generalOpenAt: string;
  closeAt: string;
  openStatus: "SCHEDULED" | "OPEN" | "CLOSED" | "CANCELED" | "POSTPONED" | string;
}

export interface AdminBookingCalendarResponse {
  games: AdminBookingCalendarItem[];
}

export interface AdminBookingCalendarUpdateRequest {
  startsAt: string;
  reason?: string | null;
}

export interface BookingOpsNotice {
  noticeId: number;
  title: string;
  message: string;
  targetScreen: BookingNoticeTargetScreen | string;
  priority: number;
  startsAt: string;
  endsAt: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface BookingOpsNoticeListResponse {
  notices: BookingOpsNotice[];
}

export type BookingOpsContentType =
  | "SEAT_SECTION_GUIDE"
  | "SEAT_VIEW_IMAGE"
  | "SEAT_TYPE_GUIDE"
  | "NOTIFICATION_TEMPLATE";

export interface BookingOpsContent {
  contentId: number;
  contentType: BookingOpsContentType | string;
  contentKey: string;
  title: string;
  body: string;
  imageUrl: string | null;
  targetScreen: BookingNoticeTargetScreen | string;
  priority: number;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface BookingOpsContentListResponse {
  contents: BookingOpsContent[];
}

export interface AdminBookingOpsContentRequest {
  contentType: BookingOpsContentType;
  contentKey: string;
  title: string;
  body: string;
  imageUrl?: string | null;
  targetScreen: BookingNoticeTargetScreen;
  priority: number;
  active: boolean;
}

export interface AdminBookingOpsNoticeRequest {
  title: string;
  message: string;
  targetScreen: BookingNoticeTargetScreen;
  priority: number;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

export type AdminApprovalRequestType =
  | "PRICING_CHANGE"
  | "SEAT_STATUS_CHANGE"
  | "BOOKING_POLICY_CHANGE"
  | "MEMBERSHIP_POLICY_CHANGE";

export type AdminApprovalStatus = "REQUESTED" | "APPROVED" | "REJECTED" | "APPLIED";

export interface AdminApprovalRequest {
  requestType: AdminApprovalRequestType;
  targetId: string;
  summary: string;
  payload: string;
  reason?: string | null;
}

export interface AdminApprovalDecisionRequest {
  reason?: string | null;
}

export interface AdminApproval {
  approvalId: number;
  requestType: AdminApprovalRequestType | string;
  targetId: string;
  summary: string;
  payload: string;
  status: AdminApprovalStatus | string;
  requestedBy: number | null;
  reviewedBy: number | null;
  reason: string | null;
  createdAt: string;
  reviewedAt: string | null;
  appliedAt: string | null;
}

export interface AdminApprovalListResponse {
  approvals: AdminApproval[];
}

export type AdminCsvJobType = "GAMES" | "SEATS" | "PRICING" | "MEMBERSHIP_TARGETS";

export interface AdminCsvPreviewRequest {
  jobType: AdminCsvJobType;
  fileName: string;
  content: string;
}

export interface AdminCsvRowPreview {
  rowNumber: number;
  values: string[];
  valid: boolean;
  error: string | null;
}

export interface AdminCsvJob {
  jobId: number;
  jobType: AdminCsvJobType | string;
  fileName: string;
  status: "VALIDATED" | "FAILED" | string;
  totalRows: number;
  validRows: number;
  invalidRows: number;
  headers: string[];
  previewRows: AdminCsvRowPreview[];
  failureReport: string | null;
  appliedRows: number;
  applyReport: string | null;
  appliedAt: string | null;
  createdAt: string;
}

export interface AdminCsvJobListResponse {
  jobs: AdminCsvJob[];
}
