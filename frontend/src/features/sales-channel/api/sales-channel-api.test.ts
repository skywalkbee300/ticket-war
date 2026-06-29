import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  assignAdminGroupBookingRequestApi,
  cancelAdminSpecialBookingApi,
  createAdminSpecialBookingApi,
  createGroupBookingRequestApi,
  getAdminGroupBookingRequestsApi,
  getAdminSpecialBookingsApi,
  getMyGroupBookingRequestsApi,
  rejectAdminGroupBookingRequestApi,
} from "./sales-channel-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("sales channel api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls group booking user endpoints", async () => {
    requestMock.mockResolvedValueOnce({ requestId: 1 });

    await createGroupBookingRequestApi({
      gameId: 1,
      requestedSeatCount: 20,
      preferredSection: "1루",
      contactName: "홍길동",
      contactPhone: "010-0000-0000",
    });
    await getMyGroupBookingRequestsApi();

    expect(requestMock).toHaveBeenNthCalledWith(1, "/api/v1/group-bookings", {
      method: "POST",
      body: {
        gameId: 1,
        requestedSeatCount: 20,
        preferredSection: "1루",
        contactName: "홍길동",
        contactPhone: "010-0000-0000",
      },
      auth: true,
    });
    expect(requestMock).toHaveBeenNthCalledWith(2, "/api/v1/group-bookings", { auth: true });
  });

  it("calls admin group booking endpoints", async () => {
    requestMock.mockResolvedValue({});

    await getAdminGroupBookingRequestsApi({ gameId: 1, status: "REQUESTED", userId: 20 });
    await assignAdminGroupBookingRequestApi(10, {
      seatIds: [101, 102],
      price: 65000,
      reason: "단체 배정",
    });
    await rejectAdminGroupBookingRequestApi(11, { reason: "좌석 부족" });

    expect(requestMock).toHaveBeenNthCalledWith(
      1,
      "/api/v1/admin/group-bookings?gameId=1&status=REQUESTED&userId=20",
      { auth: true }
    );
    expect(requestMock).toHaveBeenNthCalledWith(2, "/api/v1/admin/group-bookings/10/assign", {
      method: "POST",
      body: {
        seatIds: [101, 102],
        price: 65000,
        reason: "단체 배정",
      },
      auth: true,
    });
    expect(requestMock).toHaveBeenNthCalledWith(3, "/api/v1/admin/group-bookings/11/reject", {
      method: "POST",
      body: { reason: "좌석 부족" },
      auth: true,
    });
  });

  it("calls admin special booking endpoints", async () => {
    requestMock.mockResolvedValue({});

    await createAdminSpecialBookingApi({
      gameId: 1,
      seatId: 101,
      userId: 20,
      channel: "BOX_OFFICE",
      price: 70000,
      reason: "현장 발권",
    });
    await cancelAdminSpecialBookingApi(1001, { reason: "현장 취소" });
    await getAdminSpecialBookingsApi({ channel: "BOX_OFFICE", status: "CONFIRMED" });

    expect(requestMock).toHaveBeenNthCalledWith(1, "/api/v1/admin/special-bookings", {
      method: "POST",
      body: {
        gameId: 1,
        seatId: 101,
        userId: 20,
        channel: "BOX_OFFICE",
        price: 70000,
        reason: "현장 발권",
      },
      auth: true,
    });
    expect(requestMock).toHaveBeenNthCalledWith(2, "/api/v1/admin/special-bookings/1001/cancel", {
      method: "POST",
      body: { reason: "현장 취소" },
      auth: true,
    });
    expect(requestMock).toHaveBeenNthCalledWith(
      3,
      "/api/v1/admin/special-bookings?channel=BOX_OFFICE&status=CONFIRMED",
      { auth: true }
    );
  });
});
