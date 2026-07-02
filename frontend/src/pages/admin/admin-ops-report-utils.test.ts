import { describe, expect, it } from "vitest";
import {
  getChannelLabel,
  getGradeLabel,
  getStatusLabel,
  parseProviderTransactions,
  toIsoDateTime,
} from "./admin-ops-report-utils";

describe("admin ops report utils", () => {
  it("parses provider transaction csv", () => {
    expect(
      parseProviderTransactions(
        "paymentRequestId,status,amount,providerTransactionId,paymentMethodType\npay_1,PAID,10000,tx_1,CARD\nbad,PAID,NaN,tx_bad"
      )
    ).toEqual([
      {
        paymentRequestId: "pay_1",
        status: "PAID",
        amount: 10000,
        providerTransactionId: "tx_1",
        paymentMethodType: "CARD",
      },
    ]);
  });

  it("formats labels and dates", () => {
    expect(getStatusLabel("SCHEDULED")).toBe("예정");
    expect(getChannelLabel("GROUP_BOOKING")).toBe("단체");
    expect(getGradeLabel("VIP")).toBe("VIP");
    expect(toIsoDateTime("not-a-date")).toBeUndefined();
  });
});
