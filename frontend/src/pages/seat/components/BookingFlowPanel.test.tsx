import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { BookingFlowPanel } from "./BookingFlowPanel";

describe("BookingFlowPanel", () => {
  it("marks seat selection as done and payment as current after hold", () => {
    render(
      <BookingFlowPanel
        isSeatRoomAdmitted={true}
        isWaitingForSeatRoom={false}
        selectedSeatCount={0}
        heldSeatCount={1}
        hasCheckoutResult={false}
      />
    );

    expect(screen.getByText("2. 좌석 선택").closest("li")?.className).toContain("bg-emerald-50");
    expect(screen.getByText("4. 결제").closest("li")?.className).toContain("bg-brand-50");
  });
});
