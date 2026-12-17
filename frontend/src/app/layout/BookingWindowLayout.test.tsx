import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { BookingWindowLayout } from "./BookingWindowLayout";
import { bookingWindowGameId, trackBookingWindowHolds } from "@/features/seat/ui/booking-window";
import { storePendingCheckoutHoldReservationIds } from "@/features/payment/model/pending-checkout-holds";

const mocks = vi.hoisted(() => ({ seats: vi.fn(), release: vi.fn(), queue: vi.fn() }));
vi.mock("@/features/seat/api/seat-api", () => ({ getSeatsApi: mocks.seats, releaseHoldApi: mocks.release }));
vi.mock("@/features/queue/api/queue-api", () => ({ releaseQueueSessionApi: mocks.queue }));

function showLayout() {
  render(<MemoryRouter initialEntries={["/seat-window/games/7"]}><Routes>
    <Route element={<BookingWindowLayout />}><Route path="/seat-window/games/:gameId" element={<p>좌석 영역</p>} /></Route>
  </Routes></MemoryRouter>);
}

describe("BookingWindowLayout", () => {
  beforeEach(() => {
    vi.clearAllMocks(); window.sessionStorage.clear(); window.name = "ticket-war-seat-7";
    vi.stubGlobal("opener", { closed: false });
    vi.spyOn(window, "confirm").mockReturnValue(true);
    vi.spyOn(window, "close").mockImplementation(() => {});
    mocks.seats.mockResolvedValue({ seats: [{ heldByMe: true, holdReservationId: 10 }] });
    mocks.release.mockResolvedValue(undefined); mocks.queue.mockResolvedValue(undefined);
  });
  afterEach(() => { vi.restoreAllMocks(); vi.unstubAllGlobals(); window.name = ""; window.sessionStorage.clear(); });

  it("records the dedicated window and exposes no general navigation", async () => {
    showLayout();
    expect(screen.getByText(/예매 전용 창/)).toBeTruthy();
    expect(screen.queryByRole("link", { name: "홈" })).toBeNull();
    await waitFor(() => expect(bookingWindowGameId()).toBe(7));
  });

  it("deduplicates pending and visible holds and closes only after cleanup", async () => {
    storePendingCheckoutHoldReservationIds(7, [10]); showLayout();
    fireEvent.click(screen.getByRole("button", { name: "예매 종료" }));
    await waitFor(() => expect(window.close).toHaveBeenCalledOnce());
    expect(mocks.release).toHaveBeenCalledTimes(1);
    expect(mocks.release).toHaveBeenCalledWith(10);
    expect(mocks.queue).toHaveBeenCalledWith(7);
    expect(bookingWindowGameId()).toBeNull();
    expect(mocks.release.mock.invocationCallOrder[0]).toBeLessThan(mocks.queue.mock.invocationCallOrder[0]);
  });

  it("keeps the window and pending holds when release fails", async () => {
    storePendingCheckoutHoldReservationIds(7, [10]); mocks.release.mockRejectedValueOnce(new Error("offline"));
    showLayout(); fireEvent.click(screen.getByRole("button", { name: "예매 종료" }));
    expect(await screen.findByRole("alert")).toBeTruthy();
    expect(window.close).not.toHaveBeenCalled(); expect(bookingWindowGameId()).toBe(7);
    expect(window.sessionStorage.getItem("ticket-war:pending-checkout-holds:7")).not.toBeNull();
  });
  it("releases newly held seats even before the read snapshot catches up", async () => {
    mocks.seats.mockResolvedValue({ seats: [] });
    trackBookingWindowHolds(7, [12]); showLayout();
    fireEvent.click(screen.getByRole("button", { name: "예매 종료" }));
    await waitFor(() => expect(window.close).toHaveBeenCalledOnce());
    expect(mocks.release).toHaveBeenCalledWith(12);
  });

  it("releases known holds despite lookup failure and offers an explicit close fallback", async () => {
    storePendingCheckoutHoldReservationIds(7, [12]);
    mocks.seats.mockRejectedValue(new Error("offline"));
    showLayout();
    fireEvent.click(screen.getByRole("button", { name: "예매 종료" }));
    const close = await screen.findByRole("button", { name: "선점 자동 만료를 기다리고 창 닫기" });
    expect(mocks.release).toHaveBeenCalledWith(12);
    expect(mocks.queue).toHaveBeenCalledWith(7);
    expect(window.close).not.toHaveBeenCalled();
    fireEvent.click(close);
    expect(window.close).toHaveBeenCalledOnce();
  });
});
