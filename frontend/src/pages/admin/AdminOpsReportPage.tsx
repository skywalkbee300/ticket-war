import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  closeAdminSettlementApi,
  getAdminOpsReportApi,
  reconcileAdminPaymentsApi,
  reopenAdminSettlementApi,
  validateAdminSettlementApi,
} from "@/features/admin-report/api/admin-report-api";
import type {
  AdminPaymentReconciliationResponse,
  AdminOpsReportSearchParams,
  AdminOpsReportResponse,
  GameStatus,
} from "@/features/admin-report/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";
import {
  DEFAULT_REPORT_FROM,
  DEFAULT_REPORT_TO,
  downloadTextFile,
  GAME_STATUSES,
  getStatusLabel,
  parseProviderTransactionRows,
  SETTLEMENT_VALIDATION_LABEL,
  toIsoDateTime,
} from "./admin-ops-report-utils";
import { AdminFeedback } from "./components/AdminFeedback";
import { AdminOpsReportContent, AdminOpsReportTable } from "./components/AdminOpsReportContent";

export function AdminOpsReportPage() {
  const requestSequenceRef = useRef(0);
  const [from, setFrom] = useState(DEFAULT_REPORT_FROM);
  const [to, setTo] = useState(DEFAULT_REPORT_TO);
  const [status, setStatus] = useState<"" | GameStatus>("");
  const [report, setReport] = useState<AdminOpsReportResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [settlementReasonByGameId, setSettlementReasonByGameId] = useState<Record<number, string>>(
    {}
  );
  const [reconciliationGameId, setReconciliationGameId] = useState("");
  const [providerCsv, setProviderCsv] = useState(
    "paymentRequestId,status,amount,providerTransactionId,paymentMethodType\npay_1,PAID,100000,tx_1,CARD"
  );
  const [providerParseInfo, setProviderParseInfo] = useState<ReturnType<
    typeof parseProviderTransactionRows
  > | null>(null);
  const [reconciliation, setReconciliation] =
    useState<AdminPaymentReconciliationResponse | null>(null);

  const loadReport = useCallback(
    async (
      params: AdminOpsReportSearchParams = {},
      options: { preserveNotice?: boolean } = {}
    ) => {
      const requestId = requestSequenceRef.current + 1;
      requestSequenceRef.current = requestId;
      setLoading(true);
      setErrorMessage(null);
      if (!options.preserveNotice) {
        setNotice(null);
      }
      setReport(null);

      try {
        const response = await getAdminOpsReportApi(params);
        if (requestSequenceRef.current === requestId) {
          setReport(response);
        }
      } catch (error) {
        if (requestSequenceRef.current === requestId) {
          setErrorMessage(getApiErrorMessage(error, "운영 리포트 조회 중 오류가 발생했습니다."));
        }
      } finally {
        if (requestSequenceRef.current === requestId) {
          setLoading(false);
        }
      }
    },
    []
  );

  useEffect(() => {
    void loadReport({
      from: toIsoDateTime(DEFAULT_REPORT_FROM),
      to: toIsoDateTime(DEFAULT_REPORT_TO),
    });
  }, [loadReport]);

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    void loadReport({
      from: toIsoDateTime(from),
      to: toIsoDateTime(to),
      status,
    });
  };

  const refreshCurrentReport = async () => {
    await loadReport(
      {
        from: toIsoDateTime(from),
        to: toIsoDateTime(to),
        status,
      },
      { preserveNotice: true }
    );
  };

  const handleValidateSettlement = async (gameId: number) => {
    setErrorMessage(null);
    setNotice(null);
    try {
      const response = await validateAdminSettlementApi(gameId);
      setNotice(
        `정산 검증 완료: ${SETTLEMENT_VALIDATION_LABEL[response.validationStatus] ?? response.validationStatus} / 차단 ${response.blockingIssueCount}건`
      );
      await refreshCurrentReport();
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "정산 검증 중 오류가 발생했습니다."));
    }
  };

  const handleCloseSettlement = async (gameId: number) => {
    setErrorMessage(null);
    setNotice(null);
    try {
      await closeAdminSettlementApi(gameId, settlementReasonByGameId[gameId] ?? "");
      setNotice("정산 마감이 완료되었습니다.");
      await refreshCurrentReport();
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "정산 마감 중 오류가 발생했습니다."));
    }
  };

  const handleReopenSettlement = async (gameId: number) => {
    setErrorMessage(null);
    setNotice(null);
    try {
      await reopenAdminSettlementApi(gameId, settlementReasonByGameId[gameId] ?? "");
      setNotice("정산이 재오픈되었습니다.");
      await refreshCurrentReport();
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "정산 재오픈 중 오류가 발생했습니다."));
    }
  };

  const handleReconcile = async () => {
    setErrorMessage(null);
    setNotice(null);
    setReconciliation(null);
    const parseInfo = parseProviderTransactionRows(providerCsv);
    setProviderParseInfo(parseInfo);
    const providerTransactions = parseInfo.transactions;
    if (providerTransactions.length === 0) {
      setErrorMessage(
        parseInfo.errors.length > 0
          ? "대사 가능한 PG 거래가 없습니다. 입력 오류를 먼저 확인해 주세요."
          : "대사할 PG 거래 CSV/TSV를 입력해 주세요."
      );
      return;
    }
    try {
      const response = await reconcileAdminPaymentsApi({
        gameId: reconciliationGameId ? Number(reconciliationGameId) : null,
        from: toIsoDateTime(from) ?? null,
        to: toIsoDateTime(to) ?? null,
        providerTransactions,
      });
      setReconciliation(response);
      setNotice(
        `PG 대사 완료: 매칭 ${response.summary.matchedCount}건 · 이슈 ${response.summary.totalIssueCount}건`
      );
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "PG 대사 중 오류가 발생했습니다."));
    }
  };

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          admin report
        </p>
        <h1 className="section-title mt-3">운영 통계/정산 리포트</h1>
        <p className="section-desc">
          경기별 매출, 환불액, 채널별 판매량, 좌석 등급별 판매율을 한 번에 확인합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">
            운영 콘솔
          </Button>
        </Link>
        <Link to="/admin/sales-channels">
          <Button type="button" variant="ghost">
            판매 채널 운영
          </Button>
        </Link>
        <Link to="/admin/audit-logs">
          <Button type="button" variant="ghost">
            운영 감사로그
          </Button>
        </Link>
      </div>

      <Card
        title="조회 조건"
        description="기본값은 최근 30일~향후 90일입니다. 경기 시작 시각과 경기 상태 기준으로 리포트 범위를 좁힙니다."
      >
        <form className="grid gap-3 md:grid-cols-[1fr_1fr_180px_auto]" onSubmit={handleSubmit}>
          <FormField label="시작일시" htmlFor="reportFrom">
            <Input
              id="reportFrom"
              type="datetime-local"
              value={from}
              onChange={(event) => setFrom(event.target.value)}
            />
          </FormField>
          <FormField label="종료일시" htmlFor="reportTo">
            <Input
              id="reportTo"
              type="datetime-local"
              value={to}
              onChange={(event) => setTo(event.target.value)}
            />
          </FormField>
          <FormField label="경기 상태" htmlFor="reportStatus">
            <select
              id="reportStatus"
              className="h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
              value={status}
              onChange={(event) => setStatus(event.target.value as "" | GameStatus)}
            >
              {GAME_STATUSES.map((item) => (
                <option key={item || "ALL"} value={item}>
                  {item ? getStatusLabel(item) : "전체"}
                </option>
              ))}
            </select>
          </FormField>
          <div className="flex items-end">
            <Button type="submit" disabled={loading}>
              {loading ? "조회 중..." : "리포트 조회"}
            </Button>
          </div>
        </form>
      </Card>

      <AdminFeedback errorMessage={errorMessage} notice={notice} className="mt-4" />

      <Card
        title="PG/환불 대사"
        description="PG 거래 CSV/TSV를 붙여넣어 내부 결제와 누락/중복/금액/상태 불일치를 비교합니다."
        className="mt-4"
      >
        <div className="grid gap-3 lg:grid-cols-[180px_1fr_auto]">
          <FormField label="경기 ID" htmlFor="reconciliationGameId">
            <Input
              id="reconciliationGameId"
              value={reconciliationGameId}
              onChange={(event) => setReconciliationGameId(event.target.value)}
              placeholder="전체"
            />
          </FormField>
          <FormField label="PG 거래 CSV/TSV" htmlFor="providerCsv">
            <textarea
              id="providerCsv"
              className="min-h-28 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
              value={providerCsv}
              onChange={(event) => setProviderCsv(event.target.value)}
            />
          </FormField>
          <div className="flex items-end">
            <Button type="button" onClick={() => void handleReconcile()}>
              대사 실행
            </Button>
          </div>
        </div>
        {providerParseInfo ? (
          <div className="mt-3 rounded-2xl border border-line-200 bg-slate-50 p-3 text-sm text-ink-700">
            <p className="font-semibold text-ink-900">
              입력 파싱 결과: {providerParseInfo.delimiter} · 유효{" "}
              {providerParseInfo.transactions.length}건 · 오류 {providerParseInfo.errors.length}건
            </p>
            {providerParseInfo.errors.length > 0 ? (
              <ul className="mt-2 space-y-1 text-xs text-red-700">
                {providerParseInfo.errors.slice(0, 5).map((error) => (
                  <li key={`${error.rowNumber}-${error.reason}`}>
                    row {error.rowNumber}: {error.reason}
                  </li>
                ))}
              </ul>
            ) : (
              <p className="mt-1 text-xs text-ink-500">
                지원 컬럼: paymentRequestId, status, amount, providerTransactionId,
                paymentMethodType, occurredAt
              </p>
            )}
          </div>
        ) : null}
        {reconciliation ? (
          <div className="mt-4 rounded-2xl border border-line-200 bg-slate-50 p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-sm font-semibold text-ink-900">
                매칭 {reconciliation.summary.matchedCount}건 · 이슈{" "}
                {reconciliation.summary.totalIssueCount}건
              </p>
              <Button
                type="button"
                variant="ghost"
                onClick={() =>
                  downloadTextFile("payment-reconciliation.csv", reconciliation.csvContent)
                }
              >
                CSV 다운로드
              </Button>
            </div>
            <div className="mt-3 grid gap-2 text-xs text-ink-700 md:grid-cols-4">
              <div className="rounded-xl border border-emerald-100 bg-emerald-50 p-3">
                <p className="font-semibold text-emerald-900">정상 매칭</p>
                <p className="mt-1">{reconciliation.summary.matchedCount}건</p>
              </div>
              <div className="rounded-xl border border-red-100 bg-red-50 p-3">
                <p className="font-semibold text-red-900">누락/중복</p>
                <p className="mt-1">
                  내부 누락 {reconciliation.summary.missingInternalCount} · PG 누락{" "}
                  {reconciliation.summary.missingProviderCount} · 중복{" "}
                  {reconciliation.summary.duplicateProviderCount}
                </p>
              </div>
              <div className="rounded-xl border border-amber-100 bg-amber-50 p-3">
                <p className="font-semibold text-amber-900">금액/상태</p>
                <p className="mt-1">
                  금액 {reconciliation.summary.amountMismatchCount} · 상태{" "}
                  {reconciliation.summary.statusMismatchCount}
                </p>
              </div>
              <div className="rounded-xl border border-line-200 bg-white p-3">
                <p className="font-semibold text-ink-900">거래/수단</p>
                <p className="mt-1">
                  거래 ID {reconciliation.summary.transactionIdMismatchCount} · 결제수단{" "}
                  {reconciliation.summary.paymentMethodMismatchCount}
                </p>
              </div>
            </div>
            <AdminOpsReportTable
              title="대사 결과"
              headers={["결제요청", "결과", "내부", "PG", "메시지"]}
              rows={reconciliation.items.slice(0, 20).map((item) => [
                item.paymentRequestId,
                item.result,
                `${item.internalStatus ?? "-"} / ${item.internalAmount ?? "-"} / ${item.internalPaymentMethodType ?? "-"}`,
                `${item.providerStatus ?? "-"} / ${item.providerAmount ?? "-"} / ${item.providerPaymentMethodType ?? "-"}`,
                item.message,
              ])}
              emptyText="대사 결과가 없습니다."
            />
          </div>
        ) : null}
      </Card>

      {report ? (
        <AdminOpsReportContent
          report={report}
          settlementReasonByGameId={settlementReasonByGameId}
          onSettlementReasonChange={(gameId, value) =>
            setSettlementReasonByGameId((current) => ({
              ...current,
              [gameId]: value,
            }))
          }
          onValidateSettlement={handleValidateSettlement}
          onCloseSettlement={handleCloseSettlement}
          onReopenSettlement={handleReopenSettlement}
        />
      ) : null}
    </main>
  );
}
