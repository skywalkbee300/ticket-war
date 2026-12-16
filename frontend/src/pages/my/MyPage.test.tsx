import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MyPage } from "./MyPage";

const getMyAccountApiMock = vi.fn();
const updateMyAccountApiMock = vi.fn();
const changePasswordApiMock = vi.fn();
const logoutAllSessionsApiMock = vi.fn();
const deactivateAccountApiMock = vi.fn();
const getAgreementStatusApiMock = vi.fn();
const updateAgreementApiMock = vi.fn();
const getMyMembershipsApiMock = vi.fn();
const getUnreadNotificationCountApiMock = vi.fn();
const logoutMock = vi.fn();
const confirmMock = vi.fn();

vi.mock("@/features/account/api/account-api", () => ({
  getMyAccountApi: (...args: unknown[]) => getMyAccountApiMock(...args),
  updateMyAccountApi: (...args: unknown[]) => updateMyAccountApiMock(...args),
  changePasswordApi: (...args: unknown[]) => changePasswordApiMock(...args),
  logoutAllSessionsApi: (...args: unknown[]) => logoutAllSessionsApiMock(...args),
  deactivateAccountApi: (...args: unknown[]) => deactivateAccountApiMock(...args),
  getAgreementStatusApi: (...args: unknown[]) => getAgreementStatusApiMock(...args),
  updateAgreementApi: (...args: unknown[]) => updateAgreementApiMock(...args),
}));

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({ logout: logoutMock }),
}));

vi.mock("@/features/membership/api/membership-api", () => ({
  getMyMembershipsApi: (...args: unknown[]) => getMyMembershipsApiMock(...args),
}));

vi.mock("@/features/notification/api/notification-api", () => ({
  getUnreadNotificationCountApi: (...args: unknown[]) => getUnreadNotificationCountApiMock(...args),
}));

function account(overrides = {}) {
  return {
    userId: 42,
    email: "fan@example.com",
    displayName: "잠실 1루 팬",
    phoneNumber: "010-1234-5678",
    role: "USER",
    status: "ACTIVE",
    deactivatedAt: null,
    createdAt: "2026-07-01T00:00:00+09:00",
    updatedAt: "2026-07-01T00:00:00+09:00",
    ...overrides,
  };
}

