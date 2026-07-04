import { afterEach, describe, expect, it, vi } from "vitest";
import {
  getSeatSelectionReentryWindowPath,
  getSeatSelectionWindowPath,
  openSeatSelectionWindow,
} from "./open-seat-selection-window";

describe("openSeatSelectionWindow", () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("builds the dedicated seat window path", () => {
    expect(getSeatSelectionWindowPath(7)).toBe("/seat-window/games/7");
  });

  it("builds the explicit reentry path for seat selection buttons", () => {
    expect(getSeatSelectionReentryWindowPath(7)).toBe("/seat-window/games/7?reenter=1");
  });

  it("opens seat selection in a named window", () => {
    const openSpy = vi.spyOn(window, "open").mockReturnValue({} as Window);

    openSeatSelectionWindow(7);

    expect(openSpy).toHaveBeenCalledWith(
      "/seat-window/games/7?reenter=1",
      "ticket-war-seat-7",
      expect.stringContaining("width=1280")
    );
  });
});
