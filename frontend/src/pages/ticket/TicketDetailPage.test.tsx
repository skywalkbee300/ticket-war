import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import type { TicketSummary } from "@/features/ticket/model/types";
import { TicketDetailPage } from "./TicketDetailPage";
import { clearRefundGuard } from "@/features/ticket/model/refund-guard";

const getMyTicketApiMock = vi.fn();
const giftTicketApiMock = vi.fn();
const acceptTicketGiftApiMock = vi.fn();
const declineTicketGiftApiMock = vi.fn();
const revokeTicketGiftApiMock = vi.fn();
const returnTicketGiftApiMock = vi.fn();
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
    qrToken: "signed-qr-token",
    ...overrides,
  };
}

vi.mock("@/features/ticket/api/ticket-api", () => ({
  acceptTicketGiftApi: (...args: unknown[]) => acceptTicketGiftApiMock(...args),
  declineTicketGiftApi: (...args: unknown[]) => declineTicketGiftApiMock(...args),
  getMyTicketApi: (...args: unknown[]) => getMyTicketApiMock(...args),
  giftTicketApi: (...args: unknown[]) => giftTicketApiMock(...args),
  revokeTicketGiftApi: (...args: unknown[]) => revokeTicketGiftApiMock(...args),
  returnTicketGiftApi: (...args: unknown[]) => returnTicketGiftApiMock(...args),
}));

vi.mock("@/features/payment/api/payment-api", () => ({
  getRefundablePaymentsApi: (...args: unknown[]) => getRefundablePaymentsApiMock(...args),
  paymentCancelApi: (...args: unknown[]) => paymentCancelApiMock(...args),
}));

