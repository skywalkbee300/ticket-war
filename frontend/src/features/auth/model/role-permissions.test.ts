import { describe, expect, it } from "vitest";
import { canAccessAdminDomain, hasAnyRole } from "./role-permissions";

describe("auth role permissions", () => {
  it("always allows ADMIN as super role", () => {
    expect(hasAnyRole("ADMIN", ["OPS_ADMIN"])).toBe(true);
    expect(hasAnyRole("ADMIN", ["POLICY_ADMIN"])).toBe(true);
    expect(hasAnyRole("ADMIN", ["GATE_ADMIN"])).toBe(true);
  });

  it("allows only matching domain role", () => {
    expect(canAccessAdminDomain("OPS_ADMIN", "OPS")).toBe(true);
    expect(canAccessAdminDomain("OPS_ADMIN", "POLICY")).toBe(false);
    expect(canAccessAdminDomain("POLICY_ADMIN", "POLICY")).toBe(true);
    expect(canAccessAdminDomain("GATE_ADMIN", "GATE")).toBe(true);
  });

  it("denies normal user and null role", () => {
    expect(canAccessAdminDomain("USER", "OPS")).toBe(false);
    expect(canAccessAdminDomain(null, "OPS")).toBe(false);
  });
});
