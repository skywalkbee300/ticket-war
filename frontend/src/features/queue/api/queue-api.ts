import { request } from "@/shared/api/http-client";
import { getAccessToken } from "@/shared/auth/session";
import { env } from "@/shared/config/env";
import type {
  QueueStatusResponse,
  QueueTokenRequest,
  QueueTokenResponse,
} from "@/features/queue/model/types";

interface QueueTokenIssueOptions {
  captchaToken?: string;
}

export function issueQueueTokenApi(
  payload: QueueTokenRequest,
  options: QueueTokenIssueOptions = {}
): Promise<QueueTokenResponse> {
  const headers = options.captchaToken ? { "X-Captcha-Token": options.captchaToken } : undefined;

  return request<QueueTokenResponse>("/api/v1/queue/token", {
    method: "POST",
    body: payload,
    ...(headers ? { headers } : {}),
    auth: true,
  });
}

export function getQueueStatusApi(gameId: number): Promise<QueueStatusResponse> {
  return request<QueueStatusResponse>(`/api/v1/queue/status?gameId=${gameId}`, {
    method: "GET",
    auth: true,
  });
}

export function releaseQueueSessionApi(gameId: number, queueToken?: string): Promise<void> {
  return request<void>(`/api/v1/queue/session?gameId=${gameId}`, {
    method: "DELETE",
    ...(queueToken ? { headers: { "X-Queue-Session": queueToken } } : {}),
    auth: true,
  });
}

export function releaseQueueSessionOnPageExitApi(gameId: number, queueToken?: string): void {
  const accessToken = getAccessToken();
  const headers: Record<string, string> = {};
  if (accessToken) {
    headers.Authorization = `Bearer ${accessToken}`;
  }
  if (queueToken) headers["X-Queue-Session"] = queueToken;

  void fetch(`${env.apiBaseUrl}/api/v1/queue/session?gameId=${gameId}`, {
    method: "DELETE",
    credentials: "include",
    headers,
    keepalive: true,
  }).catch(() => undefined);
}
