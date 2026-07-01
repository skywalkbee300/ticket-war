type RefreshHandler = () => Promise<string | null>;
type AuthFailureHandler = () => void;

let accessToken: string | null = null;
let refreshHandler: RefreshHandler | null = null;
let authFailureHandler: AuthFailureHandler | null = null;
let refreshInFlight: Promise<string | null> | null = null;
let authFailureReason: "SESSION_EXPIRED" | null = null;

export function getAccessToken(): string | null {
  return accessToken;
}

export function setAccessToken(token: string | null): void {
  accessToken = token;
  if (token) {
    authFailureReason = null;
  }
}

export function setRefreshHandler(handler: RefreshHandler | null): void {
  refreshHandler = handler;
}

export function setAuthFailureHandler(handler: AuthFailureHandler | null): void {
  authFailureHandler = handler;
}

export function notifyAuthFailure(): void {
  if (authFailureReason === "SESSION_EXPIRED") {
    return;
  }
  authFailureReason = "SESSION_EXPIRED";
  authFailureHandler?.();
}

export function consumeAuthFailureReason(): "SESSION_EXPIRED" | null {
  const reason = authFailureReason;
  authFailureReason = null;
  return reason;
}

export async function refreshAccessToken(): Promise<string | null> {
  if (!refreshHandler) {
    return null;
  }

  if (!refreshInFlight) {
    refreshInFlight = refreshHandler()
      .catch(() => null)
      .finally(() => {
        refreshInFlight = null;
      });
  }

  return refreshInFlight;
}
