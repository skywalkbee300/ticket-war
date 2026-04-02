import { request } from "@/shared/api/http-client";
import type {
  GameListResponse,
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

export function holdSeatApi(payload: HoldSeatRequest): Promise<HoldSeatResponse> {
  return request<HoldSeatResponse>("/api/v1/reservations/hold", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function releaseHoldApi(reservationId: number): Promise<void> {
  return request<void>(`/api/v1/reservations/${reservationId}/hold`, {
    method: "DELETE",
    auth: true,
  });
}
