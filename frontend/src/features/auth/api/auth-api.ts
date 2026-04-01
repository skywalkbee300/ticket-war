import { request } from "@/shared/api";
import type { LoginRequest, LoginResponse, SignupRequest, SignupResponse } from "@/features/auth/model/types";

export async function loginApi(payload: LoginRequest): Promise<LoginResponse> {
  return request<LoginResponse>("/api/v1/auth/login", {
    method: "POST",
    body: payload,
  });
}

export async function refreshApi(): Promise<LoginResponse> {
  return request<LoginResponse>("/api/v1/auth/refresh", {
    method: "POST",
    skipAuthRefresh: true,
  });
}

export async function signupApi(payload: SignupRequest): Promise<SignupResponse> {
  return request<SignupResponse>("/api/v1/auth/signup", {
    method: "POST",
    body: payload,
  });
}

export async function logoutApi(): Promise<void> {
  await request<null>("/api/v1/auth/logout", {
    method: "POST",
  });
}