function renderPage(path = "/tickets/tk_1") {
  render(
    <MemoryRouter
      initialEntries={[path]}
    >
      <Routes>
        <Route path="/tickets/:ticketNumber" element={<TicketDetailPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("TicketDetailPage", () => {
  beforeEach(() => {
    clearRefundGuard();
    getMyTicketApiMock.mockReset();
    giftTicketApiMock.mockReset();
    acceptTicketGiftApiMock.mockReset();
    declineTicketGiftApiMock.mockReset();
    revokeTicketGiftApiMock.mockReset();
    returnTicketGiftApiMock.mockReset();
    getRefundablePaymentsApiMock.mockReset();
    paymentCancelApiMock.mockReset();
    getRefundablePaymentsApiMock.mockResolvedValue({ payments: [] });
  });

  it("returns an accepted gift and removes the recipient QR without offering another transfer", async () => {
    getMyTicketApiMock.mockResolvedValue(createTicket({giftStatus: "ACCEPTED", gifted: true, canReturnGift: true}));
    returnTicketGiftApiMock.mockResolvedValue(undefined);
    const confirmation = vi.spyOn(window, "confirm").mockReturnValueOnce(false).mockReturnValueOnce(true);
    try {
      renderPage();
      const button = await screen.findByRole("button", {name: "보낸 사람에게 반환"});
      expect(screen.queryByText("티켓 선물하기")).toBeNull();
      fireEvent.click(button);
      expect(returnTicketGiftApiMock).not.toHaveBeenCalled();
      fireEvent.click(button);
      await screen.findByText("티켓을 원래 보낸 사람에게 반환했습니다.");
      expect(returnTicketGiftApiMock).toHaveBeenCalledWith("tk_1");
      expect(screen.queryByRole("img", {name: /QR/})).toBeNull();
    } finally {
      confirmation.mockRestore();
    }
  });

  it("renders ticket detail and mobile qr image", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(createTicket({
      bookingChannel: "SEASON_TICKET",
      bookingChannelLabel: "시즌권",
      bookingChannelGuide: "시즌권 혜택으로 발급된 티켓입니다.",
      paymentDisplayText: "시즌권 발급",
      gifted: true,
      giftedFromUserId: 20,
      giftedToUserId: 10,
      giftStatus: "ACCEPTED",
      giftRequestedAt: "2026-05-10T18:21:00+09:00",
      giftRespondedAt: "2026-05-10T18:21:00+09:00",
      giftedAt: "2026-05-10T18:21:00+09:00",
      giftMessage: "좋은 경기 보고 와!",
    }));
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    const writeTextMock = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(window.navigator, "clipboard", {
      configurable: true,
      value: {
        writeText: writeTextMock,
      },
    });

    renderPage();

    await waitFor(() => {
      expect(getMyTicketApiMock).toHaveBeenCalledWith("tk_1");
    });
    expect(screen.getByText("티켓 번호")).toBeTruthy();
    expect(screen.getByText("시즌권")).toBeTruthy();
    expect(screen.getByText("시즌권 발급")).toBeTruthy();
    expect(screen.getByText("시즌권 혜택으로 발급된 티켓입니다.")).toBeTruthy();
    expect(screen.getAllByText(/수락 완료/).length).toBeGreaterThan(0);
    expect(screen.getByText(/좋은 경기 보고 와!/)).toBeTruthy();
    expect(screen.getByRole("img", { name: "모바일 입장 QR 코드" })).toBeTruthy();
    expect(screen.queryByText(/홈 화면에 추가해두면/)).toBeNull();
    expect(screen.queryByDisplayValue("signed-qr-token")).toBeNull();
    expect(screen.queryByText("결제 요청 ID:")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "입장 모드" }));
    expect(screen.getByText("모바일 입장 QR")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "검표 코드 복사" })).toBeNull();
    expect(writeTextMock).not.toHaveBeenCalled();
  });

  it("allows retrying a failed ticket lookup without refreshing the browser", async () => {
    getMyTicketApiMock.mockRejectedValueOnce(new Error("offline")).mockResolvedValueOnce(createTicket());
    renderPage("/tickets/tk_1");
    const retry = await screen.findByRole("button", { name: "티켓 다시 확인" });
    expect(screen.queryByRole("img", { name: /QR/ })).toBeNull();
    fireEvent.click(retry);
    expect(await screen.findByRole("img", { name: /QR/ })).toBeTruthy();
    expect(getMyTicketApiMock).toHaveBeenCalledTimes(2);
    expect(screen.queryByRole("button", { name: "티켓 다시 확인" })).toBeNull();
  });

  it("shows qr unavailable message when ticket has no qr token", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(createTicket({
      ticketNumber: "tk_2",
      paymentRequestId: "pay_2",
      seatId: 102,
      seatNumber: 13,
      status: "CHECKED_IN",
      checkedInAt: "2026-05-10T18:28:00+09:00",
      qrToken: null,
    }));
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage("/tickets/tk_2");

    await waitFor(() => {
      expect(
        screen.getByText(
          "이미 검표가 완료된 티켓입니다. 재입장 가능 여부는 현장 운영자에게 확인해 주세요."
        )
      ).toBeTruthy();
    });
    expect(screen.queryByRole("img", { name: "모바일 입장 QR 코드" })).toBeNull();
  });

  it("does not render qr image after check-in even when token remains in payload", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(createTicket({
      ticketNumber: "tk_checked_in",
      paymentRequestId: "pay_checked_in",
      status: "CHECKED_IN",
      checkedInAt: "2026-05-10T18:28:00+09:00",
      qrToken: "stale-qr-token",
    }));
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage("/tickets/tk_checked_in");

    await waitFor(() => {
      expect(
        screen.getByText(
          "이미 검표가 완료된 티켓입니다. 재입장 가능 여부는 현장 운영자에게 확인해 주세요."
        )
      ).toBeTruthy();
    });
    expect(screen.queryByRole("img", { name: "모바일 입장 QR 코드" })).toBeNull();
    expect(screen.queryByRole("button", { name: "검표 코드 복사" })).toBeNull();
  });

  it("shows paper ticket guide without qr token", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(createTicket({
      ticketNumber: "tk_paper",
      paymentRequestId: "pay_paper",
      bookingChannel: "BOX_OFFICE",
      bookingChannelLabel: "현장 판매",
      bookingChannelGuide: "매표소에서 현장 판매로 발급된 티켓입니다.",
      deliveryMethod: "BOX_OFFICE_PAPER",
      deliveryMethodLabel: "현장 판매 종이 티켓",
      deliveryMethodGuide: "매표소 현장 판매로 발급된 종이 티켓입니다.",
      qrToken: null,
    }));
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage("/tickets/tk_paper");

    await waitFor(() => {
      expect(screen.getByText("현장 판매 종이 티켓")).toBeTruthy();
    });
    expect(
      screen.getByText("이 티켓은 종이 티켓 수령/현장 판매 방식입니다. 모바일 입장 QR은 발급되지 않습니다.")
    ).toBeTruthy();
    expect(screen.getByText("종이 티켓 입장 안내")).toBeTruthy();
    expect(screen.queryByText(/홈 화면에 추가해두면/)).toBeNull();
    expect(screen.queryByRole("img", { name: "모바일 입장 QR 코드" })).toBeNull();
    expect(screen.queryByRole("button", { name: "검표 코드 복사" })).toBeNull();
  });

  it("shows refund button when payment is refundable and submits cancel", async () => {
    getMyTicketApiMock
      .mockResolvedValueOnce(
        createTicket({
          ticketNumber: "tk_3",
          paymentRequestId: "pay_3",
          seatId: 103,
          seatNumber: 14,
        })
      )
      .mockResolvedValueOnce(createTicket({
        ticketNumber: "tk_3",
        paymentRequestId: "pay_3",
        seatId: 103,
        seatNumber: 14,
        status: "CANCELLED",
        qrToken: null,
      }));
    getRefundablePaymentsApiMock
      .mockResolvedValueOnce({
        payments: [
          {
            paymentRequestId: "pay_3",
            gameId: 1,
            seatId: 103,
            refundableUntil: "2099-01-01T00:00:00.000Z",
            respondedAt: "2026-05-10T18:21:00+09:00",
          },
        ],
      })
      .mockResolvedValueOnce({ payments: [] });
    paymentCancelApiMock.mockResolvedValueOnce({
      paymentRequestId: "pay_3",
      paymentStatus: "CANCELLED",
      reservationStatus: "CANCELLED",
      seatStatus: "AVAILABLE",
      respondedAt: "2026-05-10T18:22:00+09:00",
    });

    renderPage("/tickets/tk_3");

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "취소/환불" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "취소/환불" }));
    expect(await screen.findByRole("dialog")).toBeTruthy();
    expect(paymentCancelApiMock).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "취소·환불 확정" }));

    await waitFor(() => {
      expect(paymentCancelApiMock).toHaveBeenCalledWith("pay_3", { reason: "사용자 환불 요청" });
    });
  });

  it("keeps QR and gift actions unavailable when the post-refund read model is stale", async () => {
    getMyTicketApiMock.mockResolvedValue(createTicket());
    getRefundablePaymentsApiMock.mockResolvedValue({ payments: [{ paymentRequestId: "pay_1" }] });
    paymentCancelApiMock.mockResolvedValue({ paymentStatus: "CANCELLED" });
    renderPage("/tickets/tk_1");
    fireEvent.click(await screen.findByRole("button", { name: "취소/환불" }));
    fireEvent.click(await screen.findByRole("button", { name: "취소·환불 확정" }));
    await waitFor(() => expect(getMyTicketApiMock).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(screen.queryByRole("img", { name: /QR/ })).toBeNull());
    expect(screen.queryByRole("button", { name: "취소/환불" })).toBeNull();
    expect(screen.getAllByText(/취소 처리 중/).length).toBeGreaterThan(0);
  });

  it("blocks gift submission while refund processing is in flight", async () => {
    getMyTicketApiMock.mockResolvedValue(createTicket());
    getRefundablePaymentsApiMock.mockResolvedValue({ payments: [{ paymentRequestId: "pay_1" }] });
    let finish!: (value: unknown) => void;
    paymentCancelApiMock.mockReturnValue(new Promise((resolve) => { finish = resolve; }));
    renderPage("/tickets/tk_1");
    fireEvent.change(await screen.findByLabelText("받는 사용자 이메일"), { target: { value: "friend@example.com" } });
    fireEvent.click(await screen.findByRole("button", { name: "취소/환불" }));
    fireEvent.click(await screen.findByRole("button", { name: "취소·환불 확정" }));
    const gift = screen.getByRole("button", { name: "티켓 선물 요청" }) as HTMLButtonElement;
    expect(gift.disabled).toBe(true);
    fireEvent.click(gift);
    expect(giftTicketApiMock).not.toHaveBeenCalled();
    await act(async () => { finish({ paymentStatus: "CANCELLED" }); });
  });

  it("blocks refund submission while a gift request is in flight", async () => {
    getMyTicketApiMock.mockResolvedValue(createTicket());
    getRefundablePaymentsApiMock.mockResolvedValue({ payments: [{ paymentRequestId: "pay_1" }] });
    let finish!: (value: unknown) => void;
    giftTicketApiMock.mockReturnValue(new Promise((resolve) => { finish = resolve; }));
    renderPage("/tickets/tk_1");
    fireEvent.change(await screen.findByLabelText("받는 사용자 이메일"), { target: { value: "friend@example.com" } });
    const refund = await screen.findByRole("button", { name: "취소/환불" }) as HTMLButtonElement;
    fireEvent.click(screen.getByRole("button", { name: "티켓 선물 요청" }));
    expect(refund.disabled).toBe(true);
    fireEvent.click(refund);
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(paymentCancelApiMock).not.toHaveBeenCalled();
    await act(async () => { finish(createTicket({ giftStatus: "PENDING", qrToken: null })); });
  });

  it("hides old QR during focus revalidation and applies cancellation from another window", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(createTicket());
    let finish!: (value: unknown) => void;
    getMyTicketApiMock.mockReturnValueOnce(new Promise((resolve) => { finish = resolve; }));
    renderPage("/tickets/tk_1");
    expect(await screen.findByRole("img", { name: /QR/ })).toBeTruthy();
    fireEvent.focus(window);
    expect(screen.queryByRole("img", { name: /QR/ })).toBeNull();
    await act(async () => { finish(createTicket({ status: "CANCELLED", qrToken: null })); });
    expect(getMyTicketApiMock).toHaveBeenCalledTimes(2);
    expect(screen.queryByRole("img", { name: /QR/ })).toBeNull();
    expect(screen.getByText(/취소\/환불 처리된 티켓/)).toBeTruthy();
  });

  it("submits ticket gift request and shows completion notice", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(createTicket({
      ticketNumber: "tk_4",
      paymentRequestId: "pay_4",
      seatId: 104,
      seatNumber: 15,
    }));
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });
    giftTicketApiMock.mockResolvedValueOnce(createTicket({
      ticketNumber: "tk_4",
      paymentRequestId: "pay_4",
      seatId: 104,
      seatNumber: 15,
      gifted: false,
      giftedFromUserId: 10,
      giftedToUserId: 20,
      giftStatus: "PENDING",
      giftRequestedAt: "2026-05-10T18:25:00+09:00",
      giftExpiresAt: "2026-05-11T18:25:00+09:00",
      giftMessage: "즐겁게 보고 와!",
      qrToken: null,
      canRevokeGift: true,
    }));

    renderPage("/tickets/tk_4");

    await waitFor(() => {
      expect(screen.getByLabelText("받는 사용자 이메일")).toBeTruthy();
    });

    fireEvent.change(screen.getByLabelText("받는 사용자 이메일"), {
      target: { value: "friend@example.com" },
    });
    fireEvent.change(screen.getByLabelText("선물 메시지 (선택)"), {
      target: { value: "즐겁게 보고 와!" },
    });
    fireEvent.click(screen.getByRole("button", { name: "티켓 선물 요청" }));

    await waitFor(() => {
      expect(giftTicketApiMock).toHaveBeenCalledWith("tk_4", {
        recipientEmail: "friend@example.com",
        message: "즐겁게 보고 와!",
      });
    });
    expect(screen.getByText("티켓 선물 요청을 보냈습니다. 받는 사용자가 수락하면 소유권이 이동합니다.")).toBeTruthy();
  });

  it("accepts pending ticket gift and renders qr token", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(
      createTicket({
        ticketNumber: "tk_gift_pending",
        paymentRequestId: "pay_gift_pending",
        giftedFromUserId: 10,
        giftedToUserId: 20,
        giftStatus: "PENDING",
        giftRequestedAt: "2026-05-10T18:25:00+09:00",
        giftExpiresAt: "2026-05-11T18:25:00+09:00",
        canAcceptGift: true,
        canDeclineGift: true,
        qrToken: null,
      })
    );
    acceptTicketGiftApiMock.mockResolvedValueOnce(
      createTicket({
        ticketNumber: "tk_gift_pending",
        paymentRequestId: "pay_gift_pending",
        gifted: true,
        giftedFromUserId: 10,
        giftedToUserId: 20,
        giftStatus: "ACCEPTED",
        giftRequestedAt: "2026-05-10T18:25:00+09:00",
        giftRespondedAt: "2026-05-10T18:26:00+09:00",
        giftedAt: "2026-05-10T18:26:00+09:00",
        qrToken: "accepted-qr-token",
      })
    );

    renderPage("/tickets/tk_gift_pending");

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "선물 수락" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "선물 수락" }));

    await waitFor(() => {
      expect(acceptTicketGiftApiMock).toHaveBeenCalledWith("tk_gift_pending");
    });
    expect(screen.getByText("티켓 선물을 수락했습니다. 이제 입장 QR을 사용할 수 있습니다.")).toBeTruthy();
    expect(screen.getByRole("img", { name: "모바일 입장 QR 코드" })).toBeTruthy();
    expect(screen.queryByDisplayValue("accepted-qr-token")).toBeNull();
  });

  it("revokes pending sent ticket gift", async () => {
    getMyTicketApiMock.mockResolvedValueOnce(
      createTicket({
        ticketNumber: "tk_gift_sent",
        paymentRequestId: "pay_gift_sent",
        giftedFromUserId: 10,
        giftedToUserId: 20,
        giftStatus: "PENDING",
        giftRequestedAt: "2026-05-10T18:25:00+09:00",
        giftExpiresAt: "2026-05-11T18:25:00+09:00",
        canRevokeGift: true,
      })
    );
    revokeTicketGiftApiMock.mockResolvedValueOnce(
      createTicket({
        ticketNumber: "tk_gift_sent",
        paymentRequestId: "pay_gift_sent",
        giftedFromUserId: 10,
        giftedToUserId: 20,
        giftStatus: "REVOKED",
        giftRequestedAt: "2026-05-10T18:25:00+09:00",
        giftRespondedAt: "2026-05-10T18:26:00+09:00",
      })
    );

    renderPage("/tickets/tk_gift_sent");

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "선물 회수" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "선물 회수" }));

    await waitFor(() => {
      expect(revokeTicketGiftApiMock).toHaveBeenCalledWith("tk_gift_sent");
    });
    expect(screen.getByText("티켓 선물 요청을 회수했습니다.")).toBeTruthy();
  });
});
