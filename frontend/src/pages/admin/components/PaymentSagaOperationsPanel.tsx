import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { useCallback, useEffect, useState } from "react";
import {
  compensateAdminPaymentSagaApi,
  getAdminPaymentSagasApi,
  retryAdminPaymentSagaApi,
} from "@/features/admin-ops/api/admin-ops-api";
import type { PaymentSagaListResponse } from "@/features/admin-ops/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

function formatDate(value: string | null): string {
  if (!value) return "-";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : formatKoreaDateTime(date);
}

export function PaymentSagaOperationsPanel() {
  const [sagas, setSagas] = useState<PaymentSagaListResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [workingId, setWorkingId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setSagas(await getAdminPaymentSagasApi("MANUAL_REQUIRED"));
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, "결제 Saga 상태를 불러오지 못했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const retry = useCallback(
    async (paymentRequestId: string) => {
      if (!window.confirm(`${paymentRequestId}의 마지막 실패 이벤트를 다시 처리할까요?`)) return;
      setWorkingId(paymentRequestId);
      setError(null);
      setNotice(null);
      try {
        await retryAdminPaymentSagaApi(paymentRequestId);
        setNotice(`${paymentRequestId} 재처리를 요청했습니다.`);
        await load();
      } catch (requestError) {
        setError(getApiErrorMessage(requestError, "Saga 재처리에 실패했습니다."));
      } finally {
        setWorkingId(null);
      }
    },
    [load]
  );

  const compensate = useCallback(
    async (paymentRequestId: string) => {
      const reason = window.prompt("강제 결제 취소/환불 사유를 입력해 주세요.");
      if (!reason?.trim()) return;
      if (!window.confirm(`${paymentRequestId} 결제를 강제로 보상 처리할까요?`)) return;
      setWorkingId(paymentRequestId);
      setError(null);
      setNotice(null);
      try {
        await compensateAdminPaymentSagaApi(paymentRequestId, reason.trim());
        setNotice(`${paymentRequestId} 보상 처리를 요청했습니다.`);
        await load();
      } catch (requestError) {
        setError(getApiErrorMessage(requestError, "Saga 보상 처리에 실패했습니다."));
      } finally {
        setWorkingId(null);
      }
    },
    [load]
  );

  return (
    <Card
      title="결제 Saga 수동 복구"
      description="결제 성공 이후 예약 확정 또는 티켓 발급이 중단된 건을 재처리하거나 보상합니다."
    >
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <p className="text-xs text-ink-500">
          마지막 조회: {sagas ? formatDate(sagas.observedAt) : "-"}
        </p>
        <Button type="button" variant="ghost" disabled={loading} onClick={() => void load()}>
          {loading ? "조회 중..." : "Saga 새로고침"}
        </Button>
      </div>

      {error ? <p role="alert" className="mb-3 text-sm font-semibold text-red-700">{error}</p> : null}
      {notice ? <p role="status" className="mb-3 text-sm font-semibold text-emerald-700">{notice}</p> : null}
      {sagas?.items.length === 0 ? (
        <p className="rounded-xl bg-emerald-50 p-3 text-sm text-emerald-800">
          현재 수동 복구가 필요한 결제 Saga가 없습니다.
        </p>
      ) : null}

      <ul className="space-y-3">
        {sagas?.items.map((saga) => (
          <li key={saga.id} className="rounded-xl border border-amber-200 bg-amber-50/50 p-4">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div>
                <p className="text-xs font-bold uppercase tracking-wide text-amber-800">
                  {saga.currentStep} · {saga.failureService ?? "unknown service"}
                </p>
                <p className="mt-1 font-extrabold text-ink-900">{saga.paymentRequestId}</p>
                <p className="text-xs text-ink-600">
                  예약 #{saga.reservationId} · 경기 #{saga.gameId} · 좌석 #{saga.seatId}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <Button
                  type="button"
                  variant="ghost"
                  disabled={workingId !== null}
                  onClick={() => void retry(saga.paymentRequestId)}
                >
                  {workingId === saga.paymentRequestId ? "처리 중..." : "마지막 이벤트 재처리"}
                </Button>
                <Button
                  type="button"
                  variant="danger"
                  disabled={workingId !== null}
                  onClick={() => void compensate(saga.paymentRequestId)}
                >
                  강제 보상
                </Button>
              </div>
            </div>
            <p className="mt-3 rounded-lg bg-white p-2 text-xs text-amber-950">
              {saga.failureReason ?? "실패 사유가 기록되지 않았습니다."}
            </p>
            <p className="mt-2 text-xs text-ink-500">
              이벤트 {saga.lastEventType ?? "-"} · 재시도 {saga.retryCount}회 · 업데이트 {formatDate(saga.updatedAt)}
            </p>
          </li>
        ))}
      </ul>
    </Card>
  );
}
