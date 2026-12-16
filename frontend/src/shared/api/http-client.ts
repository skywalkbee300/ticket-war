import { getAccessToken, notifyAuthFailure, refreshAccessToken } from "../auth/session";
import { env } from "../config/env";
import { ApiError, toApiError } from "./errors";

interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  headers?: Record<string, string>;
  accessToken?: string | null;
  auth?: boolean;
  skipAuthRefresh?: boolean;
  signal?: AbortSignal;
}

function buildUrl(path: string): string {
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  return `${env.apiBaseUrl}${normalizedPath}`;
}

async function parseResponseBody(response: Response): Promise<unknown> {
  const contentType = response.headers.get("content-type") ?? "";
  const isJsonResponse =
    contentType.includes("application/json") || contentType.includes("+json");

  if (!isJsonResponse) {
    return null;
  }

  try {
    return await response.json();
  } catch {
    return null;
  }
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const controller = new AbortController();
  const timeout = window.setTimeout(() => controller.abort(), env.apiTimeoutMs);

  const accessToken = options.auth ? (options.accessToken ?? getAccessToken()) : null;
  const requestHeaders = {
    "Content-Type": "application/json",
    ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
    ...(options.headers ?? {}),
  };

  try {
    let response = await fetch(buildUrl(path), {
      method: options.method ?? "GET",
      headers: requestHeaders,
      credentials: "include",
      body: options.body ? JSON.stringify(options.body) : undefined,
      signal: options.signal ?? controller.signal,
    });

    if (response.status === 401 && options.auth && !options.skipAuthRefresh) {
      const refreshedToken = await refreshAccessToken();
      if (refreshedToken) {
        response = await fetch(buildUrl(path), {
          method: options.method ?? "GET",
          headers: {
            ...requestHeaders,
            Authorization: `Bearer ${refreshedToken}`,
          },
          credentials: "include",
          body: options.body ? JSON.stringify(options.body) : undefined,
          signal: options.signal ?? controller.signal,
        });
        if (response.status === 401 && getAccessToken() === refreshedToken) {
          notifyAuthFailure();
        }
      } else {
        if (getAccessToken() === accessToken) notifyAuthFailure();
      }
    }

    const payload = await parseResponseBody(response);
    if (!response.ok) {
      throw toApiError(response.status, payload);
    }

    return payload as T;
  } catch (error) {
    if (error instanceof ApiError) {
      throw error;
    }

    if (error instanceof DOMException && error.name === "AbortError") {
      throw new ApiError(408, "요청 시간이 초과되었습니다.");
    }

    throw new ApiError(0, "네트워크 오류가 발생했습니다.");
  } finally {
    window.clearTimeout(timeout);
  }
}
