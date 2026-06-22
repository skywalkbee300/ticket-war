import type { AuthRole } from "@/features/auth/model/types";

export type AdminDomain = "OPS" | "POLICY" | "GATE";

const ADMIN_ROLE: AuthRole = "ADMIN";

const DOMAIN_REQUIRED_ROLES: Record<AdminDomain, readonly AuthRole[]> = {
  OPS: ["OPS_ADMIN"],
  POLICY: ["POLICY_ADMIN"],
  GATE: ["GATE_ADMIN"],
};

export function hasAnyRole(
  role: AuthRole | null,
  requiredRoles: readonly AuthRole[]
): boolean {
  if (!role) {
    return false;
  }
  if (role === ADMIN_ROLE) {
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
