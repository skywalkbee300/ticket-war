interface JwtPayload {
  sub?: string;
  email?: string;
  role?: string;
}

const SUPPORTED_ROLES = [
  "USER",
  "ADMIN",
  "SUPER_ADMIN",
  "OPS_ADMIN",
  "POLICY_ADMIN",
  "GAME_ADMIN",
  "SEAT_ADMIN",
  "PAYMENT_ADMIN",
  "BOX_OFFICE_ADMIN",
  "GATE_ADMIN",
  "AUDITOR",
] as const;

type SupportedRole = (typeof SUPPORTED_ROLES)[number];

export interface JwtSessionProfile {
  userId: string | null;
  email: string | null;
  role: SupportedRole | null;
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

export function getRoleFromAccessToken(
  token: string | null
): SupportedRole | null {
  return getSessionProfileFromAccessToken(token).role;
}

export function getSessionProfileFromAccessToken(token: string | null): JwtSessionProfile {
  if (!token) {
    return {
      userId: null,
      email: null,
      role: null,
    };
  }

  const parts = token.split(".");
  if (parts.length < 2) {
    return {
      userId: null,
      email: null,
      role: null,
    };
  }

  const decoded = decodeBase64Url(parts[1]);
  if (!decoded) {
    return {
      userId: null,
      email: null,
      role: null,
    };
  }

  try {
    const payload = JSON.parse(decoded) as JwtPayload;
    const role =
      payload.role && SUPPORTED_ROLES.includes(payload.role as SupportedRole)
        ? (payload.role as SupportedRole)
        : null;
    return {
      userId: payload.sub ?? null,
      email: payload.email ?? null,
      role,
    };
  } catch {
    return {
      userId: null,
      email: null,
      role: null,
    };
  }
}
