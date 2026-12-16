import { request } from "@/shared/api/http-client";
import type {
  GameListResponse,
  HoldSeatBatchRequest,
  HoldSeatBatchResponse,
  HoldSeatRequest,
  HoldSeatResponse,
  SeatListResponse,
} from "@/features/seat/model/types";

export function getGamesApi(): Promise<GameListResponse> {
  return request<GameListResponse>("/api/v1/games");
}

export function getSeatsApi(gameId: number): Promise<SeatListResponse> {
  return request<SeatListResponse>(`/api/v1/games/${gameId}/seats`, {
    auth: true,
  });
}

interface HoldSeatOptions {
  queueToken?: string;
}

export function holdSeatApi(
  payload: HoldSeatRequest,
  options: HoldSeatOptions = {}
): Promise<HoldSeatResponse> {
  const headers = options.queueToken ? { "X-Queue-Token": options.queueToken } : undefined;

  return request<HoldSeatResponse>("/api/v1/reservations/hold", {
    method: "POST",
    body: payload,
    ...(headers ? { headers } : {}),
    auth: true,
  });
}

export function holdSeatBatchApi(
  payload: HoldSeatBatchRequest,
  options: HoldSeatOptions = {}
): Promise<HoldSeatBatchResponse> {
  const headers = options.queueToken ? { "X-Queue-Token": options.queueToken } : undefined;

  return request<HoldSeatBatchResponse>("/api/v1/reservations/hold/batch", {
    method: "POST",
    body: payload,
    ...(headers ? { headers } : {}),
    auth: true,
  });
}

export function releaseHoldApi(reservationId: number): Promise<void> {
  return request<void>(`/api/v1/reservations/${reservationId}/hold`, {
    method: "DELETE",
    auth: true,
  });
}

export function getOwnedHoldApi(reservationId: number): Promise<HoldSeatResponse> {
  return request<HoldSeatResponse>(`/api/v1/reservations/${reservationId}/hold`, { auth: true });
}
