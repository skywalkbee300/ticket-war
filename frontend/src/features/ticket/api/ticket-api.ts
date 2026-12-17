import { request } from "@/shared/api/http-client";
import type {
  AdminTicketCheckInStatsResponse,
  TicketListResponse,
  TicketGiftRequest,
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

export function getAdminTicketCheckInStatsApi(params: {
  from?: string;
  to?: string;
} = {}): Promise<AdminTicketCheckInStatsResponse> {
  const query = new URLSearchParams();
  if (params.from) query.set("from", params.from);
  if (params.to) query.set("to", params.to);
  const queryString = query.toString();
  return request<AdminTicketCheckInStatsResponse>(
    `/api/v1/admin/tickets/check-in/stats${queryString ? `?${queryString}` : ""}`,
    {
      auth: true,
    }
  );
}

export function giftTicketApi(
  ticketNumber: string,
  payload: TicketGiftRequest
): Promise<TicketSummary> {
  return request<TicketSummary>(`/api/v1/tickets/${encodeURIComponent(ticketNumber)}/gift`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function acceptTicketGiftApi(ticketNumber: string): Promise<TicketSummary> {
  return request<TicketSummary>(
    `/api/v1/tickets/${encodeURIComponent(ticketNumber)}/gift/accept`,
    {
      method: "POST",
      auth: true,
    }
  );
}

export function declineTicketGiftApi(ticketNumber: string): Promise<TicketSummary> {
  return request<TicketSummary>(
    `/api/v1/tickets/${encodeURIComponent(ticketNumber)}/gift/decline`,
    {
      method: "POST",
      auth: true,
    }
  );
}

export function revokeTicketGiftApi(ticketNumber: string): Promise<TicketSummary> {
  return request<TicketSummary>(
    `/api/v1/tickets/${encodeURIComponent(ticketNumber)}/gift/revoke`,
    {
      method: "POST",
      auth: true,
    }
  );
}

export function returnTicketGiftApi(ticketNumber: string): Promise<void> {
  return request<void>(`/api/v1/tickets/${encodeURIComponent(ticketNumber)}/gift/return`, {
    method: "POST",
    auth: true,
  });
}
