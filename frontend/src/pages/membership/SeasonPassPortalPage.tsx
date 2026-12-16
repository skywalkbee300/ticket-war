import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { useEffect, useState } from "react";
import { Link } from "react-router";
import { getSeasonPassPortalApi } from "@/features/membership/api/membership-api";
import type { SeasonPassPortalResponse } from "@/features/membership/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const TICKET_STATUS_LABEL: Record<string, string> = {
  ISSUED: "사용 전",
  CHECKED_IN: "사용 완료",
  CANCELLED: "취소",
};

function formatDateTime(value: string): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : formatKoreaDateTime(date);
}

function seasonYear(value: string): number {
  return Number(new Intl.DateTimeFormat("en", { year: "numeric", timeZone: "Asia/Seoul" }).format(new Date(value)));
}

export function SeasonPassPortalPage() {
  const [portal, setPortal] = useState<SeasonPassPortalResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [currentYear] = useState(() => seasonYear(new Date().toISOString()));
  const [year, setYear] = useState(currentYear);
  const years = [...new Set([currentYear, ...(portal?.tickets.map((ticket) => seasonYear(ticket.startsAt)) ?? [])])].sort((a, b) => b - a);
  const tickets = portal?.tickets.filter((ticket) => seasonYear(ticket.startsAt) === year) ?? [];
  const usedCount = tickets.filter((ticket) => ticket.used).length;

  useEffect(() => {
    let mounted = true;
    void (async () => {
      try {
        const response = await getSeasonPassPortalApi();
        if (mounted) {
          setPortal(response);
          setError(null);
        }
      } catch (loadError) {
        if (mounted) {
          setError(getApiErrorMessage(loadError, "시즌권 티켓 정보를 불러오지 못했습니다."));
        }
      } finally {
        if (mounted) {
          setLoading(false);
        }
      }
    })();
    return () => {
      mounted = false;
    };
  }, []);

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <h1 className="section-title">시즌권 포털</h1>
        <p className="section-desc">
          시즌권은 연도별로 구분됩니다. 선택한 시즌의 경기별 티켓과 사용 상태를 확인하세요.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/memberships">
          <Button type="button" variant="ghost">
            멤버십 센터
          </Button>
        </Link>
        <Link to="/tickets">
          <Button type="button" variant="ghost">
            내 티켓
          </Button>
        </Link>
      </div>

      {error ? (
        <p className="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </p>
      ) : null}

      <section className="space-y-4">
        <label className="flex items-center gap-3 text-sm font-bold">시즌 연도<select className="rounded-lg border border-line-200 bg-white px-4 py-3" value={year} onChange={(event) => setYear(Number(event.target.value))}>{years.map((item) => <option key={item} value={item}>{item} 시즌</option>)}</select></label>
        <div className="grid gap-3 md:grid-cols-3">
          <SummaryCard label="전체 시즌권 티켓" value={tickets.length} />
          <SummaryCard label="사용 전" value={tickets.length - usedCount} />
          <SummaryCard label="사용 완료" value={usedCount} />
        </div>

        <Card title="경기별 시즌권 티켓" description="경기별 사용/미사용 상태와 양도 정책을 확인합니다.">
          {loading ? <p className="text-sm text-ink-600">시즌권 티켓을 불러오는 중입니다.</p> : null}
          {!loading && tickets.length === 0 ? (
            <p className="text-sm text-ink-600">아직 시즌권으로 발급된 티켓이 없습니다.</p>
          ) : null}
          <ul className="space-y-3">
            {tickets.map((ticket) => (
              <li key={ticket.ticketNumber} className="rounded-2xl border border-line-200 bg-slate-50 p-4">
                <div className="flex flex-col gap-3 md:flex-row md:items-start md:justify-between">
                  <div>
                    <p className="text-sm font-semibold text-ink-900">
                      {ticket.homeTeam} vs {ticket.awayTeam}
                    </p>
                    <p className="mt-1 text-xs text-ink-600">
                      {ticket.stadiumName} · {formatDateTime(ticket.startsAt)}
                    </p>
                    <p className="mt-2 text-sm text-ink-700">
                      {ticket.section} {ticket.rowLabel}열 {ticket.seatNumber}번
                    </p>
                    <p className="mt-1 text-xs text-ink-500">{ticket.policyGuide}</p>
                  </div>
                  <div className="text-left md:text-right">
                    <p className="rounded-full border border-line-200 bg-white px-3 py-1 text-xs font-semibold text-brand-700">
                      {TICKET_STATUS_LABEL[ticket.ticketStatus] ?? ticket.ticketStatus}
                    </p>
                    <p className="mt-2 text-xs text-ink-600">
                      {ticket.transferable ? "양도 가능" : "양도 불가"}
                    </p>
                    <Link
                      to={`/tickets/${ticket.ticketNumber}`}
                      className="mt-3 inline-block text-sm font-semibold text-brand-700"
                    >
                      티켓 상세 보기
                    </Link>
                  </div>
                </div>
              </li>
            ))}
          </ul>
        </Card>
      </section>
    </main>
  );
}

function SummaryCard({ label, value }: { label: string; value: number }) {
  return (
    <div className="rounded-2xl border border-line-200 bg-white p-4">
      <p className="text-xs font-semibold uppercase tracking-[0.14em] text-ink-500">{label}</p>
      <p className="mt-2 text-2xl font-bold text-ink-900">{value.toLocaleString()}</p>
    </div>
  );
}
