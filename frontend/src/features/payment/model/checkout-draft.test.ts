import { beforeEach, describe, expect, it } from "vitest";
import { clearCheckoutDraft, readCheckoutDraft, storeCheckoutDraft, type CheckoutDraft } from "./checkout-draft";
import { clearPaymentDeadline, storePaymentDeadline } from "./payment-deadline";

const draft: CheckoutDraft = { deadline: "2030-01-01T00:08:00Z", ticketType: "YOUTH",
  promotionCode: "DRAFT-CODE", deliveryMethod: "PAPER_PICKUP", paymentMethodType: "EASY_PAY", step: "DELIVERY" };

describe("checkout draft", () => {
  beforeEach(() => window.sessionStorage.clear());
  it("restores options and stage for the same hold deadline", () => {
    storePaymentDeadline(1, draft.deadline);
    storeCheckoutDraft(1, draft);
    expect(readCheckoutDraft(1)).toEqual(draft);
    expect(readCheckoutDraft(2)).toBeNull();
  });
  it("does not restore a draft into another hold or after payment completion", () => {
    storePaymentDeadline(1, draft.deadline);
    storeCheckoutDraft(1, draft);
    storePaymentDeadline(1, "2030-01-01T01:08:00Z");
    expect(readCheckoutDraft(1)).toBeNull();
    clearPaymentDeadline(1);
    expect(readCheckoutDraft(1)).toBeNull();
  });
  it("clears choices on reentry and rejects invalid storage", () => {
    storePaymentDeadline(1, draft.deadline);
    storeCheckoutDraft(1, draft);
    clearCheckoutDraft(1);
    expect(readCheckoutDraft(1)).toBeNull();
    window.sessionStorage.setItem("ticket-war:checkout-draft:1", "{");
    expect(readCheckoutDraft(1)).toBeNull();
    window.sessionStorage.setItem("ticket-war:checkout-draft:1", JSON.stringify({ ...draft, deliveryMethod: "INVALID" }));
    expect(readCheckoutDraft(1)).toBeNull();
  });
});
