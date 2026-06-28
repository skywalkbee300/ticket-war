import { request } from "@/shared/api/http-client";
import type {
  AdminGameCancelRequest,
  AdminGameListResponse,
  AdminGameOperationResponse,
  AdminGamePostponeRequest,
  AdminGameUpsertRequest,
  AdminGameUpsertResponse,
  AdminSeatBatchUpsertRequest,
  AdminSeatBatchUpsertResponse,
  AdminSeatGradePriceUpdateRequest,
  AdminSeatGradePriceUpdateResponse,
  AdminSeatListResponse,
  AdminSeatTemplateApplyRequest,
  AdminSeatTemplateGenerateResponse,
  AdminSeatTemplatePreviewResponse,
  AdminStadiumSeatTemplate,
  AdminStadiumSeatTemplateListResponse,
  AdminStadiumSeatTemplateUpsertRequest,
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

export function cancelAdminGameApi(
  gameId: number,
  payload: AdminGameCancelRequest
): Promise<AdminGameOperationResponse> {
  return request<AdminGameOperationResponse>(`/api/v1/admin/games/${gameId}/cancel`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function postponeAdminGameApi(
  gameId: number,
  payload: AdminGamePostponeRequest
): Promise<AdminGameOperationResponse> {
  return request<AdminGameOperationResponse>(`/api/v1/admin/games/${gameId}/postpone`, {
    method: "POST",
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

export function getAdminStadiumSeatTemplatesApi(): Promise<AdminStadiumSeatTemplateListResponse> {
  return request<AdminStadiumSeatTemplateListResponse>("/api/v1/admin/stadium-seat-templates", {
    auth: true,
  });
}

export function createAdminStadiumSeatTemplateApi(
  payload: AdminStadiumSeatTemplateUpsertRequest
): Promise<AdminStadiumSeatTemplate> {
  return request<AdminStadiumSeatTemplate>("/api/v1/admin/stadium-seat-templates", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function updateAdminStadiumSeatTemplateApi(
  templateId: number,
  payload: AdminStadiumSeatTemplateUpsertRequest
): Promise<AdminStadiumSeatTemplate> {
  return request<AdminStadiumSeatTemplate>(
    `/api/v1/admin/stadium-seat-templates/${templateId}`,
    {
      method: "PUT",
      body: payload,
      auth: true,
    }
  );
}

export function previewAdminSeatTemplateApi(
  gameId: number,
  payload: AdminSeatTemplateApplyRequest
): Promise<AdminSeatTemplatePreviewResponse> {
  return request<AdminSeatTemplatePreviewResponse>(
    `/api/v1/admin/games/${gameId}/seat-template/preview`,
    {
      method: "POST",
      body: payload,
      auth: true,
    }
  );
}

export function generateAdminSeatTemplateApi(
  gameId: number,
  payload: AdminSeatTemplateApplyRequest
): Promise<AdminSeatTemplateGenerateResponse> {
  return request<AdminSeatTemplateGenerateResponse>(
    `/api/v1/admin/games/${gameId}/seat-template/generate`,
    {
      method: "POST",
      body: payload,
      auth: true,
    }
  );
}
