import { describe, expect, it } from "vitest";
import { getRoleFromAccessToken } from "./jwt";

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

  it("returns role when token payload has ADMIN role", () => {
    const token = makeToken({ role: "ADMIN", sub: "2" });
    expect(getRoleFromAccessToken(token)).toBe("ADMIN");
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
