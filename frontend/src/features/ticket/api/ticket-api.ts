import { request } from "@/shared/api/http-client";
import type {
  TicketListResponse,
  TicketSummary,
  TicketVerifyRequest,
  TicketVerifyResponse,
} from "@/features/ticket/model/types";

export function getMyTicketsApi(): Promise<TicketListResponse> {
  return request<TicketListResponse>("/api/v1/tickets", {
    auth: true,
  });
}

export function getMyTicketApi(ticketNumber: string): Promise<TicketSummary> {
  return request<TicketSummary>(`/api/v1/tickets/${encodeURIComponent(ticketNumber)}`, {
    auth: true,
  });
}

export function adminVerifyTicketApi(payload: TicketVerifyRequest): Promise<TicketVerifyResponse> {
  return request<TicketVerifyResponse>("/api/v1/admin/tickets/verify", {
    method: "POST",
    body: payload,
    auth: true,
  });
}
