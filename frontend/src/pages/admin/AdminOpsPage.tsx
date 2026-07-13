import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  adminCancelPaymentApi,
  adminCancelPaymentBatchApi,
  adminForceReleaseReservationApi,
} from "@/features/admin-ops/api/admin-ops-api";
import type { AdminForceReleaseResponse } from "@/features/admin-ops/model/types";
import { getAdminOpsDashboardApi } from "@/features/admin-report/api/admin-report-api";
import type { AdminOpsDashboardResponse } from "@/features/admin-report/model/types";
import type { PaymentResultResponse } from "@/features/payment/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";
import { KafkaOperationsPanel } from "@/pages/admin/components/KafkaOperationsPanel";
import { PaymentSagaOperationsPanel } from "@/pages/admin/components/PaymentSagaOperationsPanel";

function parseReservationId(value: string): number | null {
  const parsed = Number(value);
  if (!Number.isInteger(parsed) || parsed <= 0) {
    return null;
  }
  return parsed;
}

function parsePaymentRequestIds(value: string): string[] {
  return Array.from(
    new Set(
      value
        .split(/[\s,\n\r]+/)
        .map((id) => id.trim())
        .filter(Boolean)
    )
  );
}

function formatDate(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return parsed.toLocaleString();
}

function formatCurrency(value: number): string {
  return value.toLocaleString("ko-KR") + "원";
}

function openStatusLabel(status: string): string {
  const labels: Record<string, string> = {
    SCHEDULED: "예정",
    OPEN: "진행 중",
    CLOSED: "마감",
    CANCELED: "취소",
    POSTPONED: "연기",
  };
  return labels[status] ?? status;
}

