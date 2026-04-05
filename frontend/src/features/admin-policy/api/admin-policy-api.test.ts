import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  getAdminStadiumPolicyApi,
  upsertAdminStadiumPolicyApi,
} from "./admin-policy-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("admin policy api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls stadium policy lookup endpoint with query string", async () => {
    requestMock.mockResolvedValueOnce({
      stadiumName: "잠실 야구장",
      maxTicketsPerUserPerGame: 2,
      openMinutesBeforeGame: 10080,
      closeMinutesBeforeGame: 10,
      cancellationDeadlineMinutesBeforeGame: 30,
      policySource: "DEFAULT",
      updatedBy: null,
      updatedAt: null,
    });

    await getAdminStadiumPolicyApi("잠실 야구장");

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/reservation-policies/stadium?stadiumName=%EC%9E%A0%EC%8B%A4+%EC%95%BC%EA%B5%AC%EC%9E%A5",
      {
        auth: true,
      }
    );
  });

  it("calls stadium policy upsert endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      stadiumName: "잠실 야구장",
      maxTicketsPerUserPerGame: 3,
      openMinutesBeforeGame: 20160,
      closeMinutesBeforeGame: 20,
      cancellationDeadlineMinutesBeforeGame: 40,
      policySource: "STADIUM_OVERRIDE",
      updatedBy: 1,
      updatedAt: "2026-04-05T20:50:00+09:00",
    });

    await upsertAdminStadiumPolicyApi({
      stadiumName: "잠실 야구장",
      maxTicketsPerUserPerGame: 3,
      openMinutesBeforeGame: 20160,
      closeMinutesBeforeGame: 20,
      cancellationDeadlineMinutesBeforeGame: 40,
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/reservation-policies/stadium", {
      method: "PUT",
      body: {
        stadiumName: "잠실 야구장",
        maxTicketsPerUserPerGame: 3,
        openMinutesBeforeGame: 20160,
        closeMinutesBeforeGame: 20,
        cancellationDeadlineMinutesBeforeGame: 40,
      },
      auth: true,
    });
  });
});
