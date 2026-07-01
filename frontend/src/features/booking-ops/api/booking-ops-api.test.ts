import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  approveAdminApprovalApi,
  createAdminBookingNoticeApi,
  getActiveBookingNoticesApi,
  getAdminApprovalsApi,
  getAdminBookingCalendarApi,
  previewAdminCsvApi,
  updateAdminBookingCalendarApi,
} from "./booking-ops-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("booking ops api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls active notice endpoint with screen", async () => {
    requestMock.mockResolvedValueOnce({ notices: [] });

    await getActiveBookingNoticesApi("HOME");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/notices?screen=HOME", { auth: true });
  });

  it("calls admin calendar endpoints", async () => {
    requestMock.mockResolvedValueOnce({ games: [] });
    requestMock.mockResolvedValueOnce({ gameId: 1 });

    await getAdminBookingCalendarApi();
    await updateAdminBookingCalendarApi(1, {
      startsAt: "2026-07-10T09:30:00.000Z",
      reason: "일정 변경",
    });

    expect(requestMock).toHaveBeenNthCalledWith(1, "/api/v1/admin/booking-ops/calendar", {
      auth: true,
    });
    expect(requestMock).toHaveBeenNthCalledWith(2, "/api/v1/admin/booking-ops/calendar/1", {
      method: "PUT",
      body: {
        startsAt: "2026-07-10T09:30:00.000Z",
        reason: "일정 변경",
      },
      auth: true,
    });
  });

  it("calls notice and approval endpoints", async () => {
    requestMock.mockResolvedValue({});

    await createAdminBookingNoticeApi({
      title: "공지",
      message: "내용",
      targetScreen: "HOME",
      priority: 1,
      startsAt: "2026-07-01T00:00:00.000Z",
      endsAt: "2026-07-02T00:00:00.000Z",
      active: true,
    });
    await getAdminApprovalsApi("REQUESTED");
    await approveAdminApprovalApi(10, { reason: "승인" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/booking-ops/notices", {
      method: "POST",
      body: expect.objectContaining({ title: "공지" }),
      auth: true,
    });
    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/booking-ops/approvals?status=REQUESTED",
      { auth: true }
    );
    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/booking-ops/approvals/10/approve",
      {
        method: "POST",
        body: { reason: "승인" },
        auth: true,
      }
    );
  });

  it("calls csv preview endpoint", async () => {
    requestMock.mockResolvedValueOnce({ jobId: 1 });

    await previewAdminCsvApi({
      jobType: "SEATS",
      fileName: "seats.csv",
      content: "section,row,seat\nA,1,1",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/booking-ops/csv/preview", {
      method: "POST",
      body: {
        jobType: "SEATS",
        fileName: "seats.csv",
        content: "section,row,seat\nA,1,1",
      },
      auth: true,
    });
  });
});