export function AdminOpsPage() {
  const [dashboard, setDashboard] = useState<AdminOpsDashboardResponse | null>(null);
  const [dashboardError, setDashboardError] = useState<string | null>(null);

  const [reservationId, setReservationId] = useState("");
  const [forceReleaseReason, setForceReleaseReason] = useState("");
  const [forceReleaseLoading, setForceReleaseLoading] = useState(false);
  const [forceReleaseError, setForceReleaseError] = useState<string | null>(null);
  const [forceReleaseResult, setForceReleaseResult] = useState<AdminForceReleaseResponse | null>(
    null
  );

  const [paymentRequestId, setPaymentRequestId] = useState("");
  const [singleCancelReason, setSingleCancelReason] = useState("");
  const [singleCancelLoading, setSingleCancelLoading] = useState(false);
  const [singleCancelError, setSingleCancelError] = useState<string | null>(null);
  const [singleCancelResult, setSingleCancelResult] = useState<PaymentResultResponse | null>(null);

  const [batchPaymentRequestIds, setBatchPaymentRequestIds] = useState("");
  const [batchCancelReason, setBatchCancelReason] = useState("");
  const [batchCancelLoading, setBatchCancelLoading] = useState(false);
  const [batchCancelError, setBatchCancelError] = useState<string | null>(null);
  const [batchCancelResults, setBatchCancelResults] = useState<PaymentResultResponse[]>([]);

  const parsedBatchIds = useMemo(
    () => parsePaymentRequestIds(batchPaymentRequestIds),
    [batchPaymentRequestIds]
  );

  const loadDashboard = useCallback(async () => {
    setDashboardError(null);
    try {
      const response = await getAdminOpsDashboardApi();
      setDashboard(response);
    } catch (error) {
      setDashboardError(getApiErrorMessage(error, "운영 대시보드를 조회하는 중 오류가 발생했습니다."));
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const handleForceRelease = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const parsedId = parseReservationId(reservationId);
      const reason = forceReleaseReason.trim();

      if (parsedId === null) {
        setForceReleaseError("예약 ID는 1 이상의 정수여야 합니다.");
        return;
      }
      if (!reason) {
        setForceReleaseError("강제 해제 사유를 입력해 주세요.");
        return;
      }

      setForceReleaseLoading(true);
      setForceReleaseError(null);
      setForceReleaseResult(null);

      try {
        const response = await adminForceReleaseReservationApi(parsedId, { reason });
        setForceReleaseResult(response);
      } catch (error) {
        setForceReleaseError(getApiErrorMessage(error, "강제 해제 처리 중 오류가 발생했습니다."));
      } finally {
        setForceReleaseLoading(false);
      }
    },
    [forceReleaseReason, reservationId]
  );

  const handleSingleCancel = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const id = paymentRequestId.trim();
      const reason = singleCancelReason.trim();

      if (!id) {
        setSingleCancelError("결제 요청 ID를 입력해 주세요.");
        return;
      }
      if (!reason) {
        setSingleCancelError("취소/환불 사유를 입력해 주세요.");
        return;
      }

      setSingleCancelLoading(true);
      setSingleCancelError(null);
      setSingleCancelResult(null);

      try {
        const response = await adminCancelPaymentApi(id, { reason });
        setSingleCancelResult(response);
      } catch (error) {
        setSingleCancelError(getApiErrorMessage(error, "단건 취소/환불 처리 중 오류가 발생했습니다."));
      } finally {
        setSingleCancelLoading(false);
      }
    },
    [paymentRequestId, singleCancelReason]
  );

  const handleBatchCancel = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const reason = batchCancelReason.trim();

      if (parsedBatchIds.length === 0) {
        setBatchCancelError("결제 요청 ID를 1개 이상 입력해 주세요.");
        return;
      }
      if (!reason) {
        setBatchCancelError("배치 취소/환불 사유를 입력해 주세요.");
        return;
      }

      setBatchCancelLoading(true);
      setBatchCancelError(null);
      setBatchCancelResults([]);

      try {
        const response = await adminCancelPaymentBatchApi({
          paymentRequestIds: parsedBatchIds,
          reason,
        });
        setBatchCancelResults(response.payments);
      } catch (error) {
        setBatchCancelError(getApiErrorMessage(error, "배치 취소/환불 처리 중 오류가 발생했습니다."));
      } finally {
        setBatchCancelLoading(false);
      }
    },
    [batchCancelReason, parsedBatchIds]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">admin</p>
        <h1 className="section-title mt-3">운영 수동조치 콘솔</h1>
        <p className="section-desc">
          장애 대응과 민원 처리 시 예약 강제 해제, 관리자 결제 취소/환불을 수동으로 실행합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/admin/policies">
          <Button type="button" variant="ghost">
            관리자 정책 페이지
          </Button>
        </Link>
        <Link to="/admin/games">
          <Button type="button" variant="ghost">
            경기/좌석 운영 관리
          </Button>
        </Link>
        <Link to="/admin/sales-channels">
          <Button type="button" variant="ghost">
            판매 채널 운영
          </Button>
        </Link>
        <Link to="/admin/reports/ops">
          <Button type="button" variant="ghost">
            운영 통계/정산 리포트
          </Button>
        </Link>
        <Link to="/admin/support">
          <Button type="button" variant="ghost">
            고객지원/알림 운영
          </Button>
        </Link>
        <Link to="/admin/tickets/check-in">
          <Button type="button" variant="ghost">
            티켓 검표 콘솔
          </Button>
        </Link>
        <Link to="/admin/traffic-security">
          <Button type="button" variant="ghost">
            입장/보안/트래픽 방어
          </Button>
        </Link>
        <Link to="/admin/audit-logs">
          <Button type="button" variant="ghost">
            운영 감사로그
          </Button>
        </Link>
      </div>

      <section className="mb-6 grid gap-4 lg:grid-cols-4">
        <Card title="오늘 매출" description="성공 결제 기준 총매출/환불/순매출">
          {dashboard ? (
            <div className="space-y-1 text-sm text-ink-700">
              <p className="text-2xl font-bold text-ink-900">
                {formatCurrency(dashboard.money.netRevenue)}
              </p>
              <p>총매출: {formatCurrency(dashboard.money.grossRevenue)}</p>
              <p>환불: {formatCurrency(dashboard.money.refundAmount)}</p>
              <p>성공 결제: {dashboard.money.successfulPaymentCount}건</p>
            </div>
          ) : (
            <p className="text-sm text-ink-500">대시보드 로딩 중...</p>
          )}
        </Card>

        <Card title="대기열" description="경기별 좌석 선택방 slot 합산">
          {dashboard ? (
            <div className="space-y-1 text-sm text-ink-700">
              <p className="text-2xl font-bold text-ink-900">
                {dashboard.queue.activePermits}/{dashboard.queue.maxConcurrentPermits}
              </p>
              <p>대기: {dashboard.queue.waitingPermits}명</p>
              <p>가용 slot: {dashboard.queue.availablePermits}</p>
            </div>
          ) : (
            <p className="text-sm text-ink-500">대기열 집계 중...</p>
          )}
        </Card>

        <Card title="실패/문의" description="결제 실패율, 알림 실패, 미처리 문의">
          {dashboard ? (
            <div className="space-y-1 text-sm text-ink-700">
              <p>결제 실패: {dashboard.failures.paymentFailureCount}건</p>
              <p>결제 실패율: {dashboard.failures.paymentFailureRate}%</p>
              <p>알림 실패: {dashboard.failures.notificationFailureCount}건</p>
              <p>미처리 문의: {dashboard.failures.pendingInquiryCount}건</p>
            </div>
          ) : (
            <p className="text-sm text-ink-500">실패 지표 집계 중...</p>
          )}
        </Card>

        <Card title="관측 metric" description="Micrometer counter 기준">
          {dashboard ? (
            <ul className="space-y-1 text-xs text-ink-700">
              {dashboard.metrics.map((metric) => (
                <li key={metric.name}>
                  <span className="font-semibold text-ink-900">{metric.name}</span> ·{" "}
                  {metric.description}
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-sm text-ink-500">metric 목록 로딩 중...</p>
          )}
        </Card>
      </section>

      {dashboardError ? <p className="mb-4 text-sm text-red-600">{dashboardError}</p> : null}

      {dashboard ? (
        <Card title="경기별 오픈 상태 요약" description="최근 등록 경기 기준으로 예매 오픈 상태를 빠르게 확인합니다.">
          <div className="grid gap-2 md:grid-cols-2 xl:grid-cols-3">
            {dashboard.games.map((game) => (
              <article key={game.gameId} className="rounded-xl border border-line-200 p-3 text-sm">
                <p className="font-semibold text-ink-900">
                  #{game.gameId} {game.gameLabel}
                </p>
                <p className="text-ink-600">{game.stadiumName}</p>
                <p className="mt-1 text-ink-700">
                  {formatDate(game.startsAt)} · {openStatusLabel(game.openStatus)}
                </p>
              </article>
            ))}
          </div>
          <div className="mt-4">
            <Button type="button" variant="ghost" onClick={() => void loadDashboard()}>
              대시보드 새로고침
            </Button>
          </div>
        </Card>
      ) : null}

      <section className="mt-6">
        <KafkaOperationsPanel />
      </section>

      <section className="mt-6">
        <PaymentSagaOperationsPanel />
      </section>

      <section className="mt-6 grid gap-4">
        <Card
          title="예약 강제 해제"
          description="예약 ID 기준으로 즉시 좌석을 반환하고 예약 상태를 실패로 전환합니다."
        >
          <form className="grid gap-3 md:grid-cols-[220px_1fr_auto]" onSubmit={handleForceRelease}>
            <FormField label="예약 ID" htmlFor="forceReleaseReservationId">
              <Input
                id="forceReleaseReservationId"
                type="number"
                min={1}
                value={reservationId}
                onChange={(event) => {
                  setReservationId(event.target.value);
                  setForceReleaseError(null);
                }}
                placeholder="예: 1001"
              />
            </FormField>

            <FormField label="사유" htmlFor="forceReleaseReason">
              <Input
                id="forceReleaseReason"
                value={forceReleaseReason}
                onChange={(event) => {
                  setForceReleaseReason(event.target.value);
                  setForceReleaseError(null);
                }}
                placeholder="예: 결제 실패로 인한 좌석 복구"
              />
            </FormField>

            <div className="flex items-end">
              <Button type="submit" disabled={forceReleaseLoading}>
                {forceReleaseLoading ? "처리 중..." : "강제 해제 실행"}
              </Button>
            </div>
          </form>

          {forceReleaseError ? <p className="mt-3 text-sm text-red-600">{forceReleaseError}</p> : null}

          {forceReleaseResult ? (
            <ul className="mt-3 rounded-xl border border-line-200 bg-slate-50 p-3 text-sm text-ink-700">
              <li>reservationId: {forceReleaseResult.reservationId}</li>
              <li>gameId: {forceReleaseResult.gameId}</li>
              <li>seatId: {forceReleaseResult.seatId}</li>
              <li>reservationStatus: {forceReleaseResult.reservationStatus}</li>
              <li>seatStatus: {forceReleaseResult.seatStatus}</li>
              <li>executedAt: {formatDate(forceReleaseResult.executedAt)}</li>
              <li>reason: {forceReleaseResult.reason}</li>
            </ul>
          ) : null}
        </Card>

        <Card
          title="관리자 결제 취소/환불 (단건)"
          description="결제 요청 ID 하나를 지정해 취소/환불 보상을 처리합니다."
        >
          <form className="grid gap-3 md:grid-cols-[280px_1fr_auto]" onSubmit={handleSingleCancel}>
            <FormField label="결제 요청 ID" htmlFor="singlePaymentRequestId">
              <Input
                id="singlePaymentRequestId"
                value={paymentRequestId}
                onChange={(event) => {
                  setPaymentRequestId(event.target.value);
                  setSingleCancelError(null);
                }}
                placeholder="예: pay_8e6a5f594afc4f2f8af72a721c5f9dc9"
              />
            </FormField>

            <FormField label="사유" htmlFor="singleCancelReason">
              <Input
                id="singleCancelReason"
                value={singleCancelReason}
                onChange={(event) => {
                  setSingleCancelReason(event.target.value);
                  setSingleCancelError(null);
                }}
                placeholder="예: PG 성공 콜백 누락 보상 처리"
              />
            </FormField>

            <div className="flex items-end">
              <Button type="submit" disabled={singleCancelLoading}>
                {singleCancelLoading ? "처리 중..." : "단건 취소/환불 실행"}
              </Button>
            </div>
          </form>

          {singleCancelError ? <p className="mt-3 text-sm text-red-600">{singleCancelError}</p> : null}

          {singleCancelResult ? (
            <ul className="mt-3 rounded-xl border border-line-200 bg-slate-50 p-3 text-sm text-ink-700">
              <li>paymentRequestId: {singleCancelResult.paymentRequestId}</li>
              <li>paymentStatus: {singleCancelResult.paymentStatus}</li>
              <li>reservationStatus: {singleCancelResult.reservationStatus}</li>
              <li>seatStatus: {singleCancelResult.seatStatus}</li>
              <li>respondedAt: {formatDate(singleCancelResult.respondedAt)}</li>
            </ul>
          ) : null}
        </Card>

        <Card
          title="관리자 결제 취소/환불 (배치)"
          description="결제 요청 ID 여러 건을 한 번에 취소/환불 처리합니다. 줄바꿈/쉼표로 구분해 입력하세요."
        >
          <form className="space-y-3" onSubmit={handleBatchCancel}>
            <FormField
              label="결제 요청 ID 목록"
              htmlFor="batchPaymentRequestIds"
              helperText={`파싱된 ID 수: ${parsedBatchIds.length}`}
            >
              <textarea
                id="batchPaymentRequestIds"
                className="min-h-28 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                value={batchPaymentRequestIds}
                onChange={(event) => {
                  setBatchPaymentRequestIds(event.target.value);
                  setBatchCancelError(null);
                }}
                placeholder={"pay_xxx\npay_yyy"}
              />
            </FormField>

            <FormField label="사유" htmlFor="batchCancelReason">
              <Input
                id="batchCancelReason"
                value={batchCancelReason}
                onChange={(event) => {
                  setBatchCancelReason(event.target.value);
                  setBatchCancelError(null);
                }}
                placeholder="예: 웹훅 장애로 인한 수동 보상"
              />
            </FormField>

            <Button type="submit" disabled={batchCancelLoading}>
              {batchCancelLoading ? "처리 중..." : "배치 취소/환불 실행"}
            </Button>
          </form>

          {batchCancelError ? <p className="mt-3 text-sm text-red-600">{batchCancelError}</p> : null}

          {batchCancelResults.length > 0 ? (
            <div className="mt-3">
              <p className="mb-2 text-sm font-medium text-ink-900">
                처리 결과: {batchCancelResults.length}건
              </p>
              <ul className="space-y-2">
                {batchCancelResults.map((item) => (
                  <li
                    key={item.paymentRequestId}
                    className="rounded-lg border border-line-200 bg-slate-50 p-3 text-sm text-ink-700"
                  >
                    <p className="font-medium text-ink-900">{item.paymentRequestId}</p>
                    <p>
                      payment={item.paymentStatus} / reservation={item.reservationStatus} / seat=
                      {item.seatStatus}
                    </p>
                    <p>respondedAt: {formatDate(item.respondedAt)}</p>
                  </li>
                ))}
              </ul>
            </div>
          ) : null}
        </Card>
      </section>
    </main>
  );
}
