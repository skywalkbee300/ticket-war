import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { SupportPage } from "./SupportPage";

const getMySupportInquiriesApiMock = vi.fn();
const createSupportInquiryApiMock = vi.fn();

vi.mock("@/features/support/api/support-api", () => ({
  getMySupportInquiriesApi: (...args: unknown[]) => getMySupportInquiriesApiMock(...args),
  createSupportInquiryApi: (...args: unknown[]) => createSupportInquiryApiMock(...args),
}));

function inquiry(overrides = {}) {
  return {
    inquiryId: 1,
    userId: 10,
    type: "PAYMENT",
    status: "RECEIVED",
    subject: "결제 문의",
    body: "결제는 됐는데 티켓이 없어요.",
    bookingReference: "pay_1",
    ticketNumber: null,
    adminResponse: null,
    answeredBy: null,
    answeredAt: null,
    closedAt: null,
    createdAt: "2026-07-01T10:00:00+09:00",
    updatedAt: "2026-07-01T10:00:00+09:00",
    ...overrides,
  };
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/support"]}>
      <Routes>
        <Route path="/support" element={<SupportPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("SupportPage", () => {
  beforeEach(() => {
    getMySupportInquiriesApiMock.mockReset();
    createSupportInquiryApiMock.mockReset();
  });

  it("renders support inquiries", async () => {
    getMySupportInquiriesApiMock.mockResolvedValueOnce({ inquiries: [inquiry()] });

    renderPage();

    expect(await screen.findByText("결제 문의")).toBeTruthy();
    expect(screen.getByText("접수")).toBeTruthy();
    expect(screen.getByText(/pay_1/)).toBeTruthy();
  });

  it("creates support inquiry", async () => {
    getMySupportInquiriesApiMock.mockResolvedValueOnce({ inquiries: [] });
    createSupportInquiryApiMock.mockResolvedValueOnce(inquiry({ inquiryId: 2, subject: "환불 문의" }));

    renderPage();

    await screen.findByText("아직 등록한 문의가 없습니다.");
    fireEvent.change(screen.getByLabelText("제목"), { target: { value: "환불 문의" } });
    fireEvent.change(screen.getByLabelText("문의 내용"), {
      target: { value: "환불 처리가 궁금합니다." },
    });
    fireEvent.click(screen.getByRole("button", { name: "문의 접수" }));

    await waitFor(() => {
      expect(createSupportInquiryApiMock).toHaveBeenCalledWith(
        expect.objectContaining({ subject: "환불 문의", body: "환불 처리가 궁금합니다." })
      );
    });
    expect(screen.getByText("문의가 접수되었습니다. 답변이 등록되면 알림으로 안내됩니다.")).toBeTruthy();
  });
});