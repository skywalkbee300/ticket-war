import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { TicketQrCode } from "./TicketQrCode";

describe("TicketQrCode", () => {
  it("renders qr svg for a ticket token", () => {
    render(<TicketQrCode value="signed-qr-token" />);

    expect(screen.getByRole("img", { name: "모바일 입장 QR 코드" })).toBeTruthy();
  });

  it("renders fallback when token is too long to encode", () => {
    render(<TicketQrCode value={"too-long-token".repeat(1000)} />);

    expect(screen.getByRole("img", { name: "모바일 입장 QR 코드 생성 실패" })).toBeTruthy();
    expect(screen.getByText("QR을 표시하지 못했습니다. 티켓을 다시 열거나 현장 안내에 문의해 주세요.")).toBeTruthy();
  });
});
