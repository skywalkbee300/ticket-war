import { request } from "@/shared/api/http-client";
import type { QueueTokenRequest, QueueTokenResponse } from "@/features/queue/model/types";

export function issueQueueTokenApi(payload: QueueTokenRequest): Promise<QueueTokenResponse> {
  return request<QueueTokenResponse>("/api/v1/queue/token", {
    method: "POST",
    body: payload,
    auth: true,
  });
}
