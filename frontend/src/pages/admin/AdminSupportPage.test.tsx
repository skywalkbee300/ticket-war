import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { AuthContext, type AuthContextValue } from "@/features/auth/model/auth-context-store";
import { AdminSupportPage } from "./AdminSupportPage";

const getAdminSupportInquiriesApiMock = vi.fn();
const answerAdminSupportInquiryApiMock = vi.fn();
const updateAdminSupportInquiryStatusApiMock = vi.fn();
const getAdminNotificationEmailFailuresApiMock = vi.fn();
const retryAdminNotificationEmailApiMock = vi.fn();
const getAdminNotificationSmsFailuresApiMock = vi.fn();
const retryAdminNotificationSmsApiMock = vi.fn();

vi.mock("@/features/support/api/support-api", () => ({
  getAdminSupportInquiriesApi: (...args: unknown[]) => getAdminSupportInquiriesApiMock(...args),
  answerAdminSupportInquiryApi: (...args: unknown[]) => answerAdminSupportInquiryApiMock(...args),
  updateAdminSupportInquiryStatusApi: (...args: unknown[]) =>
    updateAdminSupportInquiryStatusApiMock(...args),
}));

vi.mock("@/features/notification/api/notification-api", () => ({
  getAdminNotificationEmailFailuresApi: (...args: unknown[]) =>
    getAdminNotificationEmailFailuresApiMock(...args),
  retryAdminNotificationEmailApi: (...args: unknown[]) =>
    retryAdminNotificationEmailApiMock(...args),
  getAdminNotificationSmsFailuresApi: (...args: unknown[]) =>
    getAdminNotificationSmsFailuresApiMock(...args),
  retryAdminNotificationSmsApi: (...args: unknown[]) => retryAdminNotificationSmsApiMock(...args),
}));

function inquiry(overrides = {}) {
  return {
    inquiryId: 1,
    userId: 10,
    type: "PAYMENT",
    status: "RECEIVED",
    subject: "결제 문의",
    body: "티켓이 보이지 않습니다.",
    bookingReference: "pay_1",
    ticketNumber: null,
    adminResponse: null,
    answeredBy: null,
    answeredAt: null,
    closedAt: null,
    createdAt: "2026-07-01T10:00:00+09:00",
    updatedAt: "2026-07-01T10:00:00+09:00",
    ...overrides,
  };
}

function renderPage() {
  const authValue: AuthContextValue = {
    accessToken: "token",
    role: "OPS_ADMIN",
    isAuthenticated: true,
    isInitializing: false,
    login: vi.fn(),
    logout: vi.fn(),
    refreshSession: vi.fn(),
  };
  render(
    <AuthContext.Provider value={authValue}>
      <MemoryRouter initialEntries={["/admin/support"]}>
        <Routes>
          <Route path="/admin/support" element={<AdminSupportPage />} />
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>
  );
}

describe("AdminSupportPage", () => {
  beforeEach(() => {
    getAdminSupportInquiriesApiMock.mockReset();
    answerAdminSupportInquiryApiMock.mockReset();
    updateAdminSupportInquiryStatusApiMock.mockReset();
    getAdminNotificationEmailFailuresApiMock.mockReset();
    retryAdminNotificationEmailApiMock.mockReset();
    getAdminNotificationSmsFailuresApiMock.mockReset();
    retryAdminNotificationSmsApiMock.mockReset();
    getAdminSupportInquiriesApiMock.mockResolvedValue({ inquiries: [inquiry()] });
    getAdminNotificationEmailFailuresApiMock.mockResolvedValue({
      notifications: [
        {
          notificationId: 100,
          userId: 10,
          type: "PAYMENT_SUCCESS",
          title: "결제 완료",
          targetType: "PAYMENT",
          targetId: "pay_1",
          emailStatus: "RETRYING",
          emailRetryCount: 1,
          emailNextAttemptAt: null,
          emailLastAttemptAt: null,
          emailFailureMessage: "smtp unavailable",
          createdAt: "2026-07-01T10:00:00+09:00",
        },
      ],
    });
    getAdminNotificationSmsFailuresApiMock.mockResolvedValue({ notifications: [] });
  });

  it("renders inquiry and failed notification dashboard", async () => {
    renderPage();

    expect(await screen.findByText(/결제 문의/)).toBeTruthy();
    expect(screen.getByText("이메일 실패 알림")).toBeTruthy();
    expect(screen.getByText("smtp unavailable")).toBeTruthy();
  });

  it("answers support inquiry", async () => {
    answerAdminSupportInquiryApiMock.mockResolvedValueOnce(
      inquiry({ status: "ANSWERED", adminResponse: "티켓을 다시 확인해 주세요." })
    );

    renderPage();

    await screen.findByText(/결제 문의/);
    fireEvent.change(screen.getByPlaceholderText("답변 내용을 입력하세요."), {
      target: { value: "티켓을 다시 확인해 주세요." },
    });
    fireEvent.click(screen.getByRole("button", { name: "답변 등록" }));

    await waitFor(() => {
      expect(answerAdminSupportInquiryApiMock).toHaveBeenCalledWith(1, {
        response: "티켓을 다시 확인해 주세요.",
      });
    });
    expect(screen.getByText("문의 답변이 등록되었고 사용자 알림이 생성되었습니다.")).toBeTruthy();
  });

  it("retries failed email notification", async () => {
    retryAdminNotificationEmailApiMock.mockResolvedValueOnce({ retried: true });

    renderPage();

    await screen.findByText("smtp unavailable");
    fireEvent.click(screen.getByRole("button", { name: "수동 재발송" }));

    await waitFor(() => {
      expect(retryAdminNotificationEmailApiMock).toHaveBeenCalledWith(100);
    });
  });
});
