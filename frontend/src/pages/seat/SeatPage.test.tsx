import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { SeatPage } from "./SeatPage";
import { ApiError } from "@/shared/api/errors";
import {
  readCheckoutSummary,
  storeCheckoutResult,
} from "@/features/payment/model/checkout-result-storage";
import { storePendingCheckoutHoldReservationIds } from "@/features/payment/model/pending-checkout-holds";
import { storeCheckoutDraft } from "@/features/payment/model/checkout-draft";
import type { SeatItem } from "@/features/seat/model/types";

const getSeatsApiMock = vi.fn();
const getOwnedHoldApiMock = vi.fn();
const holdSeatBatchApiMock = vi.fn();
const releaseHoldApiMock = vi.fn();
const issueQueueTokenApiMock = vi.fn();
const getQueueStatusApiMock = vi.fn();
const releaseQueueSessionApiMock = vi.fn();
const releaseQueueSessionOnPageExitApiMock = vi.fn();
const paymentBatchEntryApiMock = vi.fn();
const paymentCheckoutPrepareApiMock = vi.fn();
const paymentBatchCancelApiMock = vi.fn();
const getRefundablePaymentsApiMock = vi.fn();
vi.mock("@/features/coupon/api", () => ({
  getDiscountPolicies: () => Promise.resolve({ policies: [] }),
  quoteCoupon: ({ reservationIds }: { reservationIds: number[] }) => Promise.resolve({ items: reservationIds.map(reservationId=>({ reservationId,amount:120000 })),totalAmount:reservationIds.length*120000,discountAmount:0,requiresProof:false }),
}));
vi.mock("@/features/coupon/CouponWallet", () => ({
  CouponPicker: ({value,onChange}:{value:string;onChange:(value:string)=>void}) => <label>쿠폰/프로모션 코드<input value={value} onChange={event=>onChange(event.target.value)}/></label>,
}));

const seatEventsMockState = vi.hoisted(() => ({
  options: null as null | Record<string, unknown>,
}));

vi.mock("@/features/seat/api/seat-api", () => ({
  getSeatsApi: (...args: unknown[]) => getSeatsApiMock(...args),
  getOwnedHoldApi: (...args: unknown[]) => getOwnedHoldApiMock(...args),
  holdSeatBatchApi: (...args: unknown[]) => holdSeatBatchApiMock(...args),
  releaseHoldApi: (...args: unknown[]) => releaseHoldApiMock(...args),
}));

vi.mock("@/features/queue/api/queue-api", () => ({
  issueQueueTokenApi: (...args: unknown[]) => issueQueueTokenApiMock(...args),
  getQueueStatusApi: (...args: unknown[]) => getQueueStatusApiMock(...args),
  releaseQueueSessionApi: (...args: unknown[]) => releaseQueueSessionApiMock(...args),
  releaseQueueSessionOnPageExitApi: (...args: unknown[]) =>
    releaseQueueSessionOnPageExitApiMock(...args),
}));

vi.mock("@/features/payment/api/payment-api", () => ({
  getRefundablePaymentsApi: (...args: unknown[]) => getRefundablePaymentsApiMock(...args),
  paymentBatchEntryApi: (...args: unknown[]) => paymentBatchEntryApiMock(...args),
  paymentCheckoutPrepareApi: (...args: unknown[]) => paymentCheckoutPrepareApiMock(...args),
  paymentBatchCancelApi: (...args: unknown[]) => paymentBatchCancelApiMock(...args),
}));

vi.mock("@/features/seat/model/use-seat-events", () => ({
  useSeatEvents: (options: Record<string, unknown>) => {
    seatEventsMockState.options = options;
    return { connected: true };
  },
}));

vi.mock("@/features/security/CaptchaChallenge", () => ({
  CaptchaChallenge: ({ onChange }: { onChange: (token: string) => void }) => (
    <button type="button" onClick={() => onChange("verified-captcha-token")}>
      테스트 캡챠 인증 완료
    </button>
  ),
}));

function renderSeatPage(initialEntry = "/games/1/seats") {
  render(
    <MemoryRouter
      initialEntries={[initialEntry]}
    >
      <Routes>
        <Route path="/games/:gameId/seats" element={<SeatPage />} />
        <Route path="/seat-window/games/:gameId" element={<SeatPage />} />
        <Route path="/payments/checkout/sandbox" element={<div>샌드박스 결제창 화면</div>} />
      </Routes>
    </MemoryRouter>
  );
}

