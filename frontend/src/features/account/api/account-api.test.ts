import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  changeAdminUserRoleApi,
  changePasswordApi,
  confirmPasswordResetApi,
  deactivateAccountApi,
  getAdminUsersApi,
  getAgreementStatusApi,
  getMyAccountApi,
  logoutAllSessionsApi,
  requestPasswordResetApi,
  updateAgreementApi,
  updateMyAccountApi,
} from "./account-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("account api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls my account endpoints", async () => {
    requestMock.mockResolvedValueOnce({ userId: 1 });
    await getMyAccountApi();
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/me", { auth: true });

    requestMock.mockResolvedValueOnce({ userId: 1 });
    await updateMyAccountApi({ displayName: "팬", phoneNumber: null });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/me", {
      method: "PATCH",
      body: { displayName: "팬", phoneNumber: null },
      auth: true,
    });
  });

  it("calls password and agreement endpoints", async () => {
    requestMock.mockResolvedValueOnce(undefined);
    await changePasswordApi({ currentPassword: "old", newPassword: "new" });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/password", {
      method: "POST",
      body: { currentPassword: "old", newPassword: "new" },
      auth: true,
    });

    requestMock.mockResolvedValueOnce({ agreements: [] });
    await getAgreementStatusApi();
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/agreements", { auth: true });

    requestMock.mockResolvedValueOnce({ agreements: [] });
    await updateAgreementApi({ documentType: "MARKETING_NOTICE", agreed: true });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/agreements", {
      method: "PUT",
      body: { documentType: "MARKETING_NOTICE", agreed: true },
      auth: true,
    });
  });

  it("calls password reset, logout all, and deactivate endpoints", async () => {
    requestMock.mockResolvedValueOnce({ accepted: true });
    await requestPasswordResetApi({ email: "fan@example.com" });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/password-reset/request", {
      method: "POST",
      body: { email: "fan@example.com" },
    });

    requestMock.mockResolvedValueOnce(undefined);
    await confirmPasswordResetApi({ resetToken: "reset-token", newPassword: "NewPassw0rd!" });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/password-reset/confirm", {
      method: "POST",
      body: { resetToken: "reset-token", newPassword: "NewPassw0rd!" },
    });

    requestMock.mockResolvedValueOnce(undefined);
    await logoutAllSessionsApi();
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/logout-all", {
      method: "POST",
      auth: true,
    });

    requestMock.mockResolvedValueOnce({ status: "DELETED" });
    await deactivateAccountApi({ reason: "탈퇴 요청", maskPersonalData: true });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/account/deactivate", {
      method: "POST",
      body: { reason: "탈퇴 요청", maskPersonalData: true },
      auth: true,
    });
  });

  it("calls admin user endpoints", async () => {
    requestMock.mockResolvedValueOnce({ users: [] });
    await getAdminUsersApi({ keyword: "ops", role: "OPS_ADMIN", status: "ACTIVE" });
    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/accounts/users?keyword=ops&role=OPS_ADMIN&status=ACTIVE",
      { auth: true }
    );

    requestMock.mockResolvedValueOnce({ userId: 2 });
    await changeAdminUserRoleApi(2, { role: "AUDITOR", reason: "감사 담당" });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/accounts/users/2/role", {
      method: "PATCH",
      body: { role: "AUDITOR", reason: "감사 담당" },
      auth: true,
    });
  });
});
