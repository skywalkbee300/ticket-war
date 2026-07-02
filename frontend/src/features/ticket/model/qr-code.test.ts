import { describe, expect, it } from "vitest";
import { createQrCodeMatrix, createQrCodeSvgPath } from "./qr-code";

describe("qr-code", () => {
  it("creates a square QR matrix and svg path for a ticket token", () => {
    const matrix = createQrCodeMatrix("signed-qr-token");
    const path = createQrCodeSvgPath(matrix);

    expect(matrix.size).toBeGreaterThanOrEqual(21);
    expect(matrix.modules).toHaveLength(matrix.size);
    expect(matrix.modules.every((row) => row.length === matrix.size)).toBe(true);
    expect(path).toContain("M");
    expect(path).toContain("h1v1h-1z");
  });

  it("selects a larger QR version for long signed tokens", () => {
    const shortMatrix = createQrCodeMatrix("short-token");
    const longMatrix = createQrCodeMatrix("ticket-war.".repeat(30));

    expect(longMatrix.size).toBeGreaterThan(shortMatrix.size);
  });
});
