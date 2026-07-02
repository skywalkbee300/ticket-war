import { render } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { vi } from "vitest";
import { SeatPage } from "@/pages/seat/SeatPage";
import type { SeatItem } from "@/features/seat/model/types";

export const getSeatsApiMock = vi.fn();
export const holdSeatBatchApiMock = vi.fn();
export const releaseHoldApiMock = vi.fn();
export const issueQueueTokenApiMock = vi.fn();
export const getQueueStatusApiMock = vi.fn();
export const releaseQueueSessionApiMock = vi.fn();
export const releaseQueueSessionOnPageExitApiMock = vi.fn();
export const paymentBatchEntryApiMock = vi.fn();
export const paymentCheckoutPrepareApiMock = vi.fn();
export const paymentBatchCancelApiMock = vi.fn();
export const getRefundablePaymentsApiMock = vi.fn();

vi.mock("@/features/seat/api/seat-api", () => ({
  getSeatsApi: (...args: unknown[]) => getSeatsApiMock(...args),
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
  useSeatEvents: () => ({ connected: true }),
}));

export function resetSeatPageTestMocks() {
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
}

export function renderSeatPageForTest() {
  return render(
    <MemoryRouter initialEntries={["/games/1/seats"]}>
      <Routes>
        <Route path="/games/:gameId/seats" element={<SeatPage />} />
        <Route path="/payments/checkout/sandbox" element={<div>샌드박스 결제창 화면</div>} />
      </Routes>
    </MemoryRouter>
  );
}

export function createAvailableSeat(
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

export function createHeldSeat(overrides: Partial<SeatItem> = {}): SeatItem {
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
    ...overrides,
  };
}

export function createQueueResponse(token = "queue-token-1", queuePosition = 0) {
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
