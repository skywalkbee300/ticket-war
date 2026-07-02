import type { ChangeEvent } from "react";
import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import { secureProbeApi } from "@/features/auth/api/secure-probe-api";
import { useAuth } from "@/features/auth/model";
import { canAccessAdminDomain } from "@/features/auth/model/role-permissions";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import { getGamesApi } from "@/features/seat/api/seat-api";
import type { GameSummary } from "@/features/seat/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { Button, Card } from "@/shared/ui";

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

export function HomePage() {
  const { isAuthenticated, logout, role } = useAuth();
  const [probeMessage, setProbeMessage] = useState<string>("확인 중...");
  const [probeError, setProbeError] = useState<string | null>(null);
  const [games, setGames] = useState<GameSummary[]>([]);
  const [gamesError, setGamesError] = useState<string | null>(null);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState(0);
  const [gameSearch, setGameSearch] = useState("");
  const [gameStatusFilter, setGameStatusFilter] = useState("ALL");
  const [stadiumFilter, setStadiumFilter] = useState("ALL");
  const [teamFilter, setTeamFilter] = useState("ALL");
  const [dateFilter, setDateFilter] = useState("");

  const canAccessPolicyAdmin = canAccessAdminDomain(role, "POLICY");
  const canAccessGameAdmin = canAccessAdminDomain(role, "GAME");
  const canAccessSeatAdmin = canAccessAdminDomain(role, "SEAT");
  const canAccessOpsAdmin = canAccessAdminDomain(role, "OPS");
  const canAccessPaymentAdmin = canAccessAdminDomain(role, "PAYMENT");
  const canAccessBoxOfficeAdmin = canAccessAdminDomain(role, "BOX_OFFICE");
  const canAccessAuditAdmin = canAccessAdminDomain(role, "AUDIT");
  const canAccessGateAdmin = canAccessAdminDomain(role, "GATE");
  const canAccessGovernanceAdmin = canAccessAdminDomain(role, "GOVERNANCE");
  const canAccessAccountAdmin = canAccessAdminDomain(role, "ACCOUNT");

  useEffect(() => {
    let mounted = true;

    void (async () => {
      try {
        const response = await secureProbeApi();
        if (mounted) {
          setProbeMessage(response.message);
          setProbeError(null);
        }
      } catch (error) {
        if (!mounted) return;
        setProbeError(getApiErrorMessage(error, "보호 API 호출 중 오류가 발생했습니다."));
      }
    })();

    void (async () => {
      try {
        const response = await getGamesApi();
        if (mounted) {
          setGames(response.games);
          setGamesError(null);
        }
      } catch (error) {
        if (!mounted) return;
        setGamesError(getApiErrorMessage(error, "경기 목록 조회 중 오류가 발생했습니다."));
      }
    })();

    void (async () => {
      try {
        const response = await getUnreadNotificationCountApi();
        if (mounted) {
          setUnreadNotificationCount(response.unreadCount);
        }
      } catch {
        if (mounted) {
          setUnreadNotificationCount(0);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, []);

  const stadiumOptions = useMemo(
    () => Array.from(new Set(games.map((game) => game.stadiumName))).sort(),
    [games]
  );

  const teamOptions = useMemo(
    () =>
      Array.from(new Set(games.flatMap((game) => [game.homeTeam, game.awayTeam]))).sort(),
    [games]
  );

  const filteredGames = useMemo(() => {
    const normalizedSearch = gameSearch.trim().toLowerCase();
    return games.filter((game) => {
      const gameDate = game.startsAt.slice(0, 10);
      const searchableText = `${game.homeTeam} ${game.awayTeam} ${game.stadiumName}`.toLowerCase();
      if (normalizedSearch && !searchableText.includes(normalizedSearch)) {
        return false;
      }
      if (gameStatusFilter !== "ALL" && game.status !== gameStatusFilter) {
        return false;
      }
      if (stadiumFilter !== "ALL" && game.stadiumName !== stadiumFilter) {
        return false;
      }
      if (teamFilter !== "ALL" && game.homeTeam !== teamFilter && game.awayTeam !== teamFilter) {
        return false;
      }
      if (dateFilter && gameDate !== dateFilter) {
        return false;
      }
      return true;
    });
  }, [dateFilter, gameSearch, gameStatusFilter, games, stadiumFilter, teamFilter]);

  function resetGameFilters() {
    setGameSearch("");
    setGameStatusFilter("ALL");
    setStadiumFilter("ALL");
    setTeamFilter("ALL");
    setDateFilter("");
  }

  function handleStatusFilterChange(event: ChangeEvent<HTMLSelectElement>) {
    setGameStatusFilter(event.target.value);
  }

  return (
    <main className="app-shell">
      <NoticeBanner screen="HOME" />

      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">ticket-war</p>
        <h1 className="section-title mt-3">경기 탐색</h1>
        <p className="section-desc">
          원하는 경기와 좌석을 빠르게 찾고, 예매 후에는 마이페이지에서 상태를 이어서 확인합니다.
        </p>
      </header>

      <section className="grid gap-4 md:grid-cols-2">
        <Card title="로그인 상태" description="현재 계정으로 예매와 티켓 확인이 가능합니다.">
          <p className="text-sm text-ink-900">현재 상태: {isAuthenticated ? "로그인됨" : "로그아웃"}</p>
          <Button type="button" variant="ghost" className="mt-4" onClick={() => void logout()}>
            로그아웃
          </Button>
        </Card>

        <Card title="서비스 연결 상태" description="보호 API 연결 상태를 확인합니다.">
          <p className="text-sm text-ink-900">상태: {probeMessage}</p>
          {probeError ? <p className="mt-2 text-xs text-red-600">{probeError}</p> : null}
        </Card>
      </section>

      <section className="mt-8">
        <Card title="관리자 도구" description="경기장별 예매 정책 조회/수정 화면으로 이동합니다.">
          <div className="flex flex-col gap-2">
            {canAccessPolicyAdmin ? (
              <Link to="/admin/policies" className="inline-block text-sm font-semibold text-brand-700">
                관리자 정책 페이지 이동
              </Link>
            ) : null}
            {canAccessPolicyAdmin || canAccessGameAdmin ? (
              <Link to="/admin/pricing" className="inline-block text-sm font-semibold text-brand-700">
                가격/권종 정책 페이지 이동
              </Link>
            ) : null}
            {canAccessGameAdmin || canAccessSeatAdmin ? (
              <Link to="/admin/games" className="inline-block text-sm font-semibold text-brand-700">
                경기/좌석 운영 페이지 이동
              </Link>
            ) : null}
            {canAccessOpsAdmin ? (
              <Link to="/admin/ops" className="inline-block text-sm font-semibold text-brand-700">
                운영 수동조치 콘솔 이동
              </Link>
            ) : null}
            {canAccessOpsAdmin || canAccessPaymentAdmin || canAccessBoxOfficeAdmin ? (
              <Link
                to="/admin/sales-channels"
                className="inline-block text-sm font-semibold text-brand-700"
              >
                판매 채널 운영 콘솔 이동
              </Link>
            ) : null}
            {canAccessAuditAdmin ? (
              <Link
                to="/admin/audit-logs"
                className="inline-block text-sm font-semibold text-brand-700"
              >
                운영 감사로그 이동
              </Link>
            ) : null}
            {canAccessGovernanceAdmin ? (
              <Link
                to="/admin/booking-ops"
                className="inline-block text-sm font-semibold text-brand-700"
              >
                예매 운영/거버넌스 페이지 이동
              </Link>
            ) : null}
            {canAccessAccountAdmin ? (
              <Link
                to="/admin/accounts"
                className="inline-block text-sm font-semibold text-brand-700"
              >
                계정/권한 관리 페이지 이동
              </Link>
            ) : null}
            {canAccessGateAdmin ? (
              <Link to="/admin/tickets/check-in" className="inline-block text-sm font-semibold text-brand-700">
                티켓 검표 콘솔 이동
              </Link>
            ) : null}
            {!canAccessPolicyAdmin &&
            !canAccessGameAdmin &&
            !canAccessSeatAdmin &&
            !canAccessOpsAdmin &&
            !canAccessPaymentAdmin &&
            !canAccessBoxOfficeAdmin &&
            !canAccessAuditAdmin &&
            !canAccessGovernanceAdmin &&
            !canAccessAccountAdmin &&
            !canAccessGateAdmin ? (
              <p className="text-sm text-ink-600">접근 가능한 관리자 메뉴가 없습니다.</p>
            ) : null}
          </div>
          <p className="mt-2 text-xs text-ink-600">
            관리자 권한이 없으면 조회/저장이 거절될 수 있습니다.
          </p>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="마이페이지" description="내 예매, 티켓, 거래내역, 멤버십, 알림 설정을 한 곳에서 확인합니다.">
          <Link to="/my" className="inline-block text-sm font-semibold text-brand-700">
            마이페이지 이동
          </Link>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="단체 관람 신청" description="단체 좌석 배정과 운영자 검토가 필요한 예매를 신청합니다.">
          <Link to="/group-bookings" className="inline-block text-sm font-semibold text-brand-700">
            단체 관람 신청 페이지 이동
          </Link>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="마이 예매" description="예약, 결제, 티켓, 취소/환불 상태를 한 번에 확인합니다.">
          <Link to="/bookings" className="inline-block text-sm font-semibold text-brand-700">
            마이 예매 페이지 이동
          </Link>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="멤버십 센터" description="선예매, 선선예매, 시즌권자 예매 자격을 확인합니다.">
          <Link to="/memberships" className="inline-block text-sm font-semibold text-brand-700">
            멤버십 센터 이동
          </Link>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="내 알림" description="결제, 취소/환불, 경기 취소/연기 안내를 확인합니다.">
          <Link
            to="/notifications"
            className="inline-flex items-center gap-2 text-sm font-semibold text-brand-700"
          >
            내 알림 페이지 이동
            {unreadNotificationCount > 0 ? (
              <span className="rounded-full bg-brand-700 px-2 py-0.5 text-xs text-white">
                {unreadNotificationCount}
              </span>
            ) : null}
          </Link>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="고객지원" description="예매번호/티켓번호 기반 문의를 접수하고 답변을 확인합니다.">
          <Link to="/support" className="inline-block text-sm font-semibold text-brand-700">
            고객지원 문의 페이지 이동
          </Link>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="내 티켓" description="결제 완료 후 발권된 티켓 목록/상세와 입장 QR을 확인합니다.">
          <Link to="/tickets" className="inline-block text-sm font-semibold text-brand-700">
            내 티켓 페이지 이동
          </Link>
        </Card>
      </section>

      <section className="mt-8">
        <Card title="경기 목록" description="경기를 선택하면 좌석 실시간 화면으로 이동합니다.">
          <div className="mb-5 grid gap-3 rounded-2xl border border-line-200 bg-slate-50 p-4 md:grid-cols-5">
            <label className="text-sm font-medium text-ink-800 md:col-span-2">
              경기 검색
              <input
                className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                value={gameSearch}
                onChange={(event) => setGameSearch(event.target.value)}
                placeholder="팀, 구장 검색"
              />
            </label>
            <label className="text-sm font-medium text-ink-800">
              상태
              <select
                className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                value={gameStatusFilter}
                onChange={handleStatusFilterChange}
              >
                <option value="ALL">전체</option>
                <option value="SCHEDULED">예매 가능/예정</option>
                <option value="POSTPONED">연기</option>
                <option value="CANCELED">취소</option>
              </select>
            </label>
            <label className="text-sm font-medium text-ink-800">
              구장
              <select
                className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                value={stadiumFilter}
                onChange={(event) => setStadiumFilter(event.target.value)}
              >
                <option value="ALL">전체 구장</option>
                {stadiumOptions.map((stadium) => (
                  <option key={stadium} value={stadium}>
                    {stadium}
                  </option>
                ))}
              </select>
            </label>
            <label className="text-sm font-medium text-ink-800">
              팀
              <select
                className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                value={teamFilter}
                onChange={(event) => setTeamFilter(event.target.value)}
              >
                <option value="ALL">전체 팀</option>
                {teamOptions.map((team) => (
                  <option key={team} value={team}>
                    {team}
                  </option>
                ))}
              </select>
            </label>
            <label className="text-sm font-medium text-ink-800">
              날짜
              <input
                type="date"
                className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                value={dateFilter}
                onChange={(event) => setDateFilter(event.target.value)}
              />
            </label>
            <div className="flex items-end gap-2 md:col-span-4">
              <Button type="button" variant="ghost" onClick={resetGameFilters}>
                필터 초기화
              </Button>
              <p className="text-xs text-ink-600">
                표시 {filteredGames.length}경기 / 전체 {games.length}경기
              </p>
            </div>
          </div>
          {gamesError ? <p className="mb-3 text-sm text-red-600">{gamesError}</p> : null}
          {!gamesError && filteredGames.length === 0 ? (
            <p className="text-sm text-ink-700">조건에 맞는 경기가 없습니다.</p>
          ) : null}
          <ul className="space-y-2">
            {filteredGames.map((game) => (
              <li key={game.gameId} className="rounded-xl border border-ink-200 px-3 py-2">
                <p className="text-sm font-semibold text-ink-900">
                  {game.homeTeam} vs {game.awayTeam}
                </p>
                <p className="text-xs text-ink-600">
                  {game.stadiumName} | {new Date(game.startsAt).toLocaleString()}
                </p>
                {game.status !== "SCHEDULED" ? (
                  <p className="mt-1 text-xs font-semibold text-amber-700">
                    경기 상태: {toGameStatusLabel(game.status)}
                    {game.statusReason ? ` · ${game.statusReason}` : ""}
                  </p>
                ) : null}
                <Link to={`/games/${game.gameId}/seats`} className="mt-2 inline-block text-sm font-semibold text-brand-700">
                  좌석 보기
                </Link>
              </li>
            ))}
          </ul>
        </Card>
      </section>
    </main>
  );
}
