import type {
  AdminOpsGameReport,
  AdminOpsReportResponse,
} from "@/features/admin-report/model/types";
import { Button, Card, Input } from "@/shared/ui";
import {
  formatCurrency,
  formatDateTime,
  formatNumber,
  getChannelLabel,
  getGradeLabel,
  getStatusLabel,
  SETTLEMENT_STATUS_LABEL,
  SETTLEMENT_VALIDATION_LABEL,
} from "../admin-ops-report-utils";

export function AdminOpsReportContent({
  report,
  settlementReasonByGameId,
  onSettlementReasonChange,
  onValidateSettlement,
  onCloseSettlement,
  onReopenSettlement,
}: {
  report: AdminOpsReportResponse;
  settlementReasonByGameId: Record<number, string>;
  onSettlementReasonChange: (gameId: number, value: string) => void;
  onValidateSettlement: (gameId: number) => void;
  onCloseSettlement: (gameId: number) => void;
  onReopenSettlement: (gameId: number) => void;
}) {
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
              <GameReportCard
                key={game.gameId}
                game={game}
                reason={settlementReasonByGameId[game.gameId] ?? ""}
                onReasonChange={(value) => onSettlementReasonChange(game.gameId, value)}
                onValidate={() => void onValidateSettlement(game.gameId)}
                onClose={() => void onCloseSettlement(game.gameId)}
                onReopen={() => void onReopenSettlement(game.gameId)}
              />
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

function GameReportCard({
  game,
  reason,
  onReasonChange,
  onValidate,
  onClose,
  onReopen,
}: {
  game: AdminOpsGameReport;
  reason: string;
  onReasonChange: (value: string) => void;
  onValidate: () => void;
  onClose: () => void;
  onReopen: () => void;
}) {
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
          <p className="mt-1 text-xs font-semibold text-brand-700">
            정산 {SETTLEMENT_STATUS_LABEL[game.settlementStatus] ?? game.settlementStatus} · 검증{" "}
            {SETTLEMENT_VALIDATION_LABEL[game.settlementValidationStatus] ??
              game.settlementValidationStatus}
          </p>
        </div>
      </div>

      <div className="mt-4 grid gap-3 md:grid-cols-3">
        <MiniMetric label="확정 판매" value={`${formatNumber(game.soldTicketCount)}매`} />
        <MiniMetric label="취소/환불" value={`${formatNumber(game.cancelledTicketCount)}매`} />
        <MiniMetric label="전체 좌석" value={`${formatNumber(game.totalSeatCount)}석`} />
      </div>

      <div className="mt-4 rounded-xl border border-line-200 bg-white p-3">
        <p className="text-sm font-semibold text-ink-900">정산 마감 관리</p>
        <p className="mt-1 text-xs text-ink-600">
          마감 후에는 주요 결제/환불 수정이 제한됩니다. 재오픈은 권한 있는 관리자만 수행하세요.
        </p>
        <div className="mt-3 grid gap-2 md:grid-cols-[1fr_auto_auto_auto]">
          <Input
            value={reason}
            onChange={(event) => onReasonChange(event.target.value)}
            placeholder="마감/재오픈 사유"
          />
          <Button type="button" variant="ghost" onClick={onValidate}>
            검증
          </Button>
          <Button type="button" onClick={onClose} disabled={game.settlementStatus === "CLOSED"}>
            마감
          </Button>
          <Button type="button" variant="ghost" onClick={onReopen}>
            재오픈
          </Button>
        </div>
        {game.settlementClosedAt ? (
          <p className="mt-2 text-xs text-ink-500">
            마감 시각: {formatDateTime(game.settlementClosedAt)}
          </p>
        ) : null}
      </div>

      <div className="mt-4 grid gap-4 lg:grid-cols-2">
        <AdminOpsReportTable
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
        <AdminOpsReportTable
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

export function AdminOpsReportTable({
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
