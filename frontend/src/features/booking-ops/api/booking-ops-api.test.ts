import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { getAccessToken, refreshAccessToken } from "@/shared/auth/session";
import {
  approveAdminApprovalApi,
  createAdminBookingNoticeApi,
  downloadAdminCsvReportApi,
  getActiveBookingNoticesApi,
  getAdminApprovalsApi,
  getAdminBookingCalendarApi,
  previewAdminCsvApi,
  updateAdminBookingCalendarApi,
} from "./booking-ops-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

vi.mock("@/shared/auth/session", () => ({
  getAccessToken: vi.fn(),
  notifyAuthFailure: vi.fn(),
  refreshAccessToken: vi.fn(),
}));

vi.mock("@/shared/config/env", () => ({
  env: {
    apiBaseUrl: "http://localhost:8080",
    apiTimeoutMs: 10000,
    wsBaseUrl: "ws://localhost:8080",
  },
}));

describe("booking ops api", () => {
  const requestMock = vi.mocked(request);
  const getAccessTokenMock = vi.mocked(getAccessToken);
  const refreshAccessTokenMock = vi.mocked(refreshAccessToken);
  const fetchMock = vi.fn();

  beforeEach(() => {
    requestMock.mockReset();
    getAccessTokenMock.mockReturnValue("access-token");
    refreshAccessTokenMock.mockResolvedValue("refreshed-token");
    fetchMock.mockReset();
    fetchMock.mockResolvedValue({
      ok: true,
      status: 200,
      blob: () => Promise.resolve(new Blob(["csv"])),
    });
    vi.stubGlobal("fetch", fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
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

  it("downloads csv report with bearer token", async () => {
    await downloadAdminCsvReportApi(7);

    expect(fetchMock).toHaveBeenCalledWith(
      "http://localhost:8080/api/v1/admin/booking-ops/csv/7/download",
      {
        headers: { Authorization: "Bearer access-token" },
        credentials: "include",
      }
    );
  });

  it("retries csv report download after access token refresh", async () => {
    fetchMock
      .mockResolvedValueOnce({
        ok: false,
        status: 401,
        blob: () => Promise.resolve(new Blob()),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        blob: () => Promise.resolve(new Blob(["csv"])),
      });

    await downloadAdminCsvReportApi(7);

    expect(refreshAccessTokenMock).toHaveBeenCalled();
    expect(fetchMock).toHaveBeenLastCalledWith(
      "http://localhost:8080/api/v1/admin/booking-ops/csv/7/download",
      {
        headers: { Authorization: "Bearer refreshed-token" },
        credentials: "include",
      }
    );
  });
});
