interface JwtPayload {
  role?: string;
}

function decodeBase64Url(payload: string): string | null {
  try {
    const normalized = payload.replace(/-/g, "+").replace(/_/g, "/");
    const padLength = (4 - (normalized.length % 4)) % 4;
    const padded = normalized.padEnd(normalized.length + padLength, "=");
    return atob(padded);
  } catch {
    return null;
  }
}

export function getRoleFromAccessToken(token: string | null): "USER" | "ADMIN" | null {
  if (!token) {
    return null;
  }

  const parts = token.split(".");
  if (parts.length < 2) {
    return null;
  }

  const decoded = decodeBase64Url(parts[1]);
  if (!decoded) {
    return null;
  }

  try {
    const payload = JSON.parse(decoded) as JwtPayload;
    if (payload.role === "USER" || payload.role === "ADMIN") {
      return payload.role;
    }
    return null;
  } catch {
    return null;
  }
}
