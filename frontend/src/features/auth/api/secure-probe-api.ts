import { request } from "@/shared/api";

interface SecureProbeResponse {
  message: string;
}

export async function secureProbeApi(): Promise<SecureProbeResponse> {
  return request<SecureProbeResponse>("/api/v1/secure/probe", {
    method: "GET",
    auth: true,
  });
}

