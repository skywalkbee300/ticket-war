import { describe, expect, it } from "vitest";
import {
  getChannelLabel,
  getGradeLabel,
  getStatusLabel,
  parseProviderTransactionRows,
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

  it("parses provider transaction tsv and reports invalid rows", () => {
    const result = parseProviderTransactionRows(
      "payment_request_id\tstatus\tamount\ttransaction_id\tmethod\npay_1\tAPPROVED\t10000\ttx_1\tCARD\npay_2\tPAID\tNaN\ttx_2\tCARD"
    );

    expect(result.delimiter).toBe("TSV");
    expect(result.transactions).toEqual([
      {
        paymentRequestId: "pay_1",
        status: "APPROVED",
        amount: 10000,
        providerTransactionId: "tx_1",
        paymentMethodType: "CARD",
      },
    ]);
    expect(result.errors).toEqual([
      {
        rowNumber: 3,
        rawLine: "pay_2\tPAID\tNaN\ttx_2\tCARD",
        reason: "amount가 숫자가 아닙니다.",
      },
    ]);
  });

  it("parses quoted provider transaction csv cells", () => {
    expect(
      parseProviderTransactions(
        "paymentRequestId,status,amount,providerTransactionId,paymentMethodType\n\"pay,1\",PAID,\"10,000\",tx_1,CARD"
      )
    ).toEqual([
      {
        paymentRequestId: "pay,1",
        status: "PAID",
        amount: 10000,
        providerTransactionId: "tx_1",
        paymentMethodType: "CARD",
      },
    ]);
  });

  it("accepts common provider header aliases", () => {
    expect(
      parseProviderTransactions(
        "merchant_uid,provider_status,paid_amount,pg_transaction_id,payment_method,approved_at\norder_1,PAID,30000,pg_tx_1,EASY_PAY,2026-07-01T10:00:00Z"
      )
    ).toEqual([
      {
        paymentRequestId: "order_1",
        status: "PAID",
        amount: 30000,
        providerTransactionId: "pg_tx_1",
        paymentMethodType: "EASY_PAY",
        occurredAt: "2026-07-01T10:00:00Z",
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
