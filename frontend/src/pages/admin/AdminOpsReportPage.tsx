import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { Link } from "react-router";
import { getAdminOpsReportApi } from "@/features/admin-report/api/admin-report-api";
import type {
  AdminOpsGameReport,
  AdminOpsReportSearchParams,
  AdminOpsReportResponse,
  BookingChannel,
  GameStatus,
  SeatGrade,
} from "@/features/admin-report/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

const GAME_STATUSES: Array<"" | GameStatus> = ["", "SCHEDULED", "POSTPONED", "CANCELED"];

const GAME_STATUS_LABEL: Record<GameStatus, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

const CHANNEL_LABEL: Record<BookingChannel, string> = {
  ONLINE: "온라인",
  BOX_OFFICE: "현장",
  SEASON_TICKET: "시즌권",
  INVITATION: "초대권",
  ADMIN_HOLD: "운영 잠금",
  GROUP_BOOKING: "단체",
  RESALE: "취소표",
};

const GRADE_LABEL: Record<SeatGrade, string> = {
  VIP: "VIP",
  R: "R",
  S: "S",
  A: "A",
  B: "B",
};

function addDays(date: Date, days: number): Date {
  const nextDate = new Date(date);
  nextDate.setDate(nextDate.getDate() + days);
  return nextDate;
}

function toDateTimeLocalInputValue(date: Date): string {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 16);
}

const DEFAULT_REPORT_FROM = toDateTimeLocalInputValue(addDays(new Date(), -30));
const DEFAULT_REPORT_TO = toDateTimeLocalInputValue(addDays(new Date(), 90));

function toIsoDateTime(value: string): string | undefined {
  if (!value) {
    return undefined;
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}

function formatCurrency(value: number): string {
  return `${value.toLocaleString()}원`;
}

function formatNumber(value: number): string {
  return value.toLocaleString();
}

function formatDateTime(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString();
}

function getStatusLabel(status: GameStatus): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

function getChannelLabel(channel: BookingChannel): string {
  return CHANNEL_LABEL[channel] ?? channel;
}

function getGradeLabel(grade: SeatGrade): string {
  return GRADE_LABEL[grade] ?? grade;
}

export function AdminOpsReportPage() {
  const requestSequenceRef = useRef(0);
  const [from, setFrom] = useState(DEFAULT_REPORT_FROM);
  const [to, setTo] = useState(DEFAULT_REPORT_TO);
  const [status, setStatus] = useState<"" | GameStatus>("");
  const [report, setReport] = useState<AdminOpsReportResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadReport = useCallback(async (params: AdminOpsReportSearchParams = {}) => {
    const requestId = requestSequenceRef.current + 1;
    requestSequenceRef.current = requestId;
    setLoading(true);
    setErrorMessage(null);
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
  }, []);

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

      {errorMessage ? (
        <p className="mt-4 rounded-xl border border-red-100 bg-red-50 p-3 text-sm text-red-700">
          {errorMessage}
        </p>
      ) : null}

      {report ? <ReportContent report={report} /> : null}
    </main>
  );
}

function ReportContent({ report }: { report: AdminOpsReportResponse }) {
  return (
    <section className="mt-6 space-y-4">
      <div className="grid gap-3 md:grid-cols-3">
        <SummaryCard label="총 순매출" value={formatCurrency(report.totals.netRevenue)} />
        <SummaryCard label="총 결제액" value={formatCurrency(report.totals.grossRevenue)} />
        <SummaryCard label="총 환불액" value={formatCurrency(report.totals.refundAmount)} />
        <SummaryCard label="확정 판매" value={`${formatNumber(report.totals.soldTicketCount)}매`} />
        <SummaryCard
          label="취소/환불"
          value={`${formatNumber(report.totals.cancelledTicketCount)}매`}
        />
        <SummaryCard label="대상 경기" value={`${formatNumber(report.totals.gameCount)}경기`} />
      </div>

      <Card title="경기별 리포트" description="경기별 판매/환불/좌석 판매율 상세입니다.">
        {report.games.length === 0 ? (
          <p className="text-sm text-ink-600">조회 조건에 해당하는 경기 리포트가 없습니다.</p>
        ) : (
          <div className="space-y-4">
            {report.games.map((game) => (
              <GameReportCard key={game.gameId} game={game} />
            ))}
          </div>
        )}
      </Card>
    </section>
  );
}

