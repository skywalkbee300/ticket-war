import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter, useLocation } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { useSeatSelectionEntry } from "./use-seat-selection-entry";

const auth = vi.hoisted(() => ({ isAuthenticated: false }));
vi.mock("@/features/auth/model", () => ({ useAuth: () => auth }));

function Probe() {
  const { enterSeats } = useSeatSelectionEntry();
  const location = useLocation();
  return <><button onClick={() => enterSeats(7)}>좌석 선택</button><output data-testid="path">{location.pathname}</output><output data-testid="state">{JSON.stringify(location.state)}</output></>;
}

describe("useSeatSelectionEntry", () => {
  beforeEach(() => { auth.isAuthenticated = false; });
  afterEach(() => vi.restoreAllMocks());

  it("logs in in the current window without opening a popup and remembers the team URL", () => {
    const open = vi.spyOn(window, "open").mockReturnValue({} as Window);
    render(<MemoryRouter initialEntries={["/sports?homeTeam=LG"]}><Probe /></MemoryRouter>);
    fireEvent.click(screen.getByRole("button", { name: "좌석 선택" }));
    expect(screen.getByTestId("path").textContent).toBe("/login");
    expect(JSON.parse(screen.getByTestId("state").textContent ?? "{}")).toMatchObject({ from: "/sports?homeTeam=LG", bookingGameId: 7 });
    expect(open).not.toHaveBeenCalled();
  });

  it("opens only the dedicated seat window for an authenticated click", () => {
    auth.isAuthenticated = true;
    const open = vi.spyOn(window, "open").mockReturnValue({} as Window);
    render(<MemoryRouter initialEntries={["/sports?homeTeam=LG"]}><Probe /></MemoryRouter>);
    fireEvent.click(screen.getByRole("button", { name: "좌석 선택" }));
    expect(open).toHaveBeenCalledWith("/seat-window/games/7?reenter=1", "ticket-war-seat-7", expect.any(String));
    expect(screen.getByTestId("path").textContent).toBe("/sports");
  });
});
