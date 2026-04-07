import { request } from "@/shared/api/http-client";
import type {
  AdminGameListResponse,
  AdminGameUpsertRequest,
  AdminGameUpsertResponse,
  AdminSeatBatchUpsertRequest,
  AdminSeatBatchUpsertResponse,
  AdminSeatGradePriceUpdateRequest,
  AdminSeatGradePriceUpdateResponse,
  AdminSeatListResponse,
} from "@/features/admin-game/model/types";

export function getAdminGamesApi(): Promise<AdminGameListResponse> {
  return request<AdminGameListResponse>("/api/v1/admin/games", { auth: true });
}

export function createAdminGameApi(
  payload: AdminGameUpsertRequest
): Promise<AdminGameUpsertResponse> {
  return request<AdminGameUpsertResponse>("/api/v1/admin/games", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function updateAdminGameApi(
  gameId: number,
  payload: AdminGameUpsertRequest
): Promise<AdminGameUpsertResponse> {
  return request<AdminGameUpsertResponse>(`/api/v1/admin/games/${gameId}`, {
    method: "PUT",
    body: payload,
    auth: true,
  });
}

export function getAdminGameSeatsApi(gameId: number): Promise<AdminSeatListResponse> {
  return request<AdminSeatListResponse>(`/api/v1/admin/games/${gameId}/seats`, {
    auth: true,
  });
}

export function upsertAdminGameSeatsApi(
  gameId: number,
  payload: AdminSeatBatchUpsertRequest
): Promise<AdminSeatBatchUpsertResponse> {
  return request<AdminSeatBatchUpsertResponse>(`/api/v1/admin/games/${gameId}/seats`, {
    method: "PUT",
    body: payload,
    auth: true,
  });
}

export function updateAdminGameSeatPriceApi(
  gameId: number,
  payload: AdminSeatGradePriceUpdateRequest
): Promise<AdminSeatGradePriceUpdateResponse> {
  return request<AdminSeatGradePriceUpdateResponse>(
    `/api/v1/admin/games/${gameId}/seat-prices`,
    {
      method: "PUT",
      body: payload,
      auth: true,
    }
  );
}
