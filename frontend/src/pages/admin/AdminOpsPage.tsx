import { useCallback, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import {
  adminCancelPaymentApi,
  adminCancelPaymentBatchApi,
  adminForceReleaseReservationApi,
} from "@/features/admin-ops/api/admin-ops-api";
import type { AdminForceReleaseResponse } from "@/features/admin-ops/model/types";
import type { PaymentResultResponse } from "@/features/payment/model/types";
import { ApiError, getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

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

function getAdminOpsErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "COMMON_FORBIDDEN":
        return "관리자 권한이 필요합니다.";
      case "COMMON_NOT_FOUND":
        return "대상을 찾지 못했습니다. ID를 확인해 주세요.";
      case "RESERVATION_NOT_CANCELLABLE":
      case "PAYMENT_ALREADY_FINALIZED":
      case "PAYMENT_INVALID_STATE":
        return error.detail ?? "현재 상태에서는 처리할 수 없습니다.";
      default:
        return getApiErrorMessage(error, fallback);
    }
  }
  return getApiErrorMessage(error, fallback);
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

export function AdminOpsPage() {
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
        setForceReleaseError(getAdminOpsErrorMessage(error, "강제 해제 처리 중 오류가 발생했습니다."));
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
        setSingleCancelError(getAdminOpsErrorMessage(error, "단건 취소/환불 처리 중 오류가 발생했습니다."));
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
        setBatchCancelError(getAdminOpsErrorMessage(error, "배치 취소/환불 처리 중 오류가 발생했습니다."));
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
        <Link to="/admin/tickets/check-in">
          <Button type="button" variant="ghost">
            티켓 검표 콘솔
          </Button>
        </Link>
      </div>

      <section className="grid gap-4">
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
