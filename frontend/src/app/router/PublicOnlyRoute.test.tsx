import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { describe, expect, it, vi } from "vitest";
import { PublicOnlyRoute } from "./PublicOnlyRoute";

vi.mock("@/features/auth/model", () => ({ useAuth: () => ({ isAuthenticated: true, isInitializing: false }) }));

function Destination() {
  const location = useLocation();
  return <output>{location.pathname}{location.search}|{location.state?.bookingGameId}</output>;
}

describe("PublicOnlyRoute", () => {
  it("keeps the login destination when authentication unmounts the login page", () => {
    render(<MemoryRouter initialEntries={[{ pathname: "/login", state: { from: "/sports?homeTeam=LG", bookingGameId: 7 } }]}><Routes><Route element={<PublicOnlyRoute />}><Route path="/login" element={<p>로그인</p>} /></Route><Route path="/sports" element={<Destination />} /></Routes></MemoryRouter>);
    expect(screen.getByText("/sports?homeTeam=LG|7")).toBeTruthy();
  });
});