function agreements(overrides = {}) {
  return {
    agreements: [
      {
        documentType: "TERMS_OF_SERVICE",
        version: "2026-07-v1",
        title: "서비스 이용약관",
        summary: "서비스 이용 기준",
        required: true,
        effectiveAt: "2026-07-01T00:00:00+09:00",
        agreed: true,
        agreedAt: "2026-07-01T00:00:00+09:00",
      },
      {
        documentType: "MARKETING_NOTICE",
        version: "2026-07-v1",
        title: "마케팅 정보 수신",
        summary: "선택 알림",
        required: false,
        effectiveAt: "2026-07-01T00:00:00+09:00",
        agreed: false,
        agreedAt: null,
      },
    ],
    ...overrides,
  };
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/my"]}>
      <Routes>
        <Route path="/my" element={<MyPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("MyPage", () => {
  beforeEach(() => {
    getMyAccountApiMock.mockReset();
    updateMyAccountApiMock.mockReset();
    changePasswordApiMock.mockReset();
    logoutAllSessionsApiMock.mockReset();
    deactivateAccountApiMock.mockReset();
    getAgreementStatusApiMock.mockReset();
    updateAgreementApiMock.mockReset();
    getMyMembershipsApiMock.mockReset();
    getUnreadNotificationCountApiMock.mockReset();
    logoutMock.mockReset();
    confirmMock.mockReset();
    confirmMock.mockReturnValue(true);
    vi.stubGlobal("confirm", confirmMock);

    getMyAccountApiMock.mockResolvedValue(account());
    updateMyAccountApiMock.mockImplementation((payload) =>
      Promise.resolve(account({ displayName: payload.displayName, phoneNumber: payload.phoneNumber }))
    );
    changePasswordApiMock.mockResolvedValue(undefined);
    logoutAllSessionsApiMock.mockResolvedValue(undefined);
    deactivateAccountApiMock.mockResolvedValue(account({ status: "INACTIVE" }));
    getAgreementStatusApiMock.mockResolvedValue(agreements());
    updateAgreementApiMock.mockResolvedValue(
      agreements({
        agreements: [
          agreements().agreements[0],
          { ...agreements().agreements[1], agreed: true, agreedAt: "2026-07-02T00:00:00+09:00" },
        ],
      })
    );
    getMyMembershipsApiMock.mockResolvedValue({
      memberships: [
        {
          id: 1,
          planCode: "PRESALE",
          teamCode: "LG",
          teamName: "LG 트윈스",
          planName: "선예매 멤버십",
          startsAt: "2026-07-01T00:00:00+09:00",
          endsAt: "2027-07-01T00:00:00+09:00",
          status: "ACTIVE",
          benefits: ["PRESALE"],
        },
      ],
    });
    getUnreadNotificationCountApiMock.mockResolvedValue({ unreadCount: 3 });
  });

  it("renders server account profile and membership summary", async () => {
    renderPage();

    expect(await screen.findByText("fan@example.com")).toBeTruthy();
    expect(screen.queryByText("일반 사용자")).toBeNull();
    expect(screen.queryByText("사용자 ID")).toBeNull();
    expect(screen.getAllByText(/선예매 멤버십/).length).toBeGreaterThan(0);
    expect(screen.getByRole("link", { name: "내 알림 (3)" })).toBeTruthy();
    expect(screen.getByText("서비스 이용약관")).toBeTruthy();
  });

  it("updates account profile through API", async () => {
    renderPage();
    await screen.findByText("fan@example.com");

    fireEvent.click(screen.getByText("개인정보 수정"));
    fireEvent.change(screen.getByLabelText("표시 이름"), {
      target: { value: "외야 응원 팬" },
    });
    fireEvent.change(screen.getByLabelText("연락처"), {
      target: { value: "010-9999-0000" },
    });
    fireEvent.click(screen.getByRole("button", { name: "계정 정보 저장" }));

    await waitFor(() => {
      expect(updateMyAccountApiMock).toHaveBeenCalledWith({
        displayName: "외야 응원 팬",
        phoneNumber: "010-9999-0000",
      });
    });
    expect(screen.getByText("계정 정보를 저장했습니다.")).toBeTruthy();
  });

  it("updates optional agreement and can logout all sessions", async () => {
    renderPage();
    await screen.findByText("마케팅 정보 수신");

    fireEvent.click(screen.getByText("약관 및 수신 동의"));
    fireEvent.click(screen.getByLabelText(/마케팅 정보 수신/));
    await waitFor(() => {
      expect(updateAgreementApiMock).toHaveBeenCalledWith({
        documentType: "MARKETING_NOTICE",
        agreed: true,
      });
    });

    fireEvent.click(screen.getByText("비밀번호 및 로그인 관리"));
    fireEvent.click(screen.getByRole("button", { name: "모든 세션 로그아웃" }));
    await waitFor(() => {
      expect(logoutAllSessionsApiMock).toHaveBeenCalled();
      expect(logoutMock).toHaveBeenCalled();
    });
  });

  it("confirms before deactivating account", async () => {
    renderPage();
    await screen.findByText("fan@example.com");

    fireEvent.click(screen.getByText("계정 비활성화 및 탈퇴"));
    fireEvent.change(screen.getByPlaceholderText("예: 사용자 요청"), {
      target: { value: "사용자 요청" },
    });
    fireEvent.click(screen.getByRole("button", { name: "계정 비활성화" }));

    await waitFor(() => {
      expect(confirmMock).toHaveBeenCalled();
      expect(deactivateAccountApiMock).toHaveBeenCalledWith({
        reason: "사용자 요청",
        maskPersonalData: false,
      });
      expect(logoutMock).toHaveBeenCalled();
    });
  });

  it("does not deactivate account when confirmation is cancelled", async () => {
    confirmMock.mockReturnValue(false);
    renderPage();
    await screen.findByText("fan@example.com");

    fireEvent.click(screen.getByText("계정 비활성화 및 탈퇴"));
    fireEvent.click(screen.getByRole("button", { name: "계정 비활성화" }));

    expect(confirmMock).toHaveBeenCalled();
    expect(deactivateAccountApiMock).not.toHaveBeenCalled();
  });
});
