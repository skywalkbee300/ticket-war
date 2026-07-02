import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminOpsReportPage } from "./AdminOpsReportPage";

const getAdminOpsReportApiMock = vi.fn();
const validateAdminSettlementApiMock = vi.fn();
const closeAdminSettlementApiMock = vi.fn();
const reopenAdminSettlementApiMock = vi.fn();
const reconcileAdminPaymentsApiMock = vi.fn();

vi.mock("@/features/admin-report/api/admin-report-api", () => ({
  getAdminOpsReportApi: (...args: unknown[]) => getAdminOpsReportApiMock(...args),
  validateAdminSettlementApi: (...args: unknown[]) => validateAdminSettlementApiMock(...args),
  closeAdminSettlementApi: (...args: unknown[]) => closeAdminSettlementApiMock(...args),
  reopenAdminSettlementApi: (...args: unknown[]) => reopenAdminSettlementApiMock(...args),
  reconcileAdminPaymentsApi: (...args: unknown[]) => reconcileAdminPaymentsApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/reports/ops"]}>
      <Routes>
        <Route path="/admin/reports/ops" element={<AdminOpsReportPage />} />
      </Routes>
    </MemoryRouter>
  );
}

function mockReport(gameOverrides: Partial<{ homeTeam: string; awayTeam: string }> = {}) {
  return {
    from: null,
    to: null,
    gameStatus: null,
    totals: {
      gameCount: 1,
      soldTicketCount: 12,
      cancelledTicketCount: 2,
      grossRevenue: 1200000,
      refundAmount: 150000,
      netRevenue: 1050000,
    },
    games: [
      {
        gameId: 1,
        homeTeam: gameOverrides.homeTeam ?? "두산 베어스",
        awayTeam: gameOverrides.awayTeam ?? "LG 트윈스",
        stadiumName: "잠실 야구장",
        startsAt: "2026-06-20T18:30:00+09:00",
        status: "SCHEDULED",
        totalSeatCount: 100,
        soldTicketCount: 12,
        cancelledTicketCount: 2,
        grossRevenue: 1200000,
        refundAmount: 150000,
        netRevenue: 1050000,
        settlementStatus: "OPEN",
        settlementValidationStatus: "WARNING",
        settlementClosedAt: null,
        channelReports: [
          {
            channel: "ONLINE",
            soldTicketCount: 10,
            cancelledTicketCount: 1,
            grossRevenue: 1000000,
            refundAmount: 50000,
            netRevenue: 950000,
          },
          {
            channel: "BOX_OFFICE",
            soldTicketCount: 2,
            cancelledTicketCount: 1,
            grossRevenue: 200000,
            refundAmount: 100000,
            netRevenue: 100000,
          },
        ],
        seatGradeReports: [
          {
            grade: "R",
            totalSeatCount: 40,
            soldSeatCount: 10,
            salesRate: 25,
            grossRevenue: 1000000,
            refundAmount: 50000,
            netRevenue: 950000,
          },
        ],
      },
    ],
  };
}

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((promiseResolve) => {
    resolve = promiseResolve;
  });
  return { promise, resolve };
}

