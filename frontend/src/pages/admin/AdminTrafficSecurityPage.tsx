import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  createAdminTrafficBlockApi,
  getAdminTrafficBlocksApi,
  releaseAdminTrafficBlockApi,
} from "@/features/traffic-security/api/traffic-security-api";
import type { AdminTrafficBlockRule } from "@/features/traffic-security/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleString();
}

function toTargetTypeLabel(value: string): string {
  return value === "USER" ? "사용자" : value === "IP" ? "IP" : value;
}

function toBlockStatusLabel(block: AdminTrafficBlockRule): string {
  if (!block.active) {
    return "해제됨";
  }
  if (block.expiresAt && new Date(block.expiresAt).getTime() <= Date.now()) {
    return "만료됨";
  }
  return "활성";
}

function parseExpiresInSeconds(value: string): number | undefined {
  const trimmed = value.trim();
  if (!trimmed) {
    return undefined;
  }
  const parsed = Number(trimmed);
  return Number.isFinite(parsed) && parsed > 0 ? Math.floor(parsed) : undefined;
}

export function AdminTrafficSecurityPage() {
  const [blocks, setBlocks] = useState<AdminTrafficBlockRule[]>([]);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);

  const [targetType, setTargetType] = useState<"IP" | "USER">("IP");
  const [targetValue, setTargetValue] = useState("");
  const [reason, setReason] = useState("");
  const [expiresInSeconds, setExpiresInSeconds] = useState("300");
  const [submitting, setSubmitting] = useState(false);
  const [releaseReasonByBlockId, setReleaseReasonByBlockId] = useState<Record<number, string>>({});

  const activeBlocks = useMemo(() => blocks.filter((block) => block.active), [blocks]);

  const loadBlocks = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const response = await getAdminTrafficBlocksApi();
      setBlocks(response.blocks);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "트래픽 차단 목록을 불러오지 못했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadBlocks();
  }, [loadBlocks]);

  const handleCreateBlock = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const trimmedTargetValue = targetValue.trim();
      const trimmedReason = reason.trim();
      const parsedExpiresInSeconds = parseExpiresInSeconds(expiresInSeconds);

      if (!trimmedTargetValue) {
        setErrorMessage("차단 대상 값을 입력해 주세요.");
        return;
      }
      if (!trimmedReason) {
        setErrorMessage("차단 사유를 입력해 주세요.");
        return;
      }

      setSubmitting(true);
      setErrorMessage(null);
      setNoticeMessage(null);
      try {
        await createAdminTrafficBlockApi({
          targetType,
          targetValue: trimmedTargetValue,
          reason: trimmedReason,
          ...(parsedExpiresInSeconds ? { expiresInSeconds: parsedExpiresInSeconds } : {}),
        });
        setTargetValue("");
        setReason("");
        setNoticeMessage("트래픽 차단 룰을 생성했습니다.");
        await loadBlocks();
      } catch (error) {
        setErrorMessage(getApiErrorMessage(error, "트래픽 차단 룰 생성 중 오류가 발생했습니다."));
      } finally {
        setSubmitting(false);
      }
    },
    [expiresInSeconds, loadBlocks, reason, targetType, targetValue]
  );

  const handleReleaseBlock = useCallback(
    async (blockId: number | null) => {
      if (blockId === null) {
        setErrorMessage("차단 ID가 없어 해제할 수 없습니다.");
        return;
      }
      const releaseReason = releaseReasonByBlockId[blockId]?.trim();
      if (!releaseReason) {
        setErrorMessage("차단 해제 사유를 입력해 주세요.");
        return;
      }

      setErrorMessage(null);
      setNoticeMessage(null);
      try {
        await releaseAdminTrafficBlockApi(blockId, { reason: releaseReason });
        setReleaseReasonByBlockId((prev) => {
          const next = { ...prev };
          delete next[blockId];
          return next;
        });
        setNoticeMessage("차단 룰을 해제했습니다.");
        await loadBlocks();
      } catch (error) {
        setErrorMessage(getApiErrorMessage(error, "차단 해제 중 오류가 발생했습니다."));
      }
    },
    [loadBlocks, releaseReasonByBlockId]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">admin</p>
        <h1 className="section-title mt-3">입장/보안/트래픽 방어 콘솔</h1>
        <p className="section-desc">
          부정 예매 의심 IP/계정 차단, 쿨다운 해제, CAPTCHA 조건부 운영 상태를 관리합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">
            운영 콘솔
          </Button>
        </Link>
        <Link to="/admin/tickets/check-in">
          <Button type="button" variant="ghost">
            티켓 검표 콘솔
          </Button>
        </Link>
        <Button type="button" variant="ghost" onClick={() => void loadBlocks()}>
          차단 목록 새로고침
        </Button>
      </div>

      <section className="mb-6 grid gap-4 md:grid-cols-3">
        <Card title="활성 차단" description="현재 active 상태인 IP/사용자 차단 수">
          <p className="text-3xl font-bold text-ink-900">{activeBlocks.length}</p>
          <p className="mt-2 text-xs text-ink-600">자동 쿨다운과 수동 차단이 함께 표시됩니다.</p>
        </Card>
        <Card title="운영 기준" description="대기열 진입 단계에서 위험 기반 CAPTCHA를 적용합니다.">
          <p className="text-sm text-ink-700">
            과도한 대기열 재진입, 짧은 시간 다수 Hold, 비정상 User-Agent를 서버에서 감지합니다.
          </p>
        </Card>
        <Card title="차단 안내" description="오탐은 사유를 남기고 해제하세요.">
          <p className="text-sm text-ink-700">
            해제 사유는 감사로그와 함께 남기고, 반복 오탐이면 룰/임계값 조정 후보로 봅니다.
          </p>
        </Card>
      </section>

      {noticeMessage ? <p className="mb-4 text-sm text-blue-700">{noticeMessage}</p> : null}
      {errorMessage ? <p className="mb-4 text-sm text-red-600">{errorMessage}</p> : null}

      <section className="grid gap-4 lg:grid-cols-[360px_minmax(0,1fr)]">
        <Card title="수동 차단 생성" description="운영자가 IP 또는 사용자 ID 기준으로 임시 차단을 생성합니다.">
          <form className="space-y-3" onSubmit={handleCreateBlock}>
            <FormField label="차단 대상 유형" htmlFor="targetType">
              <select
                id="targetType"
                value={targetType}
                onChange={(event) => setTargetType(event.target.value as "IP" | "USER")}
                className="w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
              >
                <option value="IP">IP</option>
                <option value="USER">사용자 ID</option>
              </select>
            </FormField>

            <FormField label="대상 값" htmlFor="targetValue">
              <Input
                id="targetValue"
                value={targetValue}
                onChange={(event) => setTargetValue(event.target.value)}
                placeholder={targetType === "IP" ? "203.0.113.10" : "123"}
              />
            </FormField>

            <FormField label="차단 사유" htmlFor="reason">
              <Input
                id="reason"
                value={reason}
                onChange={(event) => setReason(event.target.value)}
                placeholder="예: 비정상 좌석 클릭 패턴"
              />
            </FormField>

            <FormField label="차단 지속 시간(초)" htmlFor="expiresInSeconds" helperText="비워두면 수동 해제 전까지 유지됩니다.">
              <Input
                id="expiresInSeconds"
                type="number"
                min={1}
                value={expiresInSeconds}
                onChange={(event) => setExpiresInSeconds(event.target.value)}
                placeholder="300"
              />
            </FormField>

            <Button type="submit" disabled={submitting}>
              {submitting ? "생성 중..." : "차단 생성"}
            </Button>
          </form>
        </Card>

        <Card title="차단 목록" description="자동 쿨다운/수동 차단 이력과 해제 상태를 확인합니다.">
          {loading ? <p className="text-sm text-ink-600">차단 목록을 불러오는 중입니다...</p> : null}
          {!loading && blocks.length === 0 ? (
            <p className="text-sm text-ink-600">등록된 차단 룰이 없습니다.</p>
          ) : null}
          <div className="space-y-3">
            {blocks.map((block) => (
              <article
                key={`${block.blockId ?? "new"}-${block.targetType}-${block.targetValue}-${block.createdAt}`}
                className="rounded-2xl border border-line-200 bg-white p-4"
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-ink-900">
                      {toTargetTypeLabel(block.targetType)} · {block.targetValue}
                    </p>
                    <p className="mt-1 text-xs text-ink-600">
                      상태={toBlockStatusLabel(block)} / risk={block.riskScore} / 생성자=
                      {block.createdBy ?? "SYSTEM"}
                    </p>
                    <p className="mt-2 text-sm text-ink-700">{block.reason}</p>
                  </div>
                  <span
                    className={`rounded-full px-3 py-1 text-xs font-semibold ${
                      block.active ? "bg-red-50 text-red-700" : "bg-slate-100 text-ink-600"
                    }`}
                  >
                    {toBlockStatusLabel(block)}
                  </span>
                </div>
                <dl className="mt-3 grid gap-2 text-xs text-ink-600 md:grid-cols-2">
                  <div>
                    <dt className="font-semibold text-ink-800">생성 시각</dt>
                    <dd>{formatDateTime(block.createdAt)}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-800">만료 시각</dt>
                    <dd>{formatDateTime(block.expiresAt)}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-800">해제 시각</dt>
                    <dd>{formatDateTime(block.releasedAt)}</dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-ink-800">해제 사유</dt>
                    <dd>{block.releaseReason ?? "-"}</dd>
                  </div>
                </dl>
                {block.active ? (
                  <div className="mt-3 flex flex-col gap-2 md:flex-row">
                    <Input
                      aria-label={`${block.targetValue} 차단 해제 사유`}
                      value={block.blockId === null ? "" : releaseReasonByBlockId[block.blockId] ?? ""}
                      onChange={(event) => {
                        if (block.blockId === null) {
                          return;
                        }
                        setReleaseReasonByBlockId((prev) => ({
                          ...prev,
                          [block.blockId as number]: event.target.value,
                        }));
                      }}
                      placeholder="오탐 해제 등 사유 입력"
                    />
                    <Button type="button" variant="ghost" onClick={() => void handleReleaseBlock(block.blockId)}>
                      차단 해제
                    </Button>
                  </div>
                ) : null}
              </article>
            ))}
          </div>
        </Card>
      </section>
    </main>
  );
}