function createHeldSeat(): SeatItem {
  return {
    seatId: 101,
    section: "A",
    rowLabel: "1",
    seatNumber: 1,
    grade: "VIP",
    price: 120000,
    status: "HELD",
    heldByMe: true,
    holdReservationId: 9001,
    holdExpiresAt: "2099-01-01T00:00:00.000Z",
  };
}

function createAvailableSeat(
  seatId: number,
  seatNumber: number,
  overrides: Partial<SeatItem> = {}
): SeatItem {
  return {
    seatId,
    section: "A",
    rowLabel: "1",
    seatNumber,
    grade: "VIP",
    price: 120000,
    status: "AVAILABLE",
    heldByMe: false,
    holdReservationId: null,
    holdExpiresAt: null,
    ...overrides,
  };
}

function createQueueResponse(token = "queue-token-1", queuePosition = 0) {
  return {
    queueToken: token,
    gameId: 1,
    expiresAt: "2099-01-01T00:00:00.000Z",
    activePermits: queuePosition > 0 ? 300 : 1,
    maxConcurrentPermits: 300,
    queuePosition,
    estimatedWaitSeconds: queuePosition > 0 ? 15 : 0,
    tokenHeaderName: "X-Queue-Token",
  };
}

describe("SeatPage", () => {
  it("restores held seats from the reservation owner after refresh without queue reentry", async () => {
    const deadline = new Date(Date.now() + 300000).toISOString();
    window.sessionStorage.setItem("ticket-war:payment-deadline:1", deadline);
    window.sessionStorage.setItem("ticket-war:booking-window-game:holds:1", "[9001]");
    getSeatsApiMock.mockResolvedValue({ gameId: 1, seats: [createAvailableSeat(101, 11)] });
    getOwnedHoldApiMock.mockResolvedValue({ reservationId: 9001, seatId: 101, gameId: 1,
      seatStatus: "HELD", holdExpiresAt: deadline, price: 120000, ticketType: "ADULT", deliveryMethod: "MOBILE_QR" });
    renderSeatPage();
    expect(await screen.findByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeTruthy();
    expect(screen.getByRole("timer", { name: "결제 가능 시간" })).toBeTruthy();
    expect(screen.queryByText("좌석 선택 가능 시간")).toBeNull();
    expect(issueQueueTokenApiMock).not.toHaveBeenCalled();
    expect(window.sessionStorage.getItem("ticket-war:payment-deadline:1")).toBe(deadline);
  });

  it("restores ticket, coupon, delivery, payment choice and stage on refresh", async () => {
    const deadline = new Date(Date.now() + 300000).toISOString();
    window.sessionStorage.setItem("ticket-war:payment-deadline:1", deadline);
    window.sessionStorage.setItem("ticket-war:booking-window-game:holds:1", "[9001]");
    storeCheckoutDraft(1, { deadline, ticketType: "YOUTH", promotionCode: "DRAFT-CODE",
      deliveryMethod: "PAPER_PICKUP", paymentMethodType: "EASY_PAY", step: "DELIVERY" });
    getSeatsApiMock.mockResolvedValue({ gameId: 1, seats: [createAvailableSeat(101, 11)] });
    getOwnedHoldApiMock.mockResolvedValue({ reservationId: 9001, seatId: 101, gameId: 1,
      seatStatus: "HELD", holdExpiresAt: deadline, price: 120000, ticketType: "ADULT", deliveryMethod: "MOBILE_QR" });
    renderSeatPage();
    expect(await screen.findByRole("heading", { name: "수령 방법과 결제 확인" })).toBeTruthy();
    expect((screen.getByLabelText("티켓 수령 방식") as HTMLSelectElement).value).toBe("PAPER_PICKUP");
    expect(screen.queryByLabelText("결제수단")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "이전단계" }));
    expect((screen.getByLabelText("권종") as HTMLSelectElement).value).toBe("YOUTH");
    expect((screen.getByLabelText("쿠폰/프로모션 코드") as HTMLInputElement).value).toBe("DRAFT-CODE");
    expect(issueQueueTokenApiMock).not.toHaveBeenCalled();
    expect(window.sessionStorage.getItem("ticket-war:payment-deadline:1")).toBe(deadline);
  });

  beforeEach(() => {
    vi.restoreAllMocks();
    window.sessionStorage.clear();
    getSeatsApiMock.mockReset();
    holdSeatBatchApiMock.mockReset();
    releaseHoldApiMock.mockReset();
    issueQueueTokenApiMock.mockReset();
    getQueueStatusApiMock.mockReset();
    releaseQueueSessionApiMock.mockReset();
    releaseQueueSessionOnPageExitApiMock.mockReset();
    paymentBatchEntryApiMock.mockReset();
    paymentCheckoutPrepareApiMock.mockReset();
    paymentBatchCancelApiMock.mockReset();
    getRefundablePaymentsApiMock.mockReset();
    getRefundablePaymentsApiMock.mockResolvedValue({ payments: [] });
    getQueueStatusApiMock.mockResolvedValue({
      gameId: 1,
      activePermits: 0,
      maxConcurrentPermits: 300,
      availablePermits: 300,
      queuePosition: 0,
      estimatedWaitSeconds: 0,
      tokenHeaderName: "X-Queue-Token",
    });
    issueQueueTokenApiMock.mockResolvedValue(createQueueResponse());
    releaseQueueSessionApiMock.mockResolvedValue(undefined);
    seatEventsMockState.options = null;
  });

  it("renders admitted seat page without queue debug controls", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(getSeatsApiMock).toHaveBeenCalledWith(1);
    });
    expect(screen.getByText("좌석 선택")).toBeTruthy();
    expect(screen.queryByText(/순번 0 · 예상 대기 0초/)).toBeNull();
    expect(screen.queryByRole("button", { name: "대기열 상태 새로고침" })).toBeNull();
    expect(screen.queryByRole("button", { name: "좌석 새로고침" })).toBeNull();
    expect(screen.queryByText("결제 옵션 확인")).toBeNull();
    expect(screen.queryByLabelText("권종")).toBeNull();
  });

  it("shows the captcha requirement and retries admission with the verified token", async () => {
    getSeatsApiMock.mockResolvedValue({
      gameId: 1, cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createAvailableSeat(101, 11)],
    });
    issueQueueTokenApiMock.mockRejectedValueOnce(
      new ApiError(429, "보안 인증이 필요합니다.", { code: "CAPTCHA_REQUIRED" })
    );
    renderSeatPage();
    await waitFor(() => expect(screen.getByText("입장 전 보안 확인")).toBeTruthy());
    expect(holdSeatBatchApiMock).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("button", { name: "테스트 캡챠 인증 완료" }));
    await waitFor(() => expect(issueQueueTokenApiMock).toHaveBeenCalledWith(
      { gameId: 1 }, { captchaToken: "verified-captcha-token" }
    ));
    await waitFor(() => expect(screen.queryByText("입장 전 보안 확인")).toBeNull());
    expect(paymentBatchEntryApiMock).not.toHaveBeenCalled();
  });

  it("resyncs seats and queue status after websocket reconnect", async () => {
    getSeatsApiMock
      .mockResolvedValueOnce({
        gameId: 1,
        cancellationDeadlineMinutesBeforeGame: 30,
        seats: [createAvailableSeat(101, 11)],
      })
      .mockResolvedValueOnce({
        gameId: 1,
        cancellationDeadlineMinutesBeforeGame: 30,
        seats: [createAvailableSeat(102, 12)],
      });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "11" })).toBeTruthy();
    });

    act(() => {
      (seatEventsMockState.options?.onReconnect as (() => void) | undefined)?.();
    });

    await waitFor(() => {
      expect(getSeatsApiMock).toHaveBeenCalledTimes(2);
    });
    expect(getQueueStatusApiMock).toHaveBeenCalled();
    expect(screen.queryByText(/재연결 후 좌석 스냅샷 동기화 중/)).toBeNull();
  });

  it("keeps admitted queue session on pagehide so refresh does not reset the timer", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createAvailableSeat(101, 11)],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "11" })).toBeTruthy();
    });
    await waitFor(() => {
      expect(screen.getByText(/10분 00초/)).toBeTruthy();
    });
    act(() => {
      window.dispatchEvent(new Event("pagehide"));
      window.dispatchEvent(new Event("pagehide"));
    });

    expect(releaseQueueSessionOnPageExitApiMock).not.toHaveBeenCalled();
    expect(window.sessionStorage.getItem("ticket-war:seat-room-expires-at:1")).toBe(
      "2099-01-01T00:00:00.000Z"
    );
  });

  it("re-enters the queue when the seat selection button opens an existing seat window", async () => {
    window.sessionStorage.setItem("ticket-war:seat-room-expires-at:1", "2098-01-01T00:00:00.000Z");
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createAvailableSeat(101, 11)],
    });

    renderSeatPage("/seat-window/games/1?reenter=1");

    await waitFor(() => {
      expect(releaseQueueSessionApiMock).toHaveBeenCalledWith(1);
    });
    await waitFor(() => {
      expect(issueQueueTokenApiMock).toHaveBeenCalledWith(
        { gameId: 1 },
        { captchaToken: undefined }
      );
    });
    expect(releaseQueueSessionApiMock.mock.invocationCallOrder[0]).toBeLessThan(
      issueQueueTokenApiMock.mock.invocationCallOrder[0]
    );
    expect(window.sessionStorage.getItem("ticket-war:seat-room-expires-at:1")).toBe(
      "2099-01-01T00:00:00.000Z"
    );
    expect(screen.queryByText("선택 좌석")).toBeNull();
    expect(screen.queryByText("결제 옵션 확인")).toBeNull();
    expect(await screen.findByRole("button", { name: "11" })).toBeTruthy();
  });

  it("re-enters the queue after releasing held seats to choose seats again", async () => {
    releaseHoldApiMock.mockResolvedValue(undefined);
    getSeatsApiMock
      .mockResolvedValueOnce({
        gameId: 1,
        cancellationDeadlineMinutesBeforeGame: 30,
        seats: [createHeldSeat()],
      })
      .mockResolvedValueOnce({
        gameId: 1,
        cancellationDeadlineMinutesBeforeGame: 30,
        seats: [createAvailableSeat(101, 11)],
      });

    renderSeatPage("/seat-window/games/1");

    expect(await screen.findByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "이전단계" }));

    await waitFor(() => {
      expect(releaseHoldApiMock).toHaveBeenCalledWith(9001);
    });
    await waitFor(() => {
      expect(releaseQueueSessionApiMock).toHaveBeenCalledWith(1);
    });
    expect(releaseHoldApiMock.mock.invocationCallOrder[0]).toBeLessThan(
      releaseQueueSessionApiMock.mock.invocationCallOrder[0]
    );
    await waitFor(() => {
      expect(issueQueueTokenApiMock).toHaveBeenCalledTimes(2);
    });
    expect(await screen.findByRole("button", { name: "11" })).toBeTruthy();
  });

  it("shows only an expired message when stored seat room time is over", async () => {
    window.sessionStorage.setItem("ticket-war:seat-room-expires-at:1", "2000-01-01T00:00:00.000Z");

    renderSeatPage();

    expect(await screen.findByText("좌석 선택 시간이 만료되었습니다")).toBeTruthy();
    expect(screen.getByRole("button", { name: "나가기" })).toBeTruthy();
    expect(screen.queryByText("좌석 선택")).toBeNull();
    expect(getSeatsApiMock).not.toHaveBeenCalled();
  });

  it("releases pending checkout holds when user returns from checkout page", async () => {
    storePendingCheckoutHoldReservationIds(1, [9001, 9002]);
    releaseHoldApiMock.mockResolvedValue(undefined);
    getSeatsApiMock.mockResolvedValue({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(releaseHoldApiMock).toHaveBeenCalledWith(9001);
      expect(releaseHoldApiMock).toHaveBeenCalledWith(9002);
    });
    expect(
      await screen.findByText("결제창에서 돌아와 선점 좌석을 해제했습니다.")
    ).toBeTruthy();
  });

  it("preserves pending holds on an explicit option review return", async () => {
    const deadline = new Date(Date.now() + 240000).toISOString();
    window.sessionStorage.setItem("ticket-war:payment-deadline:1", deadline);
    window.sessionStorage.setItem("ticket-war:booking-window-game:holds:1", "[9001]");
    storePendingCheckoutHoldReservationIds(1, [9001]);
    storeCheckoutDraft(1, { deadline, ticketType: "YOUTH", promotionCode: "OPENING10", deliveryMethod: "PAPER_PICKUP", paymentMethodType: "CARD", step: "DISCOUNT" });
    getSeatsApiMock.mockResolvedValue({ gameId: 1, seats: [createAvailableSeat(101, 11)] });
    getOwnedHoldApiMock.mockResolvedValue({ reservationId: 9001, seatId: 101, gameId: 1, seatStatus: "HELD", holdExpiresAt: deadline, price: 120000, ticketType: "ADULT", deliveryMethod: "MOBILE_QR" });
    renderSeatPage("/games/1/seats?review=1");
    expect(await screen.findByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeTruthy();
    expect((screen.getByLabelText("권종") as HTMLSelectElement).value).toBe("YOUTH");
    expect(releaseHoldApiMock).not.toHaveBeenCalled();
    expect(issueQueueTokenApiMock).not.toHaveBeenCalled();
    expect(window.sessionStorage.getItem("ticket-war:payment-deadline:1")).toBe(deadline);
  });

  it("shows waiting room without manual queue refresh while waiting", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [],
    });
    issueQueueTokenApiMock.mockResolvedValue(createQueueResponse("queue-token-wait", 3));

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByText("입장 순서를 기다리고 있습니다")).toBeTruthy();
    });
    expect(screen.getByText("3")).toBeTruthy();
    expect(screen.getByText("15초")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "대기열 상태 새로고침" })).toBeNull();
    expect(screen.queryByRole("button", { name: "대기열 재진입" })).toBeNull();
  });

  it.each([false, true])("holds selected seats and enters checkout even if summary storage is blocked: %s", async (storageBlocked) => {
    const originalSetItem = Storage.prototype.setItem;
    if (storageBlocked) {
      sessionStorage.setItem("ticket-war:last-payment-checkout-summary", "stale-summary");
      vi.spyOn(Storage.prototype, "setItem").mockImplementation(function (this: Storage, key: string, value: string) {
        if (key === "ticket-war:last-payment-checkout-summary") throw new DOMException("blocked", "QuotaExceededError");
        originalSetItem.call(this, key, value);
      });
    }
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createAvailableSeat(101, 11), createAvailableSeat(102, 12)],
    });
    issueQueueTokenApiMock.mockResolvedValue(createQueueResponse("queue-token-1"));
    holdSeatBatchApiMock.mockResolvedValueOnce({
      gameId: 1,
      holds: [
        {
          reservationId: 9001,
          gameId: 1,
          seatId: 101,
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
        {
          reservationId: 9002,
          gameId: 1,
          seatId: 102,
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
      ],
    });
    paymentBatchEntryApiMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "pay-1",
          reservationId: 9001,
          seatId: 101,
          paymentStatus: "READY",
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
        {
          paymentRequestId: "pay-2",
          reservationId: 9002,
          seatId: 102,
          paymentStatus: "READY",
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
      ],
    });
    paymentCheckoutPrepareApiMock.mockResolvedValueOnce({
      checkoutToken: "checkout-token-1",
      expiresAt: "2099-01-01T00:00:00.000Z",
      provider: "TICKET_WAR_SANDBOX",
      checkoutUrl:
        "/payments/checkout/sandbox?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      callbackUrl:
        "/payments/checkout?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      paymentRequestCount: 2,
      totalAmount: 200000,
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "11" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "11" }));
    fireEvent.click(screen.getByRole("button", { name: "12" }));
    expect(screen.queryByText("결제 옵션 확인")).toBeNull();
    expect(screen.queryByLabelText("권종")).toBeNull();
    expect(screen.getByText(/다음 단계를 누르면 좌석을 먼저 선점한 뒤 권종\/할인 단계로 이동합니다/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "다음 단계 (2석)" }));

    await waitFor(() => {
      expect(holdSeatBatchApiMock).toHaveBeenCalledWith(
        {
          gameId: 1,
          seatIds: [101, 102],
          ticketType: "ADULT",
          promotionCode: null,
          deliveryMethod: "MOBILE_QR",
        },
        { queueToken: "queue-token-1" }
      );
    });
    expect(paymentBatchEntryApiMock).not.toHaveBeenCalled();
    expect(screen.getByText(/선택 좌석 2석을 선점했습니다/)).toBeTruthy();
    expect(screen.getByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeTruthy();
    expect(screen.queryByText(/ticket & discount/i)).toBeNull();

    fireEvent.change(screen.getByLabelText("권종"), { target: { value: "YOUTH" } });
    fireEvent.change(screen.getByLabelText("쿠폰/프로모션 코드"), {
      target: { value: "opening10" },
    });
    fireEvent.click(screen.getByRole("button", { name: "다음단계" }));

    expect(screen.getByRole("heading", { name: "수령 방법과 결제 확인" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "권종·할인 수정" })).toBeNull();
    expect(screen.getByRole("button", { name: "이전단계" })).toBeTruthy();
    fireEvent.change(screen.getByLabelText("티켓 수령 방식"), {
      target: { value: "PAPER_PICKUP" },
    });
    expect(screen.queryByLabelText("결제수단")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "결제창으로 이동" }));

    expect(holdSeatBatchApiMock).toHaveBeenCalledTimes(1);
    await waitFor(() => {
      expect(paymentBatchEntryApiMock).toHaveBeenCalledWith({
        gameId: 1,
        items: [
          {
            seatId: 101,
            amount: 120000,
            idempotencyKey: "checkout-1-9001-101", reservationId: 9001,
            ticketType: "YOUTH",
            promotionCode: "OPENING10",
            deliveryMethod: "PAPER_PICKUP",
          },
          {
            seatId: 102,
            amount: 120000,
            idempotencyKey: "checkout-1-9002-102", reservationId: 9002,
            ticketType: "YOUTH",
            promotionCode: "OPENING10",
            deliveryMethod: "PAPER_PICKUP",
          },
        ],
      });
    });
    expect(paymentCheckoutPrepareApiMock).toHaveBeenCalledWith({
      gameId: 1,
      paymentRequestIds: ["pay-1", "pay-2"],
    });
    expect(releaseQueueSessionApiMock).toHaveBeenCalledWith(1, "queue-token-1");
    const checkoutSummary = readCheckoutSummary(1);
    if (storageBlocked) {
      expect(checkoutSummary).toBeNull();
      expect(sessionStorage.getItem("ticket-war:last-payment-checkout-summary")).toBeNull();
    } else {
      expect(checkoutSummary?.totalAmount).toBe(200000);
      expect(checkoutSummary?.seats.reduce((sum, seat) => sum + seat.price, 0)).toBe(200000);
    }
    await waitFor(() => {
      expect(screen.getByText("샌드박스 결제창 화면")).toBeTruthy();
    });
  });

  it("shows seats for the section selected from the remaining-seat list", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [
        createAvailableSeat(101, 11, {
          section: "A",
          grade: "VIP",
          price: 120000,
        }),
        createAvailableSeat(102, 12, {
          section: "B",
          grade: "R",
          price: 80000,
        }),
        createAvailableSeat(103, 13, {
          section: "A",
          grade: "VIP",
          price: 120000,
          status: "BOOKED",
        }),
      ],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "11" })).toBeTruthy();
    });
    expect(screen.getByText("선택 가능 1석 · 가격 120,000원 · 전체 2석")).toBeTruthy();
    expect(screen.queryByText("좌석맵 이용 팁")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "구역 선택 B 선택 가능 1석" }));

    expect(screen.queryByRole("button", { name: "11" })).toBeNull();
    expect(screen.getByRole("button", { name: "12" })).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "구역 선택 A 선택 가능 1석" }));

    expect(screen.getByRole("button", { name: "11" })).toBeTruthy();
    expect((screen.getByRole("button", { name: "13" }) as HTMLButtonElement).disabled).toBe(true);
  });

  it("shows a section selection prompt before rendering large seat maps", async () => {
    const firstBaseSeats = Array.from({ length: 45 }, (_, index) =>
      createAvailableSeat(1000 + index, index + 1, {
        section: "1루 스카이존 401구역",
        rowLabel: "A",
        grade: "S",
        price: 50000,
      })
    );
    const thirdBaseSeats = Array.from({ length: 45 }, (_, index) =>
      createAvailableSeat(2000 + index, index + 1, {
        section: "3루 스카이존 501구역",
        rowLabel: "A",
        grade: "S",
        price: 50000,
      })
    );
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [...firstBaseSeats, ...thirdBaseSeats],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByText("구역을 선택해 주세요")).toBeTruthy();
    });
    expect(screen.queryByRole("button", { name: "1" })).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "구역 선택 1루 스카이존 401구역 선택 가능 45석" }));

    expect(screen.getByRole("button", { name: "전체 구장 보기" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "1" })).toBeTruthy();
  });

  it("keeps operationally locked virtual stadium seats unselectable", async () => {
    const availableSeats = Array.from({ length: 82 }, (_, index) =>
      createAvailableSeat(3000 + index, index + 1, {
        section: "중앙 테이블석 101구역",
        rowLabel: "A",
        grade: "VIP",
        price: 180000,
        status: index === 1 ? "RESERVED" : "AVAILABLE",
      })
    );
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: availableSeats,
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByText("구역을 선택해 주세요")).toBeTruthy();
    });

    fireEvent.click(
      screen.getByRole("button", { name: "구역 선택 중앙 테이블석 101구역 선택 가능 81석" })
    );

    const reservedSeatButton = screen.getByRole("button", { name: "2" }) as HTMLButtonElement;
    expect(reservedSeatButton.disabled).toBe(true);
    expect(reservedSeatButton.title).toContain("예약석");
  });

  it("shows section price ranges without exposing advanced filter controls", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [
        createAvailableSeat(101, 11, { section: "A", price: 120000 }),
        createAvailableSeat(102, 12, { section: "A", price: 80000 }),
        createAvailableSeat(103, 13, { section: "B", price: 100000 }),
      ],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "11" })).toBeTruthy();
    });

    expect(screen.getByText("80,000원~120,000원")).toBeTruthy();
    expect(screen.queryByLabelText("가격 정렬")).toBeNull();
    expect(screen.queryByLabelText("최소 가격")).toBeNull();
    expect(screen.queryByLabelText("최대 가격")).toBeNull();
    expect(screen.queryByLabelText("선택 가능 좌석만")).toBeNull();
  });

  it("selects adjacent recommendation and updates selected summary", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [
        createAvailableSeat(101, 11, {
          section: "A",
          rowLabel: "1",
          price: 120000,
        }),
        createAvailableSeat(102, 12, {
          section: "A",
          rowLabel: "1",
          price: 120000,
        }),
        createAvailableSeat(103, 14, {
          section: "A",
          rowLabel: "1",
          price: 120000,
        }),
      ],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByText(/구역을 먼저 선택하면 해당 구역 안에서 연속 좌석을 추천합니다/)).toBeTruthy();
    });
    expect(screen.queryByText("A-1행 · 11번, 12번")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "구역 선택 A 선택 가능 3석" }));

    expect(screen.getByText("A-1행 · 11번, 12번")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: /추천 좌석 선택/ }));

    expect(screen.getByText("A-1-11, A-1-12")).toBeTruthy();
    expect(screen.getByText("예상 금액 240,000원")).toBeTruthy();
    expect(screen.getByRole("button", { name: "다음 단계 (2석)" })).toBeTruthy();
  });

  it("recommends adjacent seats within current filters", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [
        createAvailableSeat(101, 11, {
          section: "A",
          rowLabel: "1",
          price: 90000,
        }),
        createAvailableSeat(102, 12, {
          section: "A",
          rowLabel: "1",
          price: 90000,
        }),
        createAvailableSeat(201, 21, {
          section: "B",
          rowLabel: "1",
          price: 120000,
        }),
        createAvailableSeat(202, 22, {
          section: "B",
          rowLabel: "1",
          price: 120000,
        }),
      ],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByText(/구역을 먼저 선택하면 해당 구역 안에서 연속 좌석을 추천합니다/)).toBeTruthy();
    });
    expect(screen.queryByText("A-1행 · 11번, 12번")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "구역 선택 B 선택 가능 2석" }));

    expect(screen.queryByText("A-1행 · 11번, 12번")).toBeNull();
    expect(screen.getByText("B-1행 · 21번, 22번")).toBeTruthy();
  });

  it("shows conflict message when batch hold fails", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createAvailableSeat(201, 21), createAvailableSeat(202, 22)],
    });
    issueQueueTokenApiMock.mockResolvedValue(createQueueResponse("queue-token-2"));
    holdSeatBatchApiMock.mockRejectedValueOnce(
      new ApiError(409, "이미 다른 사용자가 선점한 좌석입니다.", {
        code: "RESERVATION_SEAT_ALREADY_HELD",
      })
    );

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "21" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "21" }));
    fireEvent.click(screen.getByRole("button", { name: "22" }));
    fireEvent.click(screen.getByRole("button", { name: "다음 단계 (2석)" }));

    await waitFor(() => {
      expect(screen.getByText("이미 다른 사용자가 선점한 좌석입니다. 다른 좌석을 선택해 주세요.")).toBeTruthy();
    });
  });

  it("moves to checkout page after payment entry", async () => {
    getSeatsApiMock.mockResolvedValue({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createHeldSeat()],
    });

    paymentBatchEntryApiMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "pay-1",
          reservationId: 9001,
          seatId: 101,
          paymentStatus: "READY",
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
      ],
    });
    paymentCheckoutPrepareApiMock.mockResolvedValueOnce({
      checkoutToken: "checkout-token-1",
      expiresAt: "2099-01-01T00:00:00.000Z",
      provider: "TICKET_WAR_SANDBOX",
      checkoutUrl:
        "/payments/checkout/sandbox?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      callbackUrl:
        "/payments/checkout?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      paymentRequestCount: 1,
      totalAmount: 120000,
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeTruthy();
    });
    expect(screen.getByText("예매정보")).toBeTruthy();
    expect(screen.getByText("A-1-1")).toBeTruthy();
    expect(screen.getAllByText("120,000원").length).toBeGreaterThan(0);

    fireEvent.click(screen.getByRole("button", { name: "다음단계" }));
    fireEvent.click(screen.getByRole("button", { name: "결제창으로 이동" }));

    await waitFor(() => {
      expect(paymentBatchEntryApiMock).toHaveBeenCalledTimes(1);
    });
    expect(paymentBatchEntryApiMock).toHaveBeenCalledWith({
      gameId: 1,
      items: [
        {
          seatId: 101,
          amount: 120000,
          idempotencyKey: "checkout-1-9001-101", reservationId: 9001,
          ticketType: "ADULT",
          promotionCode: null,
          deliveryMethod: "MOBILE_QR",
        },
      ],
    });
    expect(paymentCheckoutPrepareApiMock).toHaveBeenCalledWith({
      gameId: 1,
      paymentRequestIds: ["pay-1"],
    });
    expect(releaseQueueSessionApiMock).toHaveBeenCalledWith(1, "queue-token-1");
    await waitFor(() => {
      expect(screen.getByText("샌드박스 결제창 화면")).toBeTruthy();
    });
  });

  it("opens refund confirmation modal and syncs state after confirm", async () => {
    storeCheckoutResult({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 1,
      payments: [
        {
          paymentRequestId: "pay-1",
          seatId: 101,
          paymentStatus: "SUCCESS",
          reservationStatus: "CONFIRMED",
          seatStatus: "BOOKED",
          applied: true,
          ignoredReason: null,
        },
      ],
    });

    getSeatsApiMock
      .mockResolvedValueOnce({
        gameId: 1,
        cancellationDeadlineMinutesBeforeGame: 30,
        seats: [],
      })
      .mockResolvedValueOnce({
        gameId: 1,
        cancellationDeadlineMinutesBeforeGame: 30,
        seats: [],
      });
    getRefundablePaymentsApiMock.mockResolvedValue({
      payments: [
        {
          seatId: 101,
          paymentRequestId: "pay-1",
          gameId: 1,
          refundableUntil: "2099-01-01T00:00:00.000Z",
          respondedAt: "2026-04-05T00:00:00.000Z",
        },
      ],
    });

    paymentBatchCancelApiMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "pay-1",
          paymentStatus: "CANCELLED",
          reservationStatus: "CANCELLED",
          seatStatus: "AVAILABLE",
          respondedAt: "2026-04-05T00:00:00.000Z",
        },
      ],
    });

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByText(/최근 결제 완료 좌석 \(1석\)/)).toBeTruthy();
    });
    expect(screen.getByText("예매가 완료되었습니다")).toBeTruthy();
    expect(screen.getByRole("button", { name: "내 티켓 확인" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "마이 예매 확인" })).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "최근 결제 취소/환불" }));
    expect(screen.getByRole("dialog")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "취소/환불 진행" }));

    await waitFor(() => {
      expect(paymentBatchCancelApiMock).toHaveBeenCalledWith({
        paymentRequestIds: ["pay-1"],
        reason: "사용자 환불 요청",
      });
    });
    expect(
      screen.getByText(
        "환불 처리 완료 (1석)"
      )
    ).toBeTruthy();
  });

  it("shows deadline-passed message when refund is rejected", async () => {
    storeCheckoutResult({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 1,
      payments: [
        {
          paymentRequestId: "pay-2",
          seatId: 101,
          paymentStatus: "SUCCESS",
          reservationStatus: "CONFIRMED",
          seatStatus: "BOOKED",
          applied: true,
          ignoredReason: null,
        },
      ],
    });

    getSeatsApiMock.mockResolvedValue({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [],
    });
    getRefundablePaymentsApiMock.mockResolvedValue({
      payments: [
        {
          seatId: 101,
          paymentRequestId: "pay-2",
          gameId: 1,
          refundableUntil: "2099-01-01T00:00:00.000Z",
          respondedAt: "2026-04-05T00:00:00.000Z",
        },
      ],
    });

    paymentBatchCancelApiMock.mockRejectedValueOnce(
      new ApiError(409, "환불 가능 시간을 지나 취소할 수 없습니다.", {
        code: "PAYMENT_REFUND_DEADLINE_PASSED",
      })
    );

    renderSeatPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "최근 결제 취소/환불" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "최근 결제 취소/환불" }));
    fireEvent.click(screen.getByRole("button", { name: "취소/환불 진행" }));

    await waitFor(() => {
      expect(screen.getByText("환불 가능 시간을 지나 취소할 수 없습니다.")).toBeTruthy();
    });
  });
});
