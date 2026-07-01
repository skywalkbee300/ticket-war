import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  getSeasonPassPortalApi,
  getMembershipPlansApi,
  getMyMembershipsApi,
  subscribeMembershipApi,
} from "./membership-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("membership api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls membership plan and my membership endpoints", async () => {
    requestMock.mockResolvedValueOnce({ plans: [] });
    await getMembershipPlansApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/memberships/plans", {
      auth: true,
    });

    requestMock.mockResolvedValueOnce({ memberships: [] });
    await getMyMembershipsApi();

    expect(requestMock).toHaveBeenLastCalledWith("/api/v1/memberships/me", {
      auth: true,
    });
  });

  it("calls membership subscribe endpoint", async () => {
    const payload = { planCode: "PRESALE_BASIC" };
    requestMock.mockResolvedValueOnce({
      id: 1,
      planCode: payload.planCode,
      planName: "선예매 멤버십",
      startsAt: "2026-06-01T00:00:00+09:00",
      endsAt: "2027-06-01T00:00:00+09:00",
      status: "ACTIVE",
      benefits: ["PRESALE"],
    });

    await subscribeMembershipApi(payload);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/memberships/subscriptions", {
      method: "POST",
      body: payload,
      auth: true,
    });
  });

  it("calls season pass portal endpoint", async () => {
    requestMock.mockResolvedValueOnce({ tickets: [] });

    await getSeasonPassPortalApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/memberships/season-pass/tickets", {
      auth: true,
    });
  });
});
