import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { useCallback, useEffect, useState } from "react";
import {
  getAdminMsaKafkaOpsApi,
  retryAdminMsaKafkaFailedEventApi,
} from "@/features/admin-ops/api/admin-ops-api";
import type {
  AdminMsaKafkaOpsOverview,
  KafkaFailedEventItem,
} from "@/features/admin-ops/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

function formatDate(value: string | null): string {
  if (!value) return "-";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : formatKoreaDateTime(date);
}

function recoveryLabel(event: KafkaFailedEventItem): string {
  if (event.consumerName.includes("reservation")) return "예약 확정/해제 단계";
  if (event.consumerName.includes("ticket")) return "티켓 발급/취소 단계";
  if (event.consumerName.includes("notification")) return "사용자 알림 단계";
  if (event.consumerName.includes("reporting")) return "운영 통계 반영 단계";
  return "이벤트 소비 단계";
}

export function KafkaOperationsPanel() {
  const [overview, setOverview] = useState<AdminMsaKafkaOpsOverview | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [retryingKey, setRetryingKey] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setOverview(await getAdminMsaKafkaOpsApi());
    } catch (requestError) {
      setError(getApiErrorMessage(requestError, "Kafka 운영 상태를 불러오지 못했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const retry = useCallback(
    async (event: KafkaFailedEventItem) => {
      const confirmed = window.confirm(
        `${event.serviceName}의 실패 이벤트 ${event.eventId}를 재처리할까요?\n원인 보정이 끝난 경우에만 진행해 주세요.`
      );
      if (!confirmed) return;

      const key = `${event.serviceName}:${event.id}`;
      setRetryingKey(key);
      setNotice(null);
      setError(null);
      try {
        const response = await retryAdminMsaKafkaFailedEventApi(event.serviceName, event.id);
        setNotice(
          response.processed
            ? `${response.eventId} 재처리가 완료되었습니다.`
            : `${response.eventId} 재처리가 거절되었습니다: ${response.message}`
        );
        await load();
      } catch (requestError) {
        setError(getApiErrorMessage(requestError, "실패 이벤트 재처리 중 오류가 발생했습니다."));
      } finally {
        setRetryingKey(null);
      }
    },
    [load]
  );

  return (
    <Card
      title="Kafka 이벤트/Saga 복구"
      description="consumer 지연과 서비스별 실패 이벤트를 확인하고 원인 보정 후 재처리합니다."
    >
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <p className="text-xs text-ink-500">
          마지막 조회: {overview ? formatDate(overview.observedAt) : "-"}
        </p>
        <Button type="button" variant="ghost" disabled={loading} onClick={() => void load()}>
          {loading ? "조회 중..." : "운영 상태 새로고침"}
        </Button>
      </div>

      {error ? <p role="alert" className="mb-4 text-sm font-semibold text-red-700">{error}</p> : null}
      {notice ? <p role="status" className="mb-4 text-sm font-semibold text-emerald-700">{notice}</p> : null}

      {overview?.unavailableServices.length ? (
        <div className="mb-4 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900">
          <p className="font-bold">일부 서비스 상태를 조회하지 못했습니다.</p>
          <ul className="mt-1 space-y-1">
            {overview.unavailableServices.map((service) => (
              <li key={service.serviceName}>{service.serviceName}: {service.reason}</li>
            ))}
          </ul>
        </div>
      ) : null}

      <section aria-labelledby="consumer-lag-title">
        <h3 id="consumer-lag-title" className="text-sm font-extrabold text-ink-900">Consumer lag</h3>
        {!overview?.consumerLag.enabled ? (
          <p className="mt-2 text-sm text-ink-500">Kafka 운영 수집이 비활성화되어 있습니다.</p>
        ) : overview.consumerLag.available ? (
          <div className="mt-2 grid gap-2 sm:grid-cols-2 xl:grid-cols-4">
            {overview.consumerLag.groups.map((group) => (
              <article key={group.groupId} className="rounded-xl border border-line-200 bg-slate-50 p-3">
                <p className="text-xs font-semibold text-ink-600">{group.groupId}</p>
                <p className={`mt-1 text-2xl font-black ${group.totalLag > 0 ? "text-amber-700" : "text-emerald-700"}`}>
                  {group.totalLag.toLocaleString()} lag
                </p>
                <p className="text-xs text-ink-500">{group.partitions.length} partitions</p>
              </article>
            ))}
          </div>
        ) : (
          <p className="mt-2 text-sm text-red-700">Broker lag 조회 실패: {overview.consumerLag.error ?? "원인 미상"}</p>
        )}
      </section>

      <section className="mt-6" aria-labelledby="failed-events-title">
        <div className="flex items-center justify-between gap-3">
          <h3 id="failed-events-title" className="text-sm font-extrabold text-ink-900">복구 대기 이벤트</h3>
          <span className="rounded-full bg-red-50 px-3 py-1 text-xs font-bold text-red-700">
            {overview?.failedEvents.length ?? 0}건
          </span>
        </div>

        {overview && overview.failedEvents.length === 0 ? (
          <p className="mt-3 rounded-xl bg-emerald-50 p-3 text-sm text-emerald-800">현재 수동 복구가 필요한 이벤트가 없습니다.</p>
        ) : null}

        <ul className="mt-3 space-y-3">
          {overview?.failedEvents.map((event) => {
            const key = `${event.serviceName}:${event.id}`;
            return (
              <li key={key} className="rounded-xl border border-red-100 bg-red-50/40 p-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-xs font-bold uppercase tracking-wide text-red-700">{recoveryLabel(event)}</p>
                    <p className="mt-1 font-extrabold text-ink-900">{event.eventType}</p>
                    <p className="mt-1 text-xs text-ink-600">
                      {event.serviceName} · {event.aggregateType ?? "aggregate"}:{event.aggregateId ?? "-"}
                    </p>
                  </div>
                  <Button type="button" variant="danger" disabled={retryingKey !== null} onClick={() => void retry(event)}>
                    {retryingKey === key ? "재처리 중..." : "원인 보정 후 재처리"}
                  </Button>
                </div>
                <dl className="mt-3 grid gap-2 text-xs text-ink-700 md:grid-cols-2">
                  <div><dt className="font-bold">eventId</dt><dd className="break-all">{event.eventId}</dd></div>
                  <div><dt className="font-bold">traceId</dt><dd className="break-all">{event.traceId ?? "-"}</dd></div>
                  <div><dt className="font-bold">실패/재시도</dt><dd>{event.failureCount}회 / {event.retryCount}회</dd></div>
                  <div><dt className="font-bold">마지막 실패</dt><dd>{formatDate(event.lastFailedAt)}</dd></div>
                </dl>
                <p className="mt-3 break-words rounded-lg bg-white p-2 text-xs text-red-800">{event.errorMessage ?? "실패 사유가 기록되지 않았습니다."}</p>
              </li>
            );
          })}
        </ul>
      </section>
    </Card>
  );
}
