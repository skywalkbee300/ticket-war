import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router";
import { BookingLink } from "./BookingLink";
import { markBookingWindow } from "./booking-window";

afterEach(() => { window.sessionStorage.clear(); vi.restoreAllMocks(); vi.unstubAllGlobals(); });
describe("BookingLink", () => {
  it("returns to the dedicated seat window rather than the general page", () => {
    markBookingWindow(7);
    render(<MemoryRouter><BookingLink to="/games/7/seats?reenter=1">이전 단계</BookingLink></MemoryRouter>);
    expect(screen.getByRole("link").getAttribute("href")).toBe("/seat-window/games/7?reenter=1");
  });
  it("opens ticket history in a same-origin opener", () => {
    markBookingWindow(7); const assign = vi.fn(), focus = vi.fn();
    vi.stubGlobal("opener", { closed: false, location: { origin: window.location.origin, assign }, focus });
    render(<MemoryRouter><BookingLink to="/tickets">내 티켓</BookingLink></MemoryRouter>);
    fireEvent.click(screen.getByRole("link"));
    expect(assign).toHaveBeenCalledWith(new URL("/tickets", window.location.origin).href);
    expect(focus).toHaveBeenCalledOnce();
  });
  it("uses a separate normal window when there is no opener", () => {
    markBookingWindow(7); vi.stubGlobal("opener", null);
    render(<MemoryRouter><BookingLink to="/bookings">내 예매</BookingLink></MemoryRouter>);
    const link = screen.getByRole("link");
    expect(link.getAttribute("target")).toBe("_blank");
    expect(link.getAttribute("rel")).toContain("noopener");
    fireEvent.click(link);
    expect(screen.getByRole("link", { name: "현재 창에서 보기" }).getAttribute("target")).toBe("_self");
  });
  it("preserves modified clicks instead of redirecting the opener", () => {
    markBookingWindow(7); const assign = vi.fn();
    vi.stubGlobal("opener", { closed: false, location: { origin: window.location.origin, assign }, focus: vi.fn() });
    render(<MemoryRouter><BookingLink to="/tickets">내 티켓</BookingLink></MemoryRouter>);
    fireEvent.click(screen.getByRole("link"), { ctrlKey: true });
    fireEvent.click(screen.getByRole("link"), { metaKey: true });
    expect(assign).not.toHaveBeenCalled();
  });
});
