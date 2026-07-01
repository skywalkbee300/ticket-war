import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  getAdminNotificationEmailFailuresApi,
  getAdminNotificationSmsFailuresApi,
  getNotificationPreferencesApi,
  getMyNotificationsApi,
  getUnreadNotificationCountApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
  retryAdminNotificationEmailApi,
  retryAdminNotificationSmsApi,
  updateNotificationPreferencesApi,
} from "./notification-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("notification api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls my notifications endpoint", async () => {
    requestMock.mockResolvedValueOnce({ notifications: [] });

    await getMyNotificationsApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/notifications", {
      auth: true,
    });
  });

  it("calls mark read endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      notificationId: 10,
      read: true,
      readAt: "2026-06-10T18:05:00+09:00",
    });

    await markNotificationReadApi(10);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/notifications/10/read", {
      method: "PATCH",
      auth: true,
    });
  });

  it("calls unread count endpoint", async () => {
    requestMock.mockResolvedValueOnce({ unreadCount: 2 });

    await getUnreadNotificationCountApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/notifications/unread-count", {
      auth: true,
    });
  });

  it("calls mark all read endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      updatedCount: 2,
      readAt: "2026-06-10T18:05:00+09:00",
    });

    await markAllNotificationsReadApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/notifications/read-all", {
      method: "PATCH",
      auth: true,
    });
  });

  it("calls notification preferences endpoint", async () => {
    requestMock.mockResolvedValueOnce({ emailEnabled: true });

    await getNotificationPreferencesApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/notifications/preferences", {
      auth: true,
    });
  });

  it("calls update notification preferences endpoint", async () => {
    const body = {
      emailEnabled: true,
      smsEnabled: true,
      phoneNumber: "01012345678",
      paymentNotificationsEnabled: true,
      refundNotificationsEnabled: true,
      resaleOfferNotificationsEnabled: false,
      gameChangeNotificationsEnabled: true,
      inquiryNotificationsEnabled: true,
    };
    requestMock.mockResolvedValueOnce(body);

    await updateNotificationPreferencesApi(body);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/notifications/preferences", {
      method: "PUT",
      body,
      auth: true,
    });
  });

  it("calls admin email failure endpoint", async () => {
    requestMock.mockResolvedValueOnce({ notifications: [] });

    await getAdminNotificationEmailFailuresApi(25);

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/notifications/emails/failures?size=25",
      {
        auth: true,
      }
    );
  });

  it("calls admin email retry endpoint", async () => {
    requestMock.mockResolvedValueOnce({ retried: true });

    await retryAdminNotificationEmailApi(100);

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/notifications/emails/100/retry",
      {
        method: "POST",
        auth: true,
      }
    );
  });

  it("calls admin sms failure endpoint", async () => {
    requestMock.mockResolvedValueOnce({ notifications: [] });

    await getAdminNotificationSmsFailuresApi(15);

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/notifications/sms/failures?size=15",
      {
        auth: true,
      }
    );
  });

  it("calls admin sms retry endpoint", async () => {
    requestMock.mockResolvedValueOnce({ retried: true });

    await retryAdminNotificationSmsApi(101);

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/notifications/sms/101/retry",
      {
        method: "POST",
        auth: true,
      }
    );
  });
});
