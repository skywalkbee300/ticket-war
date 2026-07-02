import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import { AdminConsoleLayout } from "./AdminConsoleLayout";

describe("AdminConsoleLayout", () => {
  it("renders operator navigation and child content", () => {
    render(
      <MemoryRouter initialEntries={["/admin/booking-ops"]}>
        <Routes>
          <Route element={<AdminConsoleLayout />}>
            <Route path="/admin/booking-ops" element={<div>운영 콘텐츠</div>} />
          </Route>
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText("운영 콘솔")).toBeTruthy();
    expect(screen.getByRole("link", { name: "운영" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "정산" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "사용자 화면" })).toBeTruthy();
    expect(screen.getByText("운영 콘텐츠")).toBeTruthy();
  });
});
