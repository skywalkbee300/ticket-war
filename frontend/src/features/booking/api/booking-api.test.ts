import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { getMyBookingsApi } from "./booking-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("booking api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls my booking history endpoint", async () => {
    requestMock.mockResolvedValueOnce({ bookings: [] });

    await getMyBookingsApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/bookings", {
      auth: true,
    });
  });

  it("calls my booking history endpoint with status filter", async () => {
    requestMock.mockResolvedValueOnce({ bookings: [] });

    await getMyBookingsApi("CONFIRMED");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/bookings?status=CONFIRMED", {
      auth: true,
    });
  });
});
