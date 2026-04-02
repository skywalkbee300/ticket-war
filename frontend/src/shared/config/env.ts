const apiBaseUrl = import.meta.env.VITE_API_BASE_URL as string | undefined;
const apiTimeoutMs = Number(import.meta.env.VITE_API_TIMEOUT_MS ?? 10000);
const wsBaseUrl =
  (import.meta.env.VITE_WS_BASE_URL as string | undefined) ??
  apiBaseUrl?.replace(/^http/, "ws");

if (!apiBaseUrl) {
  throw new Error("VITE_API_BASE_URL 환경변수가 설정되지 않았습니다.");
}

if (!wsBaseUrl) {
  throw new Error("VITE_WS_BASE_URL 환경변수가 설정되지 않았습니다.");
}

export const env = {
  apiBaseUrl,
  apiTimeoutMs,
  wsBaseUrl,
} as const;
