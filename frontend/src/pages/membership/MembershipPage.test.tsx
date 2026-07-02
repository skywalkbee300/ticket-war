import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { MembershipPage } from "./MembershipPage";

const getMembershipPlansApiMock = vi.fn();
const getMyMembershipsApiMock = vi.fn();
const subscribeMembershipApiMock = vi.fn();

vi.mock("@/features/membership/api/membership-api", () => ({
  getMembershipPlansApi: (...args: unknown[]) => getMembershipPlansApiMock(...args),
  getMyMembershipsApi: (...args: unknown[]) => getMyMembershipsApiMock(...args),
  subscribeMembershipApi: (...args: unknown[]) => subscribeMembershipApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/memberships"]}>
      <Routes>
        <Route path="/memberships" element={<MembershipPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("MembershipPage", () => {
  beforeEach(() => {
    getMembershipPlansApiMock.mockReset();
    getMyMembershipsApiMock.mockReset();
    subscribeMembershipApiMock.mockReset();
  });

  it("renders membership plans and active memberships", async () => {
    getMembershipPlansApiMock.mockResolvedValueOnce({
      plans: [
        {
          id: 1,
          code: "PRESALE_BASIC",
          name: "선예매 멤버십",
          description: "선예매 자격",
          price: 0,
          durationDays: 365,
          active: true,
          benefits: ["PRESALE"],
          subscribed: true,
          subscriptionEndsAt: "2027-06-01T00:00:00+09:00",
        },
      ],
    });
    getMyMembershipsApiMock.mockResolvedValueOnce({
      memberships: [
        {
          id: 1,
          planCode: "PRESALE_BASIC",
          planName: "선예매 멤버십",
          startsAt: "2026-06-01T00:00:00+09:00",
          endsAt: "2027-06-01T00:00:00+09:00",
          status: "ACTIVE",
          benefits: ["PRESALE"],
        },
      ],
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getAllByText("선예매 멤버십").length).toBeGreaterThan(0);
    });
    expect(screen.getAllByText(/선예매/).length).toBeGreaterThan(0);
    expect((screen.getByRole("button", { name: "이용 중" }) as HTMLButtonElement).disabled).toBe(
      true
    );
    expect(screen.getByText("갱신/해지 문의")).toBeTruthy();
  });

  it("subscribes membership and reloads membership state", async () => {
    getMembershipPlansApiMock
      .mockResolvedValueOnce({
        plans: [
          {
            id: 2,
            code: "EARLY_PRESALE_PREMIUM",
            name: "선선예매 멤버십",
            description: "선선예매 자격",
            price: 0,
            durationDays: 365,
            active: true,
            benefits: ["EARLY_PRESALE"],
            subscribed: false,
            subscriptionEndsAt: null,
          },
        ],
      })
      .mockResolvedValueOnce({
        plans: [
          {
            id: 2,
            code: "EARLY_PRESALE_PREMIUM",
            name: "선선예매 멤버십",
            description: "선선예매 자격",
            price: 0,
            durationDays: 365,
            active: true,
            benefits: ["EARLY_PRESALE"],
            subscribed: true,
            subscriptionEndsAt: "2027-06-01T00:00:00+09:00",
          },
        ],
      });
    getMyMembershipsApiMock.mockResolvedValue({ memberships: [] });
    subscribeMembershipApiMock.mockResolvedValueOnce({
      id: 2,
      planCode: "EARLY_PRESALE_PREMIUM",
      planName: "선선예매 멤버십",
      startsAt: "2026-06-01T00:00:00+09:00",
      endsAt: "2027-06-01T00:00:00+09:00",
      status: "ACTIVE",
      benefits: ["EARLY_PRESALE"],
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "가입하기" })).toBeTruthy();
    });
    fireEvent.click(screen.getByRole("button", { name: "가입하기" }));

    await waitFor(() => {
      expect(subscribeMembershipApiMock).toHaveBeenCalledWith({
        planCode: "EARLY_PRESALE_PREMIUM",
      });
    });
    expect(await screen.findByText("선선예매 멤버십 가입이 반영되었습니다.")).toBeTruthy();
  });

  it("keeps success message when refresh fails after subscribe", async () => {
    getMembershipPlansApiMock
      .mockResolvedValueOnce({
        plans: [
          {
            id: 1,
            code: "PRESALE_BASIC",
            name: "선예매 멤버십",
            description: "선예매 자격",
            price: 0,
            durationDays: 365,
            active: true,
            benefits: ["PRESALE"],
            subscribed: false,
            subscriptionEndsAt: null,
          },
        ],
      })
      .mockRejectedValueOnce(new Error("refresh failed"));
    getMyMembershipsApiMock.mockResolvedValue({ memberships: [] });
    subscribeMembershipApiMock.mockResolvedValueOnce({
      id: 1,
      planCode: "PRESALE_BASIC",
      planName: "선예매 멤버십",
      startsAt: "2026-06-01T00:00:00+09:00",
      endsAt: "2027-06-01T00:00:00+09:00",
      status: "ACTIVE",
      benefits: ["PRESALE"],
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "가입하기" })).toBeTruthy();
    });
    fireEvent.click(screen.getByRole("button", { name: "가입하기" }));

    await waitFor(() => {
      expect(screen.getByText("선예매 멤버십 가입이 반영되었습니다.")).toBeTruthy();
    });
    expect(
      screen.getByText("가입은 완료됐지만 최신 멤버십 상태를 다시 불러오지 못했습니다. 새로고침해 주세요.")
    ).toBeTruthy();
  });
});
