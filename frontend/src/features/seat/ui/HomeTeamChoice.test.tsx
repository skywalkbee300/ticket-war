import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { HomeTeamChoice } from "./HomeTeamChoice";
import { getKboTeamLogo } from "../model/kbo-teams";

describe("HomeTeamChoice", () => {
  it("keeps a single team name and selected state accessible alongside its logo", () => {
    const select = vi.fn();
    const { container } = render(<HomeTeamChoice team="LG 트윈스" selected onSelect={select} />);
    const button = screen.getByRole("button", { name: "LG 트윈스" });
    expect(button.getAttribute("aria-pressed")).toBe("true");
    expect(container.querySelector("img")?.getAttribute("src")).toBe("/team-logos/lg.png");
    expect(container.querySelector("img")?.getAttribute("alt")).toBe("");
    fireEvent.click(button);
    expect(select).toHaveBeenCalledOnce();
  });

  it("retains the name and action if a logo fails to load", () => {
    const select = vi.fn();
    const { container } = render(<HomeTeamChoice team="두산 베어스" selected={false} onSelect={select} />);
    fireEvent.error(container.querySelector("img")!);
    expect(container.querySelector("img")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "두산 베어스" }));
    expect(select).toHaveBeenCalledOnce();
  });

  it("supports abbreviated names without inventing logos for unknown teams", () => {
    expect(getKboTeamLogo("두산")).toBe("/team-logos/ob.png");
    expect(getKboTeamLogo("KT WIZ")).toBe("/team-logos/kt.png");
    expect(getKboTeamLogo("Simulation Bears")).toBeNull();
    render(<HomeTeamChoice team="새 구단" selected={false} onSelect={() => {}} />);
    expect(screen.getByRole("button", { name: "새 구단" })).toBeTruthy();
  });
});
