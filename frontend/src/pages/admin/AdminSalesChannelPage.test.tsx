import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import type { AuthRole } from "@/features/auth/model";
import { AdminSalesChannelPage } from "./AdminSalesChannelPage";

const authState = vi.hoisted(() => ({ role: "OPS_ADMIN" as AuthRole | null }));
const assignAdminGroupBookingRequestApiMock = vi.fn();
const blockAdminGroupBookingRequestApiMock = vi.fn();
const cancelAdminSpecialBookingApiMock = vi.fn();
const confirmAdminGroupBookingPaymentApiMock = vi.fn();
const createAdminSpecialBookingApiMock = vi.fn();
const expireAdminGroupBookingPaymentRequestsApiMock = vi.fn();
const extendAdminGroupBookingBlockApiMock = vi.fn();
const getAdminGroupBookingRequestsApiMock = vi.fn();
const getAdminSpecialBookingsApiMock = vi.fn();
const recommendAdminGroupBookingSeatsApiMock = vi.fn();
const releaseAdminGroupBookingBlockApiMock = vi.fn();
const rejectAdminGroupBookingRequestApiMock = vi.fn();

vi.mock("@/features/sales-channel/api/sales-channel-api", () => ({
  assignAdminGroupBookingRequestApi: (...args: unknown[]) =>
    assignAdminGroupBookingRequestApiMock(...args),
  blockAdminGroupBookingRequestApi: (...args: unknown[]) =>
    blockAdminGroupBookingRequestApiMock(...args),
  cancelAdminSpecialBookingApi: (...args: unknown[]) =>
    cancelAdminSpecialBookingApiMock(...args),
  confirmAdminGroupBookingPaymentApi: (...args: unknown[]) =>
    confirmAdminGroupBookingPaymentApiMock(...args),
  createAdminSpecialBookingApi: (...args: unknown[]) => createAdminSpecialBookingApiMock(...args),
  expireAdminGroupBookingPaymentRequestsApi: (...args: unknown[]) =>
    expireAdminGroupBookingPaymentRequestsApiMock(...args),
  extendAdminGroupBookingBlockApi: (...args: unknown[]) =>
    extendAdminGroupBookingBlockApiMock(...args),
  getAdminGroupBookingRequestsApi: (...args: unknown[]) =>
    getAdminGroupBookingRequestsApiMock(...args),
  getAdminSpecialBookingsApi: (...args: unknown[]) => getAdminSpecialBookingsApiMock(...args),
  recommendAdminGroupBookingSeatsApi: (...args: unknown[]) =>
    recommendAdminGroupBookingSeatsApiMock(...args),
  releaseAdminGroupBookingBlockApi: (...args: unknown[]) =>
    releaseAdminGroupBookingBlockApiMock(...args),
  rejectAdminGroupBookingRequestApi: (...args: unknown[]) =>
    rejectAdminGroupBookingRequestApiMock(...args),
}));

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({ role: authState.role }),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/sales-channels"]}>
      <Routes>
        <Route path="/admin/sales-channels" element={<AdminSalesChannelPage />} />
      </Routes>
    </MemoryRouter>
  );
}

function mockPageData() {
  getAdminGroupBookingRequestsApiMock.mockResolvedValue({
    requests: [
      {
        requestId: 10,
        userId: 20,
        gameId: 1,
        homeTeam: "두산 베어스",
        awayTeam: "LG 트윈스",
        startsAt: "2026-05-01T18:30:00+09:00",
        stadiumName: "잠실 야구장",
        requestedSeatCount: 2,
        preferredSection: "1루",
        preferredGrade: "R",
        budgetPerSeat: 50000,
        contactName: "홍길동",
        contactPhone: "010-0000-0000",
        memo: null,
        status: "REQUESTED",
        assignedReservationIds: [],
        assignedAt: null,
        assignedByAdminId: null,
        expiresAt: null,
        rejectedAt: null,
        rejectionReason: null,
        canceledAt: null,
        cancelReason: null,
        createdAt: "2026-06-01T00:00:00",
      },
    ],
  });
  getAdminSpecialBookingsApiMock.mockResolvedValue({ bookings: [] });
}

