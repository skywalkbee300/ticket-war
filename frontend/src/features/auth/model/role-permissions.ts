import type { AuthRole } from "@/features/auth/model/types";

const SUPER_ADMIN_ROLE: AuthRole = "SUPER_ADMIN";

export type AdminDomain =
  | "OPS"
  | "POLICY"
  | "GAME"
  | "SEAT"
  | "PAYMENT"
  | "BOX_OFFICE"
  | "GATE"
  | "AUDIT"
  | "GOVERNANCE"
  | "ACCOUNT";

const DOMAIN_REQUIRED_ROLES: Record<AdminDomain, readonly AuthRole[]> = {
  OPS: ["OPS_ADMIN", "PAYMENT_ADMIN"],
  POLICY: ["POLICY_ADMIN"],
  GAME: ["GAME_ADMIN", "POLICY_ADMIN"],
  SEAT: ["SEAT_ADMIN", "POLICY_ADMIN"],
  PAYMENT: ["PAYMENT_ADMIN", "OPS_ADMIN"],
  BOX_OFFICE: ["BOX_OFFICE_ADMIN"],
  GATE: ["GATE_ADMIN"],
  AUDIT: ["AUDITOR", "OPS_ADMIN"],
  GOVERNANCE: ["OPS_ADMIN", "GAME_ADMIN", "POLICY_ADMIN", "SEAT_ADMIN", "AUDITOR"],
  ACCOUNT: ["SUPER_ADMIN"],
};

export function hasAnyRole(
  role: AuthRole | null,
  requiredRoles: readonly AuthRole[]
): boolean {
  if (!role) {
    return false;
  }
  if (role === SUPER_ADMIN_ROLE) {
    return true;
  }
  return requiredRoles.includes(role);
}

export function canAccessAdminDomain(
  role: AuthRole | null,
  domain: AdminDomain
): boolean {
  return hasAnyRole(role, DOMAIN_REQUIRED_ROLES[domain]);
}

export function canAccessAnyAdminDomain(role: AuthRole | null): boolean {
  return Object.keys(DOMAIN_REQUIRED_ROLES).some((domain) =>
    canAccessAdminDomain(role, domain as AdminDomain)
  );
}
