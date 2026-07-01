import { describe, expect, it } from "vitest";
import {
  formatDateTime,
  formatNumber,
  toNullableInteger,
  toNullableText,
  toPricingForm,
  toPromotionForm,
  toRequiredInteger,
} from "./admin-pricing-page-model";

describe("admin pricing page model", () => {
  it("normalizes primitive form values", () => {
    expect(toNullableInteger("12")).toBe(12);
    expect(toNullableInteger("abc")).toBeNull();
    expect(toRequiredInteger("abc", 7)).toBe(7);
    expect(toNullableText("  memo  ")).toBe("memo");
    expect(toNullableText("   ")).toBeNull();
    expect(formatNumber(null)).toBe("-");
    expect(formatNumber(120000)).toBe("120,000");
    expect(formatDateTime("not-a-date")).toBe("not-a-date");
  });

  it("converts pricing policy to form state", () => {
    expect(
      toPricingForm({
        id: 1,
        name: "주말 R석",
        gameId: null,
        section: null,
        grade: "R",
        bookingChannel: null,
        ticketType: "ADULT",
        basePriceOverride: null,
        discountType: "NONE",
        discountValue: 0,
        active: true,
        priority: 3,
      })
    ).toMatchObject({
      name: "주말 R석",
      gameId: "",
      section: "",
      bookingChannel: "",
      priority: "3",
    });
  });

  it("converts promotion code to form state", () => {
    expect(
      toPromotionForm({
        id: 1,
        code: "SAVE10",
        name: "할인",
        gameId: 3,
        bookingChannel: "ONLINE",
        ticketType: null,
        discountType: "FIXED_AMOUNT",
        discountValue: 1000,
        startsAt: "2026-01-01T00:00:00.000Z",
        endsAt: null,
        active: true,
      })
    ).toMatchObject({
      code: "SAVE10",
      gameId: "3",
      ticketType: "",
      discountValue: "1000",
      endsAt: "",
    });
  });
});
