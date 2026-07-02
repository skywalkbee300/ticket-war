import { render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { getActiveBookingContentsApi } from "@/features/booking-ops/api/booking-ops-api";
import { ContentGuidePanel } from "./ContentGuidePanel";

vi.mock("@/features/booking-ops/api/booking-ops-api", () => ({
  getActiveBookingContentsApi: vi.fn(),
}));

describe("ContentGuidePanel", () => {
  const getActiveBookingContentsApiMock = vi.mocked(getActiveBookingContentsApi);

  beforeEach(() => {
    getActiveBookingContentsApiMock.mockReset();
  });

  it("renders active guide contents for target screen", async () => {
    getActiveBookingContentsApiMock.mockResolvedValueOnce({
      contents: [
        {
          contentId: 1,
          contentType: "SEAT_SECTION_GUIDE",
          contentKey: "first-base",
          title: "1루 응원석 안내",
          body: "홈팀 응원 열기가 큰 구역입니다.",
          imageUrl: "https://example.com/view.jpg",
          targetScreen: "SEAT",
          priority: 10,
          active: true,
          createdAt: "2026-07-01T00:00:00+09:00",
          updatedAt: "2026-07-01T00:00:00+09:00",
        },
      ],
    });

    const { container } = render(<ContentGuidePanel screen="SEAT" />);

    expect(await screen.findByText("1루 응원석 안내")).toBeTruthy();
    expect(screen.getByText("홈팀 응원 열기가 큰 구역입니다.")).toBeTruthy();
    expect(container.querySelector("img")?.getAttribute("src")).toBe(
      "https://example.com/view.jpg"
    );
    expect(getActiveBookingContentsApiMock).toHaveBeenCalledWith("SEAT");
  });

  it("hides panel when content request fails", async () => {
    getActiveBookingContentsApiMock.mockRejectedValueOnce(new Error("network"));

    const { container } = render(<ContentGuidePanel screen="SEAT" />);

    await waitFor(() => {
      expect(getActiveBookingContentsApiMock).toHaveBeenCalledWith("SEAT");
    });
    expect(container.textContent).toBe("");
  });
});
