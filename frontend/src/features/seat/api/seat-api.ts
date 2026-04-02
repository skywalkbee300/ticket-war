import { request } from "@/shared/api/http-client";
import type { GameListResponse, SeatListResponse } from "@/features/seat/model/types";

export function getGamesApi(): Promise<GameListResponse> {
  return request<GameListResponse>("/api/v1/games");
}

export function getSeatsApi(gameId: number): Promise<SeatListResponse> {
  return request<SeatListResponse>(`/api/v1/games/${gameId}/seats`);
}
