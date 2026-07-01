import { describe, expect, it } from "vitest";
import { getRoleFromAccessToken, getSessionProfileFromAccessToken } from "./jwt";

function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

describe("jwt role parser", () => {
  it("returns role when token payload has USER role", () => {
    const token = makeToken({ role: "USER", sub: "1" });
    expect(getRoleFromAccessToken(token)).toBe("USER");
  });

  it("returns session profile from token payload", () => {
    const token = makeToken({ role: "USER", sub: "42", email: "fan@example.com" });

    expect(getSessionProfileFromAccessToken(token)).toEqual({
      userId: "42",
      email: "fan@example.com",
      role: "USER",
    });
  });

  it("returns role when token payload has ADMIN role", () => {
    const token = makeToken({ role: "ADMIN", sub: "2" });
    expect(getRoleFromAccessToken(token)).toBe("ADMIN");
  });

  it("returns role when token payload has SUPER_ADMIN role", () => {
    const token = makeToken({ role: "SUPER_ADMIN", sub: "20" });
    expect(getRoleFromAccessToken(token)).toBe("SUPER_ADMIN");
  });

  it("returns role when token payload has OPS_ADMIN role", () => {
    const token = makeToken({ role: "OPS_ADMIN", sub: "3" });
    expect(getRoleFromAccessToken(token)).toBe("OPS_ADMIN");
  });

  it("returns role when token payload has POLICY_ADMIN role", () => {
    const token = makeToken({ role: "POLICY_ADMIN", sub: "4" });
    expect(getRoleFromAccessToken(token)).toBe("POLICY_ADMIN");
  });

  it("returns role when token payload has GATE_ADMIN role", () => {
    const token = makeToken({ role: "GATE_ADMIN", sub: "5" });
    expect(getRoleFromAccessToken(token)).toBe("GATE_ADMIN");
  });

  it("returns role when token payload has expanded admin role", () => {
    const token = makeToken({ role: "PAYMENT_ADMIN", sub: "6" });
    expect(getRoleFromAccessToken(token)).toBe("PAYMENT_ADMIN");
  });

  it("returns null for unsupported role", () => {
    const token = makeToken({ role: "GUEST" });
    expect(getRoleFromAccessToken(token)).toBeNull();
  });

  it("returns null for malformed token", () => {
    expect(getRoleFromAccessToken("invalid-token")).toBeNull();
    expect(getRoleFromAccessToken(null)).toBeNull();
  });

  it("returns null when payload base64 decoding fails", () => {
    expect(getRoleFromAccessToken("header.@@@.signature")).toBeNull();
  });

  it("returns null when payload is not valid json", () => {
    const header = btoa(JSON.stringify({ alg: "HS256", typ: "JWT" }));
    const nonJsonPayload = btoa("not-json");
    const token = `${header}.${nonJsonPayload}.signature`;

    expect(getRoleFromAccessToken(token)).toBeNull();
  });
});
