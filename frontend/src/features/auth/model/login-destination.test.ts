import { describe, expect, it } from "vitest";
import { resolveLoginDestination } from "./login-destination";

describe("resolveLoginDestination", () => {
  it("preserves the original team selection and pending booking", () => {
    expect(resolveLoginDestination({ from: "/sports?homeTeam=LG", bookingGameId: 7 })).toEqual({ to: "/sports?homeTeam=LG", state: { bookingGameId: 7 } });
  });
  it.each(["//example.test", "/\\example.test", "/\t/example.test", "/login/", "/signup?next=1", "/sports/../login"])("rejects external or cyclic return path %s", (from) => {
    expect(resolveLoginDestination({ from }).to).toBe("/");
  });
});
