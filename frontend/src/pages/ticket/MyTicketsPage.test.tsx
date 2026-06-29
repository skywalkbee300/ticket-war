import { render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import type { TicketSummary } from "@/features/ticket/model/types";
import { MyTicketsPage } from "./MyTicketsPage";

const getMyTicketsApiMock = vi.fn();
const getRefundablePaymentsApiMock = vi.fn();
const paymentCancelApiMock = vi.fn();

function createTicket(overrides: Partial<TicketSummary> = {}): TicketSummary {
  return {
    ticketNumber: "tk_1",
    paymentRequestId: "pay_1",
    gameId: 1,
    stadiumName: "잠실",
    homeTeam: "두산",
    awayTeam: "LG",
    startsAt: "2026-05-10T18:30:00+09:00",
    gameStatus: "SCHEDULED",
    gameStatusReason: null,
    seatId: 101,
    section: "R",
    rowLabel: "A",
    seatNumber: 12,
    bookingChannel: "ONLINE",
    bookingChannelLabel: "일반 예매",
    bookingChannelGuide: "온라인 예매로 발급된 티켓입니다.",
    paymentDisplayText: "결제 완료",
    deliveryMethod: "MOBILE_QR",
    deliveryMethodLabel: "모바일 QR",
    deliveryMethodGuide: "모바일 QR로만 입장할 수 있습니다. 현장 종이 티켓 출력은 지원하지 않습니다.",
    status: "ISSUED",
    issuedAt: "2026-05-10T18:20:00+09:00",
    checkedInAt: null,
    gifted: false,
    giftedFromUserId: null,
    giftedToUserId: null,
    giftStatus: "NONE",
    giftRequestedAt: null,
    giftRespondedAt: null,
    giftExpiresAt: null,
    giftedAt: null,
    giftMessage: null,
    canAcceptGift: false,
    canDeclineGift: false,
    canRevokeGift: false,
    qrToken: "token",
    ...overrides,
  };
}

vi.mock("@/features/ticket/api/ticket-api", () => ({
  getMyTicketsApi: (...args: unknown[]) => getMyTicketsApiMock(...args),
}));

vi.mock("@/features/payment/api/payment-api", () => ({
  getRefundablePaymentsApi: (...args: unknown[]) => getRefundablePaymentsApiMock(...args),
  paymentCancelApi: (...args: unknown[]) => paymentCancelApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter
      initialEntries={["/tickets"]}
    >
      <Routes>
        <Route path="/tickets" element={<MyTicketsPage />} />
        <Route path="/tickets/:ticketNumber" element={<div>티켓 상세 화면</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe("MyTicketsPage", () => {
  beforeEach(() => {
    getMyTicketsApiMock.mockReset();
    getRefundablePaymentsApiMock.mockReset();
    paymentCancelApiMock.mockReset();
    getRefundablePaymentsApiMock.mockResolvedValue({ payments: [] });
  });

  it("renders my ticket list from api response", async () => {
    getMyTicketsApiMock.mockResolvedValueOnce({
      tickets: [
        createTicket({
          gifted: true,
          giftedFromUserId: 20,
          giftedToUserId: 10,
          giftStatus: "ACCEPTED",
          giftRequestedAt: "2026-05-10T18:21:00+09:00",
          giftRespondedAt: "2026-05-10T18:21:00+09:00",
          giftedAt: "2026-05-10T18:21:00+09:00",
          giftMessage: "좋은 경기 보고 와!",
        }),
      ],
    });
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage();

    await waitFor(() => {
      expect(getMyTicketsApiMock).toHaveBeenCalledTimes(1);
    });
    expect(screen.getByText("두산 vs LG")).toBeTruthy();
    expect(screen.getByText("티켓 번호: tk_1")).toBeTruthy();
    expect(screen.getByText("모바일 QR")).toBeTruthy();
    expect(screen.getByText("선물 받은 티켓 · 보낸 사용자 #20")).toBeTruthy();
    expect(screen.getByText("선물 메시지: 좋은 경기 보고 와!")).toBeTruthy();
    expect(screen.getByRole("link", { name: "상세 보기" })).toBeTruthy();
  });

  it("renders special booking channel guide without zero amount wording", async () => {
    getMyTicketsApiMock.mockResolvedValueOnce({
      tickets: [
        createTicket({
          bookingChannel: "INVITATION",
          bookingChannelLabel: "초청 티켓",
          bookingChannelGuide: "구단 초청으로 발급된 티켓입니다.",
          paymentDisplayText: "초청 발급",
        }),
      ],
    });
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage();

    expect(await screen.findByText("초청 티켓")).toBeTruthy();
    expect(screen.getByText("구단 초청으로 발급된 티켓입니다.")).toBeTruthy();
    expect(screen.queryByText(/0원 발권/)).toBeNull();
  });

  it("shows empty message when no tickets exist", async () => {
    getMyTicketsApiMock.mockResolvedValueOnce({ tickets: [] });
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("현재 발권된 티켓이 없습니다.")).toBeTruthy();
    });
  });

  it("shows refund button and calls cancel api", async () => {
    getMyTicketsApiMock
      .mockResolvedValueOnce({
        tickets: [
          createTicket(),
        ],
      })
      .mockResolvedValueOnce({
        tickets: [],
      });
    getRefundablePaymentsApiMock
      .mockResolvedValueOnce({
        payments: [
          {
            paymentRequestId: "pay_1",
            gameId: 1,
            seatId: 101,
            refundableUntil: "2099-01-01T00:00:00.000Z",
            respondedAt: "2026-05-10T18:20:00+09:00",
          },
        ],
      })
      .mockResolvedValueOnce({ payments: [] });
    paymentCancelApiMock.mockResolvedValueOnce({
      paymentRequestId: "pay_1",
      paymentStatus: "CANCELLED",
      reservationStatus: "CANCELLED",
      seatStatus: "AVAILABLE",
      respondedAt: "2026-05-10T18:21:00+09:00",
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "취소/환불" })).toBeTruthy();
    });

    screen.getByRole("button", { name: "취소/환불" }).click();

    await waitFor(() => {
      expect(paymentCancelApiMock).toHaveBeenCalledWith("pay_1", { reason: "사용자 환불 요청" });
    });
  });

  it("renders pending gift badge for received gift request", async () => {
    getMyTicketsApiMock.mockResolvedValueOnce({
      tickets: [
        createTicket({
          ticketNumber: "tk_pending",
          paymentRequestId: "pay_pending",
          giftedFromUserId: 20,
          giftedToUserId: 10,
          giftStatus: "PENDING",
          giftRequestedAt: "2026-05-10T18:21:00+09:00",
          giftExpiresAt: "2026-05-11T18:21:00+09:00",
          canAcceptGift: true,
          canDeclineGift: true,
          qrToken: null,
        }),
      ],
    });
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("받은 선물 대기 · 보낸 사용자 #20")).toBeTruthy();
    });
  });
});
