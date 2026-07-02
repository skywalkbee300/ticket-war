import { request } from "@/shared/api/http-client";
import type {
  AdminAccountSearchParams,
  AdminChangeUserRoleRequest,
  AdminUserItem,
  AdminUserListResponse,
  AgreementStatusResponse,
  ChangePasswordRequest,
  DeactivateAccountRequest,
  MyAccount,
  PasswordResetConfirmRequest,
  PasswordResetRequest,
  PasswordResetRequestResponse,
  UpdateAgreementRequest,
  UpdateMyAccountRequest,
} from "@/features/account/model/types";

function toAdminUserQuery(params: AdminAccountSearchParams = {}): string {
  const query = new URLSearchParams();
  if (params.keyword) query.set("keyword", params.keyword);
  if (params.role) query.set("role", params.role);
  if (params.status) query.set("status", params.status);
  const queryString = query.toString();
  return queryString ? `?${queryString}` : "";
}

export function getMyAccountApi(): Promise<MyAccount> {
  return request<MyAccount>("/api/v1/account/me", { auth: true });
}

export function updateMyAccountApi(payload: UpdateMyAccountRequest): Promise<MyAccount> {
  return request<MyAccount>("/api/v1/account/me", {
    method: "PATCH",
    body: payload,
    auth: true,
  });
}

export function changePasswordApi(payload: ChangePasswordRequest): Promise<void> {
  return request<void>("/api/v1/account/password", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function requestPasswordResetApi(
  payload: PasswordResetRequest
): Promise<PasswordResetRequestResponse> {
  return request<PasswordResetRequestResponse>("/api/v1/account/password-reset/request", {
    method: "POST",
    body: payload,
  });
}

export function confirmPasswordResetApi(payload: PasswordResetConfirmRequest): Promise<void> {
  return request<void>("/api/v1/account/password-reset/confirm", {
    method: "POST",
    body: payload,
  });
}

export function logoutAllSessionsApi(): Promise<void> {
  return request<void>("/api/v1/account/logout-all", {
    method: "POST",
    auth: true,
  });
}

export function deactivateAccountApi(payload: DeactivateAccountRequest): Promise<MyAccount> {
  return request<MyAccount>("/api/v1/account/deactivate", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function getAgreementStatusApi(): Promise<AgreementStatusResponse> {
  return request<AgreementStatusResponse>("/api/v1/account/agreements", { auth: true });
}

export function updateAgreementApi(
  payload: UpdateAgreementRequest
): Promise<AgreementStatusResponse> {
  return request<AgreementStatusResponse>("/api/v1/account/agreements", {
    method: "PUT",
    body: payload,
    auth: true,
  });
}

export function getAdminUsersApi(
  params: AdminAccountSearchParams = {}
): Promise<AdminUserListResponse> {
  return request<AdminUserListResponse>(`/api/v1/admin/accounts/users${toAdminUserQuery(params)}`, {
    auth: true,
  });
}

export function changeAdminUserRoleApi(
  userId: number,
  payload: AdminChangeUserRoleRequest
): Promise<AdminUserItem> {
  return request<AdminUserItem>(`/api/v1/admin/accounts/users/${userId}/role`, {
    method: "PATCH",
    body: payload,
    auth: true,
  });
}