describe("AdminOpsReportPage", () => {
  beforeEach(() => {
    getAdminOpsReportApiMock.mockReset();
    validateAdminSettlementApiMock.mockReset();
    closeAdminSettlementApiMock.mockReset();
    reopenAdminSettlementApiMock.mockReset();
    reconcileAdminPaymentsApiMock.mockReset();
  });

  it("renders ops report summary and game details", async () => {
    getAdminOpsReportApiMock.mockResolvedValueOnce(mockReport());

    renderPage();

    expect(await screen.findByText("운영 통계/정산 리포트")).toBeTruthy();
    expect(getAdminOpsReportApiMock).toHaveBeenCalledWith({
      from: expect.any(String),
      to: expect.any(String),
    });
    expect(screen.getAllByText("1,050,000원").length).toBeGreaterThan(0);
    expect(screen.getByText("#1 두산 베어스 vs LG 트윈스")).toBeTruthy();
    expect(screen.getByText("온라인")).toBeTruthy();
    expect(screen.getByText("현장")).toBeTruthy();
    expect(screen.getByText("25.00%")).toBeTruthy();
    expect(screen.getByText("정산 정산 전 · 검증 주의")).toBeTruthy();
  });

  it("submits filters", async () => {
    getAdminOpsReportApiMock.mockResolvedValue(mockReport());

    renderPage();

    expect(await screen.findByText("#1 두산 베어스 vs LG 트윈스")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("경기 상태"), {
      target: { value: "SCHEDULED" },
    });
    fireEvent.change(screen.getByLabelText("시작일시"), {
      target: { value: "2026-06-01T00:00" },
    });
    fireEvent.click(screen.getByRole("button", { name: "리포트 조회" }));

    await waitFor(() => {
      expect(getAdminOpsReportApiMock).toHaveBeenLastCalledWith({
        from: expect.any(String),
        to: expect.any(String),
        status: "SCHEDULED",
      });
    });
  });

  it("ignores stale report responses", async () => {
    const firstRequest = deferred<ReturnType<typeof mockReport>>();
    const secondRequest = deferred<ReturnType<typeof mockReport>>();
    getAdminOpsReportApiMock
      .mockReturnValueOnce(firstRequest.promise)
      .mockReturnValueOnce(secondRequest.promise);

    renderPage();

    fireEvent.change(screen.getByLabelText("경기 상태"), {
      target: { value: "SCHEDULED" },
    });
    fireEvent.submit(screen.getByLabelText("경기 상태").closest("form")!);

    await act(async () => {
      secondRequest.resolve(mockReport({ homeTeam: "최신 홈" }));
      await secondRequest.promise;
    });

    expect(await screen.findByText("#1 최신 홈 vs LG 트윈스")).toBeTruthy();

    await act(async () => {
      firstRequest.resolve(mockReport({ homeTeam: "이전 홈" }));
      await firstRequest.promise;
    });

    await waitFor(() => {
      expect(screen.queryByText("#1 이전 홈 vs LG 트윈스")).toBeNull();
      expect(screen.getByText("#1 최신 홈 vs LG 트윈스")).toBeTruthy();
    });
  });

  it("runs settlement validation and refreshes report", async () => {
    getAdminOpsReportApiMock.mockResolvedValue(mockReport());
    validateAdminSettlementApiMock.mockResolvedValueOnce({
      gameId: 1,
      validationStatus: "PASS",
      blockingIssueCount: 0,
      warningIssueCount: 0,
      issues: [],
    });

    renderPage();

    expect(await screen.findByText("#1 두산 베어스 vs LG 트윈스")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "검증" }));

    await waitFor(() => {
      expect(validateAdminSettlementApiMock).toHaveBeenCalledWith(1);
    });
    expect(await screen.findByText("정산 검증 완료: 통과 / 차단 0건")).toBeTruthy();
  });

  it("runs payment reconciliation from csv", async () => {
    getAdminOpsReportApiMock.mockResolvedValue(mockReport());
    reconcileAdminPaymentsApiMock.mockResolvedValueOnce({
      summary: {
        matchedCount: 1,
        missingInternalCount: 0,
        missingProviderCount: 0,
        amountMismatchCount: 0,
        statusMismatchCount: 0,
        duplicateProviderCount: 0,
        transactionIdMismatchCount: 0,
        paymentMethodMismatchCount: 0,
        totalIssueCount: 0,
      },
      items: [
        {
          paymentRequestId: "pay_1",
          providerTransactionId: "tx_1",
          result: "MATCHED",
          internalStatus: "PAID",
          providerStatus: "PAID",
          internalAmount: 100000,
          providerAmount: 100000,
          internalPaymentMethodType: "CARD",
          providerPaymentMethodType: "CARD",
          message: "정상 매칭되었습니다.",
        },
      ],
      csvContent: "paymentRequestId,result\npay_1,MATCHED\n",
    });

    renderPage();

    expect(await screen.findByText("PG/환불 대사")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "대사 실행" }));

    await waitFor(() => {
      expect(reconcileAdminPaymentsApiMock).toHaveBeenCalledWith(
        expect.objectContaining({
          providerTransactions: [
            expect.objectContaining({
              paymentRequestId: "pay_1",
              status: "PAID",
              amount: 100000,
              providerTransactionId: "tx_1",
            }),
          ],
        })
      );
    });
    expect(await screen.findByText("매칭 1건 · 이슈 0건")).toBeTruthy();
    expect(screen.getByText("입력 파싱 결과: CSV · 유효 1건 · 오류 0건")).toBeTruthy();
    expect(screen.getByText("정상 매칭")).toBeTruthy();
  });

  it("shows provider transaction parse errors before reconciliation", async () => {
    getAdminOpsReportApiMock.mockResolvedValue(mockReport());

    renderPage();

    expect(await screen.findByText("PG/환불 대사")).toBeTruthy();
    fireEvent.change(screen.getByLabelText("PG 거래 CSV/TSV"), {
      target: {
        value: "paymentRequestId\tstatus\tamount\tproviderTransactionId\npay_bad\tPAID\tNaN\ttx_bad",
      },
    });
    fireEvent.click(screen.getByRole("button", { name: "대사 실행" }));

    expect(await screen.findByText("입력 파싱 결과: TSV · 유효 0건 · 오류 1건")).toBeTruthy();
    expect(screen.getByText("row 2: amount가 숫자가 아닙니다.")).toBeTruthy();
    expect(reconcileAdminPaymentsApiMock).not.toHaveBeenCalled();
  });
});
