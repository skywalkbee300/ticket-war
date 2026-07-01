import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router";
import { getAdminAuditLogsApi } from "@/features/admin-ops/api/admin-ops-api";
import type { AdminAuditLogItem } from "@/features/admin-ops/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

const DEFAULT_PAGE_SIZE = 20;

function toDateTimeQuery(value: string): string | undefined {
  if (!value) {
    return undefined;
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return undefined;
  }
  return parsed.toISOString();
}

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return parsed.toLocaleString();
}

export function AdminAuditLogPage() {
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [action, setAction] = useState("");
  const [keyword, setKeyword] = useState("");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [logs, setLogs] = useState<AdminAuditLogItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadLogs = useCallback(
    async (nextPage = page) => {
      setLoading(true);
      setErrorMessage(null);

      try {
        const response = await getAdminAuditLogsApi({
          from: toDateTimeQuery(from),
          to: toDateTimeQuery(to),
          action: action.trim() || undefined,
          keyword: keyword.trim() || undefined,
          page: nextPage,
          size: DEFAULT_PAGE_SIZE,
        });
        setLogs(response.logs);
        setPage(response.page);
        setTotalPages(response.totalPages);
        setTotalElements(response.totalElements);
      } catch (error) {
        setErrorMessage(getApiErrorMessage(error, "운영 감사로그 조회 중 오류가 발생했습니다."));
      } finally {
        setLoading(false);
      }
    },
    [action, from, keyword, page, to]
  );

  useEffect(() => {
    void loadLogs(0);
    // 최초 진입 시 한 번만 조회합니다. 필터 변경은 검색 버튼으로 명시 실행합니다.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleSubmit = useCallback(
    (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      void loadLogs(0);
    },
    [loadLogs]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">admin</p>
        <h1 className="section-title mt-3">운영 감사로그</h1>
        <p className="section-desc">
          운영자가 수행한 강제 해제, 관리자 취소/환불 등 주요 조치 이력을 조회합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">
            운영 수동조치 콘솔
          </Button>
        </Link>
        <Link to="/admin/reports/ops">
          <Button type="button" variant="ghost">
            운영 통계/정산 리포트
          </Button>
        </Link>
      </div>

      <Card title="조회 조건" description="기간, 유형, 키워드로 운영 조치 이력을 필터링합니다.">
        <form className="grid gap-3 lg:grid-cols-5" onSubmit={handleSubmit}>
          <FormField label="시작 시각" htmlFor="auditFrom">
            <Input
              id="auditFrom"
              type="datetime-local"
              value={from}
              onChange={(event) => setFrom(event.target.value)}
            />
          </FormField>
          <FormField label="종료 시각" htmlFor="auditTo">
            <Input
              id="auditTo"
              type="datetime-local"
              value={to}
              onChange={(event) => setTo(event.target.value)}
            />
          </FormField>
          <FormField label="유형" htmlFor="auditAction">
            <Input
              id="auditAction"
              value={action}
              onChange={(event) => setAction(event.target.value)}
              placeholder="ADMIN_PAYMENT_CANCELLED"
            />
          </FormField>
          <FormField label="키워드" htmlFor="auditKeyword">
            <Input
              id="auditKeyword"
              value={keyword}
              onChange={(event) => setKeyword(event.target.value)}
              placeholder="traceId, 대상, 사유"
            />
          </FormField>
          <div className="flex items-end">
            <Button type="submit" disabled={loading}>
              {loading ? "조회 중..." : "감사로그 조회"}
            </Button>
          </div>
        </form>
      </Card>

      <section className="mt-4">
        <Card title={`조회 결과 (${totalElements.toLocaleString()}건)`} description="최근 조치가 먼저 표시됩니다.">
          {errorMessage ? <p className="mb-3 text-sm text-red-600">{errorMessage}</p> : null}
          {loading ? <p className="text-sm text-ink-600">감사로그 조회 중...</p> : null}
          {!loading && logs.length === 0 ? (
            <p className="text-sm text-ink-600">조회된 감사로그가 없습니다.</p>
          ) : null}
          {logs.length > 0 ? (
            <div className="overflow-auto">
              <table className="w-full min-w-[860px] border-collapse text-left text-sm">
                <thead>
                  <tr className="border-b border-line-200 text-ink-700">
                    <th className="px-2 py-2 font-medium">createdAt</th>
                    <th className="px-2 py-2 font-medium">actor</th>
                    <th className="px-2 py-2 font-medium">action</th>
                    <th className="px-2 py-2 font-medium">target</th>
                    <th className="px-2 py-2 font-medium">channel</th>
                    <th className="px-2 py-2 font-medium">scope</th>
                    <th className="px-2 py-2 font-medium">reason</th>
                    <th className="px-2 py-2 font-medium">traceId</th>
                  </tr>
                </thead>
                <tbody>
                  {logs.map((log) => (
                    <tr key={log.id} className="border-b border-line-100 align-top">
                      <td className="px-2 py-2">{formatDateTime(log.createdAt)}</td>
                      <td className="px-2 py-2">{log.actor}</td>
                      <td className="px-2 py-2 font-medium text-ink-900">{log.action}</td>
                      <td className="px-2 py-2">{log.target}</td>
                      <td className="px-2 py-2">{log.channel ?? "-"}</td>
                      <td className="px-2 py-2">
                        {log.scopeType && log.scopeId ? `${log.scopeType}:${log.scopeId}` : "-"}
                      </td>
                      <td className="px-2 py-2">{log.reason ?? "-"}</td>
                      <td className="px-2 py-2 font-mono text-xs">{log.traceId ?? "-"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : null}

          <div className="mt-4 flex items-center justify-between gap-3">
            <p className="text-xs text-ink-600">
              page {totalPages === 0 ? 0 : page + 1} / {totalPages}
            </p>
            <div className="flex gap-2">
              <Button
                type="button"
                variant="ghost"
                disabled={loading || page <= 0}
                onClick={() => void loadLogs(page - 1)}
              >
                이전
              </Button>
              <Button
                type="button"
                variant="ghost"
                disabled={loading || page + 1 >= totalPages}
                onClick={() => void loadLogs(page + 1)}
              >
                다음
              </Button>
            </div>
          </div>
        </Card>
      </section>
    </main>
  );
}
