import { describe, expect, it } from "vitest";
import { cn } from "./cn";

describe("cn", () => {
  it("joins only truthy class names", () => {
    expect(cn("btn", null, undefined, false, "active")).toBe("btn active");
  });

  it("returns an empty string when all values are falsy", () => {
    expect(cn(null, undefined, false)).toBe("");
  });
});
