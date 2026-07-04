import { describe, expect, it } from "vitest";
import { canAccessAdminDomain, canAccessAnyAdminDomain, hasAnyRole } from "./role-permissions";

describe("auth role permissions", () => {
  it("always allows SUPER_ADMIN as super role", () => {
    expect(hasAnyRole("SUPER_ADMIN", ["PAYMENT_ADMIN"])).toBe(true);
    expect(hasAnyRole("SUPER_ADMIN", ["AUDITOR"])).toBe(true);
    expect(hasAnyRole("SUPER_ADMIN", ["GATE_ADMIN"])).toBe(true);
  });

  it("allows only matching domain role", () => {
    expect(canAccessAdminDomain("OPS_ADMIN", "OPS")).toBe(true);
    expect(canAccessAdminDomain("OPS_ADMIN", "POLICY")).toBe(false);
    expect(canAccessAdminDomain("POLICY_ADMIN", "POLICY")).toBe(true);
    expect(canAccessAdminDomain("GAME_ADMIN", "GAME")).toBe(true);
    expect(canAccessAdminDomain("SEAT_ADMIN", "SEAT")).toBe(true);
    expect(canAccessAdminDomain("PAYMENT_ADMIN", "PAYMENT")).toBe(true);
    expect(canAccessAdminDomain("BOX_OFFICE_ADMIN", "BOX_OFFICE")).toBe(true);
    expect(canAccessAdminDomain("GATE_ADMIN", "GATE")).toBe(true);
    expect(canAccessAdminDomain("AUDITOR", "AUDIT")).toBe(true);
    expect(canAccessAdminDomain("SUPER_ADMIN", "ACCOUNT")).toBe(true);
    expect(canAccessAdminDomain("OPS_ADMIN", "ACCOUNT")).toBe(false);
  });

  it("denies normal user and null role", () => {
    expect(canAccessAdminDomain("ADMIN", "OPS")).toBe(false);
    expect(canAccessAdminDomain("USER", "OPS")).toBe(false);
    expect(canAccessAdminDomain(null, "OPS")).toBe(false);
  });

  it("detects any admin domain access for service navigation", () => {
    expect(canAccessAnyAdminDomain("OPS_ADMIN")).toBe(true);
    expect(canAccessAnyAdminDomain("SUPER_ADMIN")).toBe(true);
    expect(canAccessAnyAdminDomain("USER")).toBe(false);
    expect(canAccessAnyAdminDomain(null)).toBe(false);
  });
});
