import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  createAdminBookingAccessGrantApi,
  createAdminPricingPolicyApi,
  getAdminBookingAccessGrantsApi,
  getAdminPricingPoliciesApi,
  updateAdminPricingPolicyApi,
} from "./admin-pricing-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("admin pricing api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls pricing policy list endpoint", async () => {
    requestMock.mockResolvedValueOnce({ policies: [] });

    await getAdminPricingPoliciesApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/pricing/policies", {
      auth: true,
    });
  });

  it("calls pricing policy create and update endpoints", async () => {
    const payload = {
      name: "주말 R석 할인",
      gameId: 1,
      section: "1루",
      grade: "R" as const,
      bookingChannel: "ONLINE" as const,
      ticketType: "ADULT" as const,
      basePriceOverride: 120000,
      discountType: "PERCENT" as const,
      discountValue: 10,
      active: true,
      priority: 20,
    };

    requestMock.mockResolvedValueOnce({ id: 1, ...payload });
    await createAdminPricingPolicyApi(payload);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/pricing/policies", {
      method: "POST",
      body: payload,
      auth: true,
    });

    requestMock.mockResolvedValueOnce({ id: 1, ...payload, priority: 30 });
    await updateAdminPricingPolicyApi(1, { ...payload, priority: 30 });

    expect(requestMock).toHaveBeenLastCalledWith("/api/v1/admin/pricing/policies/1", {
      method: "PUT",
      body: { ...payload, priority: 30 },
      auth: true,
    });
  });

  it("calls access grant list and create endpoints", async () => {
    requestMock.mockResolvedValueOnce({ grants: [] });

    await getAdminBookingAccessGrantsApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/pricing/access-grants", {
      auth: true,
    });

    const payload = {
      userId: 10,
      gameId: 1,
      audienceType: "PRESALE" as const,
      startsAt: "2026-06-01T00:00:00.000Z",
      endsAt: "2026-06-02T00:00:00.000Z",
      active: true,
    };
    requestMock.mockResolvedValueOnce({ id: 1, ...payload });

    await createAdminBookingAccessGrantApi(payload);

    expect(requestMock).toHaveBeenLastCalledWith("/api/v1/admin/pricing/access-grants", {
      method: "POST",
      body: payload,
      auth: true,
    });
  });
});
