export type SupportInquiryType = "PAYMENT" | "REFUND" | "TICKET" | "GAME_CHANGE" | "ACCOUNT" | "OTHER";

export type SupportInquiryStatus = "RECEIVED" | "IN_PROGRESS" | "ANSWERED" | "CLOSED";

export interface SupportInquiryItem {
  inquiryId: number;
  userId: number;
  type: SupportInquiryType;
  status: SupportInquiryStatus;
  subject: string;
  body: string;
  bookingReference: string | null;
  ticketNumber: string | null;
  adminResponse: string | null;
  answeredBy: number | null;
  answeredAt: string | null;
  closedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface SupportInquiryListResponse {
  inquiries: SupportInquiryItem[];
}

export interface SupportInquiryCreateRequest {
  type: SupportInquiryType;
  subject: string;
  body: string;
  bookingReference?: string | null;
  ticketNumber?: string | null;
}

export interface SupportInquiryAnswerRequest {
  response: string;
}

export interface SupportInquiryStatusUpdateRequest {
  status: SupportInquiryStatus;
  reason?: string | null;
}

export interface AdminSupportInquirySearchParams {
  status?: SupportInquiryStatus | "";
  type?: SupportInquiryType | "";
  keyword?: string;
  size?: number;
}