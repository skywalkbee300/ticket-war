import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminBookingOpsPage } from "./AdminBookingOpsPage";

const getAdminBookingCalendarApiMock = vi.fn();
const updateAdminBookingCalendarApiMock = vi.fn();
const getAdminBookingNoticesApiMock = vi.fn();
const createAdminBookingNoticeApiMock = vi.fn();
const updateAdminBookingNoticeApiMock = vi.fn();
const getAdminBookingContentsApiMock = vi.fn();
const createAdminBookingContentApiMock = vi.fn();
const updateAdminBookingContentApiMock = vi.fn();
const getAdminApprovalsApiMock = vi.fn();
const createAdminApprovalApiMock = vi.fn();
const approveAdminApprovalApiMock = vi.fn();
const rejectAdminApprovalApiMock = vi.fn();
const applyAdminApprovalApiMock = vi.fn();
const previewAdminCsvApiMock = vi.fn();
const getAdminCsvJobsApiMock = vi.fn();
const downloadAdminCsvReportApiMock = vi.fn();

vi.mock("@/features/booking-ops/api/booking-ops-api", () => ({
  getAdminBookingCalendarApi: (...args: unknown[]) => getAdminBookingCalendarApiMock(...args),
  updateAdminBookingCalendarApi: (...args: unknown[]) => updateAdminBookingCalendarApiMock(...args),
  getAdminBookingNoticesApi: (...args: unknown[]) => getAdminBookingNoticesApiMock(...args),
  createAdminBookingNoticeApi: (...args: unknown[]) => createAdminBookingNoticeApiMock(...args),
  updateAdminBookingNoticeApi: (...args: unknown[]) => updateAdminBookingNoticeApiMock(...args),
  getAdminBookingContentsApi: (...args: unknown[]) => getAdminBookingContentsApiMock(...args),
  createAdminBookingContentApi: (...args: unknown[]) => createAdminBookingContentApiMock(...args),
  updateAdminBookingContentApi: (...args: unknown[]) => updateAdminBookingContentApiMock(...args),
  getAdminApprovalsApi: (...args: unknown[]) => getAdminApprovalsApiMock(...args),
  createAdminApprovalApi: (...args: unknown[]) => createAdminApprovalApiMock(...args),
  approveAdminApprovalApi: (...args: unknown[]) => approveAdminApprovalApiMock(...args),
  rejectAdminApprovalApi: (...args: unknown[]) => rejectAdminApprovalApiMock(...args),
  applyAdminApprovalApi: (...args: unknown[]) => applyAdminApprovalApiMock(...args),
  previewAdminCsvApi: (...args: unknown[]) => previewAdminCsvApiMock(...args),
  getAdminCsvJobsApi: (...args: unknown[]) => getAdminCsvJobsApiMock(...args),
  downloadAdminCsvReportApi: (...args: unknown[]) => downloadAdminCsvReportApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/booking-ops"]}>
      <Routes>
        <Route path="/admin/booking-ops" element={<AdminBookingOpsPage />} />
      </Routes>
    </MemoryRouter>
  );
}

function mockCalendarItem() {
  return {
    gameId: 1,
    homeTeam: "두산",
    awayTeam: "LG",
    stadiumName: "잠실 야구장",
    gameStartsAt: "2026-07-10T09:30:00.000Z",
    gameStatus: "SCHEDULED",
    statusReason: null,
    earlyPresaleOpenAt: "2026-07-01T09:30:00.000Z",
    presaleOpenAt: "2026-07-02T09:30:00.000Z",
    generalOpenAt: "2026-07-03T09:30:00.000Z",
    closeAt: "2026-07-10T09:20:00.000Z",
    openStatus: "SCHEDULED",
  };
}

function setupApiMocks() {
  getAdminBookingCalendarApiMock.mockResolvedValue({ games: [mockCalendarItem()] });
  getAdminBookingNoticesApiMock.mockResolvedValue({
    notices: [
      {
        noticeId: 1,
        title: "우천 지연",
        message: "경기 시작이 지연됩니다.",
        targetScreen: "HOME",
        priority: 10,
        startsAt: "2026-07-01T00:00:00.000Z",
        endsAt: "2026-07-02T00:00:00.000Z",
        active: true,
        createdAt: "2026-07-01T00:00:00.000Z",
        updatedAt: "2026-07-01T00:00:00.000Z",
      },
    ],
  });
  getAdminBookingContentsApiMock.mockResolvedValue({
    contents: [
      {
        contentId: 7,
        contentType: "SEAT_SECTION_GUIDE",
        contentKey: "first-base",
        title: "1루 응원석 안내",
        body: "홈팀 응원 구역입니다.",
        imageUrl: "https://example.com/first-base.jpg",
        targetScreen: "SEAT",
        priority: 10,
        active: true,
        createdAt: "2026-07-01T00:00:00.000Z",
        updatedAt: "2026-07-01T00:00:00.000Z",
      },
    ],
  });
  getAdminApprovalsApiMock.mockResolvedValue({
    approvals: [
      {
        approvalId: 10,
        requestType: "PRICING_CHANGE",
        targetId: "policy-1",
        summary: "가격 변경",
        payload: "{\"before\":{\"price\":10000},\"after\":{\"price\":12000}}",
        status: "REQUESTED",
        requestedBy: 1,
        reviewedBy: null,
        reason: null,
        createdAt: "2026-07-01T00:00:00.000Z",
        reviewedAt: null,
        appliedAt: null,
      },
    ],
  });
  getAdminCsvJobsApiMock.mockResolvedValue({
    jobs: [
      {
        jobId: 20,
        jobType: "SEATS",
        fileName: "seats.csv",
        status: "VALIDATED",
        totalRows: 1,
        validRows: 1,
        invalidRows: 0,
        headers: ["section", "row", "seat"],
        previewRows: [],
        failureReport: null,
        appliedRows: 0,
        applyReport: null,
        appliedAt: null,
        createdAt: "2026-07-01T00:00:00.000Z",
      },
    ],
  });
}

describe("AdminBookingOpsPage", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setupApiMocks();
    downloadAdminCsvReportApiMock.mockResolvedValue(new Blob(["csv"]));
  });

  it("renders calendar, notices, approvals and csv jobs", async () => {
    renderPage();

    expect(await screen.findByText("예매 운영/관리자 거버넌스")).toBeTruthy();
    expect(screen.getAllByText("#1 두산 vs LG").length).toBeGreaterThan(0);
    expect(screen.getByText("우천 지연")).toBeTruthy();
    expect(screen.getByText("1루 응원석 안내")).toBeTruthy();
    expect(screen.getByText("가격 변경")).toBeTruthy();
    expect(screen.getByText("변경 diff / payload 보기")).toBeTruthy();
    expect(screen.getByText("price")).toBeTruthy();
    expect(screen.getByText("10000")).toBeTruthy();
    expect(screen.getByText("12000")).toBeTruthy();
    expect(screen.getByText("#20 seats.csv")).toBeTruthy();
  });

  it("creates notice", async () => {
    createAdminBookingNoticeApiMock.mockResolvedValue({
      noticeId: 2,
      title: "결제 장애",
      message: "결제 장애 안내",
      targetScreen: "PAYMENT",
      priority: 5,
      startsAt: "2026-07-01T00:00:00.000Z",
      endsAt: "2026-07-02T00:00:00.000Z",
      active: true,
      createdAt: "2026-07-01T00:00:00.000Z",
      updatedAt: "2026-07-01T00:00:00.000Z",
    });

    renderPage();
    expect(await screen.findByText("우천 지연")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("제목", { selector: "#noticeTitle" }), {
      target: { value: "결제 장애" },
    });
    fireEvent.change(screen.getByLabelText("내용", { selector: "#noticeMessage" }), {
      target: { value: "결제 장애 안내" },
    });
    fireEvent.change(screen.getByLabelText("대상 화면", { selector: "#noticeScreen" }), {
      target: { value: "PAYMENT" },
    });
    fireEvent.change(screen.getByLabelText("노출 시작"), {
      target: { value: "2026-07-01T09:00" },
    });
    fireEvent.change(screen.getByLabelText("노출 종료"), {
      target: { value: "2026-07-02T09:00" },
    });
    fireEvent.click(screen.getByRole("button", { name: "공지 생성" }));

    await waitFor(() => {
      expect(createAdminBookingNoticeApiMock).toHaveBeenCalledWith(
        expect.objectContaining({
          title: "결제 장애",
          targetScreen: "PAYMENT",
        })
      );
    });
  });

  it("approves requested approval", async () => {
    approveAdminApprovalApiMock.mockResolvedValue({
      ...setupApprovedApproval(),
      status: "APPROVED",
    });

    renderPage();
    expect(await screen.findByText("가격 변경")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("승인/반려 사유"), {
      target: { value: "검토 완료" },
    });
    fireEvent.click(screen.getByRole("button", { name: "승인" }));

    await waitFor(() => {
      expect(approveAdminApprovalApiMock).toHaveBeenCalledWith(10, { reason: "검토 완료" });
    });
  });

  it("previews csv content", async () => {
    previewAdminCsvApiMock.mockResolvedValue({
      jobId: 21,
      jobType: "SEATS",
      fileName: "seats.csv",
      status: "FAILED",
      totalRows: 2,
      validRows: 1,
      invalidRows: 1,
      headers: ["section", "row", "seat"],
      previewRows: [
        { rowNumber: 2, values: ["A", "1", "1"], valid: true, error: null },
        { rowNumber: 3, values: ["A", "", "2"], valid: false, error: "빈 컬럼이 있습니다." },
      ],
      failureReport: "row 3: 빈 컬럼이 있습니다.",
      appliedRows: 0,
      applyReport: null,
      appliedAt: null,
      createdAt: "2026-07-01T00:00:00.000Z",
    });

    renderPage();
    expect(await screen.findByText("#20 seats.csv")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("CSV 내용"), {
      target: { value: "section,row,seat\nA,1,1\nA,,2" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Preview 생성" }));

    await waitFor(() => {
      expect(previewAdminCsvApiMock).toHaveBeenCalledWith(
        expect.objectContaining({
          jobType: "SEATS",
          fileName: "seats.csv",
        })
      );
    });
    expect(await screen.findByText("A | 1 | 1")).toBeTruthy();
    expect(screen.getByText("INVALID")).toBeTruthy();
  });

  it("downloads csv report", async () => {
    const hasCreateObjectUrl = "createObjectURL" in URL;
    const hasRevokeObjectUrl = "revokeObjectURL" in URL;
    const originalCreateObjectUrl = URL.createObjectURL;
    const originalRevokeObjectUrl = URL.revokeObjectURL;
    const createObjectUrlMock = vi.fn(() => "blob:csv-report");
    const revokeObjectUrlMock = vi.fn();
    Object.defineProperty(URL, "createObjectURL", {
      configurable: true,
      value: createObjectUrlMock,
    });
    Object.defineProperty(URL, "revokeObjectURL", {
      configurable: true,
      value: revokeObjectUrlMock,
    });
    const anchorClickSpy = vi
      .spyOn(HTMLAnchorElement.prototype, "click")
      .mockImplementation(() => {});

    renderPage();
    expect(await screen.findByText("#20 seats.csv")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "CSV 리포트 다운로드" }));

    await waitFor(() => {
      expect(downloadAdminCsvReportApiMock).toHaveBeenCalledWith(20);
    });
    expect(createObjectUrlMock).toHaveBeenCalled();
    expect(revokeObjectUrlMock).toHaveBeenCalledWith("blob:csv-report");

    anchorClickSpy.mockRestore();
    if (hasCreateObjectUrl) {
      Object.defineProperty(URL, "createObjectURL", {
        configurable: true,
        value: originalCreateObjectUrl,
      });
    } else {
      delete (URL as Partial<typeof URL>).createObjectURL;
    }
    if (hasRevokeObjectUrl) {
      Object.defineProperty(URL, "revokeObjectURL", {
        configurable: true,
        value: originalRevokeObjectUrl,
      });
    } else {
      delete (URL as Partial<typeof URL>).revokeObjectURL;
    }
  });
});

function setupApprovedApproval() {
  return {
    approvalId: 10,
    requestType: "PRICING_CHANGE",
    targetId: "policy-1",
    summary: "가격 변경",
    payload: "{\"before\":{\"price\":10000},\"after\":{\"price\":12000}}",
    status: "REQUESTED",
    requestedBy: 1,
    reviewedBy: 2,
    reason: "검토 완료",
    createdAt: "2026-07-01T00:00:00.000Z",
    reviewedAt: "2026-07-01T00:10:00.000Z",
    appliedAt: null,
  };
}