function SummaryCard({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-2xl border border-line-200 bg-white p-4">
      <p className="text-xs font-semibold uppercase tracking-[0.14em] text-ink-500">{label}</p>
      <p className="mt-2 text-2xl font-bold text-ink-900">{value}</p>
    </div>
  );
}

function GameReportCard({ game }: { game: AdminOpsGameReport }) {
  return (
    <article className="rounded-2xl border border-line-200 bg-slate-50 p-4">
      <div className="flex flex-col gap-2 md:flex-row md:items-start md:justify-between">
        <div>
          <p className="text-sm font-semibold text-ink-900">
            #{game.gameId} {game.homeTeam} vs {game.awayTeam}
          </p>
          <p className="text-sm text-ink-600">
            {game.stadiumName} · {formatDateTime(game.startsAt)} · {getStatusLabel(game.status)}
          </p>
        </div>
        <div className="text-left text-sm md:text-right">
          <p className="font-semibold text-ink-900">순매출 {formatCurrency(game.netRevenue)}</p>
          <p className="text-ink-600">
            결제 {formatCurrency(game.grossRevenue)} / 환불 {formatCurrency(game.refundAmount)}
          </p>
        </div>
      </div>

      <div className="mt-4 grid gap-3 md:grid-cols-3">
        <MiniMetric label="확정 판매" value={`${formatNumber(game.soldTicketCount)}매`} />
        <MiniMetric label="취소/환불" value={`${formatNumber(game.cancelledTicketCount)}매`} />
        <MiniMetric label="전체 좌석" value={`${formatNumber(game.totalSeatCount)}석`} />
      </div>

      <div className="mt-4 grid gap-4 lg:grid-cols-2">
        <ReportTable
          title="채널별 판매"
          headers={["채널", "판매", "취소", "순매출"]}
          rows={game.channelReports.map((item) => [
            getChannelLabel(item.channel),
            `${formatNumber(item.soldTicketCount)}매`,
            `${formatNumber(item.cancelledTicketCount)}매`,
            formatCurrency(item.netRevenue),
          ])}
          emptyText="채널별 판매 내역이 없습니다."
        />
        <ReportTable
          title="좌석 등급별 판매율"
          headers={["등급", "판매율", "판매/전체", "순매출"]}
          rows={game.seatGradeReports.map((item) => [
            getGradeLabel(item.grade),
            `${item.salesRate.toFixed(2)}%`,
            `${formatNumber(item.soldSeatCount)} / ${formatNumber(item.totalSeatCount)}`,
            formatCurrency(item.netRevenue),
          ])}
          emptyText="좌석 등급별 판매 내역이 없습니다."
        />
      </div>
    </article>
  );
}

function MiniMetric({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-xl border border-line-200 bg-white p-3">
      <p className="text-xs text-ink-500">{label}</p>
      <p className="mt-1 text-lg font-semibold text-ink-900">{value}</p>
    </div>
  );
}

function ReportTable({
  title,
  headers,
  rows,
  emptyText,
}: {
  title: string;
  headers: string[];
  rows: string[][];
  emptyText: string;
}) {
  return (
    <div className="overflow-hidden rounded-xl border border-line-200 bg-white">
      <h3 className="border-b border-line-200 px-3 py-2 text-sm font-semibold text-ink-900">
        {title}
      </h3>
      {rows.length === 0 ? (
        <p className="p-3 text-sm text-ink-600">{emptyText}</p>
      ) : (
        <table className="w-full text-left text-sm">
          <thead className="bg-slate-100 text-xs uppercase tracking-[0.08em] text-ink-500">
            <tr>
              {headers.map((header) => (
                <th key={header} className="px-3 py-2">
                  {header}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row, rowIndex) => (
              <tr key={`${title}-${rowIndex}`} className="border-t border-line-100 text-ink-700">
                {row.map((cell, cellIndex) => (
                  <td key={`${title}-${rowIndex}-${cellIndex}`} className="px-3 py-2">
                    {cell}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}