describe("AdminSalesChannelPage", () => {
  beforeEach(() => {
    authState.role = "OPS_ADMIN";
    assignAdminGroupBookingRequestApiMock.mockReset();
    blockAdminGroupBookingRequestApiMock.mockReset();
    cancelAdminSpecialBookingApiMock.mockReset();
    confirmAdminGroupBookingPaymentApiMock.mockReset();
    createAdminSpecialBookingApiMock.mockReset();
    expireAdminGroupBookingPaymentRequestsApiMock.mockReset();
    extendAdminGroupBookingBlockApiMock.mockReset();
    getAdminGroupBookingRequestsApiMock.mockReset();
    getAdminSpecialBookingsApiMock.mockReset();
    recommendAdminGroupBookingSeatsApiMock.mockReset();
    releaseAdminGroupBookingBlockApiMock.mockReset();
    rejectAdminGroupBookingRequestApiMock.mockReset();
  });

  it("assigns group booking seats", async () => {
    mockPageData();
    assignAdminGroupBookingRequestApiMock.mockResolvedValueOnce({});

    renderPage();

    expect(await screen.findByText("판매 채널 운영 콘솔")).toBeTruthy();
    fireEvent.change(screen.getAllByLabelText("신청 ID")[1], { target: { value: "10" } });
    fireEvent.change(screen.getAllByLabelText("좌석 ID 목록")[1], {
      target: { value: "101\n102" },
    });
    fireEvent.change(screen.getAllByLabelText("좌석당 가격")[1], { target: { value: "65000" } });
    fireEvent.change(screen.getByLabelText("배정 사유"), { target: { value: "단체 좌석 배정" } });
    fireEvent.click(screen.getByRole("button", { name: "단체 좌석 즉시 배정/발권" }));

    await waitFor(() => {
      expect(assignAdminGroupBookingRequestApiMock).toHaveBeenCalledWith(10, {
        seatIds: [101, 102],
        price: 65000,
        reason: "단체 좌석 배정",
      });
    });
  });

  it("recommends and blocks group booking seats", async () => {
    mockPageData();
    recommendAdminGroupBookingSeatsApiMock.mockResolvedValueOnce({
      requestId: 10,
      requestedSeatCount: 2,
      options: [
        {
          optionId: "101-102",
          summary: "연속 좌석 추천",
          split: false,
          totalPrice: 100000,
          seats: [
            { seatId: 101, section: "A", rowLabel: "1", seatNumber: 1, grade: "R", price: 50000 },
            { seatId: 102, section: "A", rowLabel: "1", seatNumber: 2, grade: "R", price: 50000 },
          ],
        },
      ],
    });
    blockAdminGroupBookingRequestApiMock.mockResolvedValueOnce({});

    renderPage();

    expect(await screen.findByText("단체 좌석 추천/임시 블록")).toBeTruthy();
    fireEvent.change(screen.getByLabelText("추천 조회 신청 ID"), { target: { value: "10" } });
    fireEvent.click(screen.getByRole("button", { name: "추천안 조회" }));

    expect(await screen.findByText("연속 좌석 추천 (연속)")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "이 추천안으로 블록 준비" }));
    fireEvent.change(screen.getByLabelText("블록 사유"), { target: { value: "단체 결제 요청" } });
    fireEvent.click(screen.getByRole("button", { name: "단체 좌석 임시 블록" }));

    await waitFor(() => {
      expect(blockAdminGroupBookingRequestApiMock).toHaveBeenCalledWith(10, {
        seatIds: [101, 102],
        price: null,
        expiresInMinutes: 120,
        reason: "단체 결제 요청",
      });
    });
  });

  it("issues box office booking", async () => {
    mockPageData();
    createAdminSpecialBookingApiMock.mockResolvedValueOnce({});

    renderPage();

    expect(await screen.findByText("현장 예매/매표소 발권")).toBeTruthy();
    fireEvent.change(screen.getByLabelText("경기 ID"), { target: { value: "1" } });
    fireEvent.change(screen.getByLabelText("좌석 ID"), { target: { value: "101" } });
    fireEvent.change(screen.getByLabelText("사용자 ID"), { target: { value: "20" } });
    fireEvent.change(screen.getByLabelText("발권 사유"), { target: { value: "현장 판매" } });
    fireEvent.click(screen.getByRole("button", { name: "현장 발권" }));

    await waitFor(() => {
      expect(createAdminSpecialBookingApiMock).toHaveBeenCalledWith({
        gameId: 1,
        seatId: 101,
        userId: 20,
        channel: "BOX_OFFICE",
        price: null,
        reason: "현장 판매",
      });
    });
  });

  it("cancels special booking", async () => {
    mockPageData();
    cancelAdminSpecialBookingApiMock.mockResolvedValueOnce({});

    renderPage();

    expect(await screen.findByRole("heading", { name: "현장/특수 예매 취소" })).toBeTruthy();
    fireEvent.change(screen.getByLabelText("예약 ID"), { target: { value: "1001" } });
    fireEvent.change(screen.getByLabelText("취소 사유"), { target: { value: "현장 취소" } });
    fireEvent.click(screen.getByRole("button", { name: "현장/특수 예매 취소" }));

    await waitFor(() => {
      expect(cancelAdminSpecialBookingApiMock).toHaveBeenCalledWith(1001, {
        reason: "현장 취소",
      });
    });
  });

  it("hides group booking write actions from box office admin", async () => {
    authState.role = "BOX_OFFICE_ADMIN";
    mockPageData();

    renderPage();

    expect(await screen.findByText("판매 채널 운영 콘솔")).toBeTruthy();
    expect(screen.queryByText("단체 좌석 배정")).toBeNull();
    expect(screen.queryByRole("button", { name: "신청 거절" })).toBeNull();
    expect(screen.getByText("단체 관람 관리 권한 안내")).toBeTruthy();
    expect(screen.getByText("현장 예매/매표소 발권")).toBeTruthy();
  });
});
