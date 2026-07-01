import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  answerAdminSupportInquiryApi,
  createSupportInquiryApi,
  getAdminSupportInquiriesApi,
  getMySupportInquiriesApi,
  updateAdminSupportInquiryStatusApi,
} from "./support-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("support api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls my support inquiries endpoint", async () => {
    requestMock.mockResolvedValueOnce({ inquiries: [] });

    await getMySupportInquiriesApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/support/inquiries", {
      auth: true,
    });
  });

  it("calls create support inquiry endpoint", async () => {
    const body = {
      type: "PAYMENT" as const,
      subject: "결제 문의",
      body: "결제는 됐는데 티켓이 없어요.",
      bookingReference: "pay_1",
      ticketNumber: null,
    };
    requestMock.mockResolvedValueOnce({ inquiryId: 1 });

    await createSupportInquiryApi(body);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/support/inquiries", {
      method: "POST",
      body,
      auth: true,
    });
  });

  it("calls admin support inquiry search endpoint", async () => {
    requestMock.mockResolvedValueOnce({ inquiries: [] });

    await getAdminSupportInquiriesApi({ status: "RECEIVED", type: "PAYMENT", keyword: "pay_1", size: 20 });

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/support/inquiries?status=RECEIVED&type=PAYMENT&keyword=pay_1&size=20",
      {
        auth: true,
      }
    );
  });

  it("calls admin answer endpoint", async () => {
    requestMock.mockResolvedValueOnce({ inquiryId: 1 });

    await answerAdminSupportInquiryApi(1, { response: "확인했습니다." });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/support/inquiries/1/answer", {
      method: "POST",
      body: { response: "확인했습니다." },
      auth: true,
    });
  });

  it("calls admin status update endpoint", async () => {
    requestMock.mockResolvedValueOnce({ inquiryId: 1 });

    await updateAdminSupportInquiryStatusApi(1, { status: "CLOSED", reason: "처리 완료" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/support/inquiries/1/status", {
      method: "PATCH",
      body: { status: "CLOSED", reason: "처리 완료" },
      auth: true,
    });
  });
});