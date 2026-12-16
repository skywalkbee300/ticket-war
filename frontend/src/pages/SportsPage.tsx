import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import type { ChangeEvent } from "react";
import { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { useAuth } from "@/features/auth/model";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import { getGamesApi } from "@/features/seat/api/seat-api";
import type { GameSummary } from "@/features/seat/model/types";
import { bookingPhase, bookingTimes, inUpcomingFortnight, koreaDate } from "@/features/seat/model/booking-schedule";
import { useSeatSelectionEntry } from "@/features/seat/ui/use-seat-selection-entry";
import { HomeTeamChoice } from "@/features/seat/ui/HomeTeamChoice";
import { getApiErrorMessage } from "@/shared/api";
import { Button } from "@/shared/ui";

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예매 가능",
  POSTPONED: "일정 변경",
  CANCELED: "예매 중단",
};



function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? "상태 확인 필요";
}

function statusBadgeClass(status: string): string {
  if (status === "SCHEDULED") {
    return "bg-brand-50 text-brand-700";
  }
  if (status === "POSTPONED") {
    return "bg-accent-100 text-accent-700";
  }
  return "bg-surface-100 text-ink-700";
}

function formatGameDate(value: string): string {
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return formatKoreaDateTime(parsed, {
    timeZone: "Asia/Seoul",
    month: "long",
    day: "numeric",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function SportsPage() {
  const { isAuthenticated } = useAuth();
  const { enterSeats, pendingGameId } = useSeatSelectionEntry();
  const [games, setGames] = useState<GameSummary[]>([]);
  const [now, setNow] = useState(Date.now);
  useEffect(() => { const timer = window.setInterval(() => setNow(Date.now()), 30000); return () => window.clearInterval(timer); }, []);
  const [gamesError, setGamesError] = useState<string | null>(null);
  const [gamesLoading, setGamesLoading] = useState(true);
  const [loadAttempt, setLoadAttempt] = useState(0);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState(0);
  const [gameSearch, setGameSearch] = useState("");
  const [gameStatusFilter, setGameStatusFilter] = useState("ALL");
  const [stadiumFilter, setStadiumFilter] = useState("ALL");
  const [searchParams, setSearchParams] = useSearchParams();
  const [dateFilter, setDateFilter] = useState("");
  const [filtersExpanded, setFiltersExpanded] = useState(false);

  useEffect(() => {
    let mounted = true;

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
      } finally {
        if (mounted) setGamesLoading(false);
      }
    })();

    return () => {
      mounted = false;
    };
  }, [loadAttempt]);

  useEffect(() => {
    let mounted = true;

    if (isAuthenticated) {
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
    }

    return () => {
      mounted = false;
    };
  }, [isAuthenticated]);

  const stadiumOptions = useMemo(
    () => Array.from(new Set(games.map((game) => game.stadiumName))).sort(),
    [games]
  );

  const teamOptions = useMemo(
    () =>
      Array.from(new Set(games.map((game) => game.homeTeam))).sort(),
    [games]
  );

  const requestedTeam = searchParams.get("homeTeam") ?? "";
  const teamFilter = teamOptions.includes(requestedTeam) ? requestedTeam : "";

  function setTeamFilter(team: string) {
    resetDetailFilters();
    setSearchParams((current) => {
      const next = new URLSearchParams(current);
      if (team) next.set("homeTeam", team);
      else next.delete("homeTeam");
      return next;
    });
  }

  const upcomingGames = useMemo(() => games.filter((game) => game.homeTeam === teamFilter && inUpcomingFortnight(game, now) && bookingPhase(game, now) !== "CLOSED"), [games, now, teamFilter]);

  const filteredGames = useMemo(() => {
    if (!teamFilter) return [];
    const normalizedSearch = gameSearch.trim().toLowerCase();
    return games.filter((game) => {
      if (!inUpcomingFortnight(game, now) || bookingPhase(game, now) === "CLOSED") return false;
      const gameDate = koreaDate(Date.parse(game.startsAt));
      const searchableText = `${game.homeTeam} ${game.awayTeam} ${game.stadiumName}`.toLowerCase();
      if (normalizedSearch && !searchableText.includes(normalizedSearch)) {
        return false;
      }
      if (["OPEN", "UPCOMING", "PRESALE"].includes(gameStatusFilter)
        ? game.status !== "SCHEDULED" || bookingPhase(game, now) !== gameStatusFilter
        : gameStatusFilter !== "ALL" && game.status !== gameStatusFilter) {
        return false;
      }
      if (stadiumFilter !== "ALL" && game.stadiumName !== stadiumFilter) {
        return false;
      }
      if (game.homeTeam !== teamFilter) {
        return false;
      }
      if (dateFilter && gameDate !== dateFilter) {
        return false;
      }
      return true;
    });
  }, [dateFilter, gameSearch, gameStatusFilter, games, stadiumFilter, teamFilter, now]);


  function resetDetailFilters() {
    setGameSearch("");
    setGameStatusFilter("ALL");
    setStadiumFilter("ALL");
    setDateFilter("");
  }

  function resetGameFilters() {
    setTeamFilter("");
  }

  function handleStatusFilterChange(event: ChangeEvent<HTMLSelectElement>) {
    setGameStatusFilter(event.target.value);
  }

  return (
    <main className="app-shell schedule-shell">
      <NoticeBanner screen="HOME" />
      <header className="schedule-heading schedule-heading-compact">
        <div className="schedule-heading-copy">
          <h1 className="text-3xl font-black leading-tight tracking-tight">스포츠</h1>
          <p className="schedule-heading-description text-sm text-ink-600">홈팀을 고르면 오늘부터 2주 이내 일정을 확인할 수 있습니다.</p>
        </div>
        {teamFilter ? <p className="schedule-heading-summary"><span>{teamFilter} 홈 경기</span><strong className="text-brand-700">{upcomingGames.length}경기</strong></p> : null}
      </header>
      {pendingGameId && games.some((game) => game.gameId === pendingGameId) ? <p role="status" className="mt-5 rounded-xl border border-line-200 bg-white px-5 py-4 text-sm leading-7 text-ink-700">로그인되었습니다. 선택한 경기의 ‘좌석 선택’을 누르면 예매 전용 창이 열립니다.</p> : null}
      <div className="schedule-utility">
        <span className="text-xs font-semibold text-ink-600">일정은 로그인 없이 확인할 수 있습니다.</span>
        <nav aria-label="예매 바로가기" className="flex flex-wrap gap-5 text-xs font-bold text-ink-700">
          <Link to="/bookings">내 예매 확인</Link>
          <Link to="/tickets">내 티켓 보기</Link>
          <Link to={isAuthenticated ? "/notifications" : "/login"}>
            {isAuthenticated ? `새 알림 ${unreadNotificationCount > 0 ? `${unreadNotificationCount}건 확인` : "없음"}` : "로그인 후 알림 확인"}
          </Link>
        </nav>
      </div>
      <section className="schedule-board" aria-labelledby="schedule-heading">
        <fieldset className="mb-5 min-w-0"><legend className="mb-3 text-sm font-bold">홈팀 선택</legend>
          <div className="team-picker" aria-label="홈팀 선택">
            {teamOptions.map((team) => <HomeTeamChoice key={team} team={team} selected={teamFilter === team} onSelect={() => setTeamFilter(team)} />)}
          </div>
        </fieldset>
        <div className="flex flex-wrap items-end justify-between gap-3 pb-5">
          <div><h2 id="schedule-heading" className="text-2xl font-black tracking-tight">경기 찾기</h2></div>
          <span className="text-xs text-ink-600">구장 · 날짜 · 팀별 일정</span>
        </div>
          <div className="schedule-status-tabs" aria-label="빠른 예매 상태 선택">
            {[{ value: "ALL", label: "전체" }, { value: "OPEN", label: "일반 예매 중" }, { value: "PRESALE", label: "선예매 중" }, { value: "UPCOMING", label: "오픈 예정" }].map((item) => <button key={item.value} type="button" aria-pressed={gameStatusFilter === item.value} onClick={() => setGameStatusFilter(item.value)}>{item.label}</button>)}
          </div>
          <button type="button" className="min-h-11 text-xs font-bold text-ink-700"
            aria-expanded={filtersExpanded} aria-controls="schedule-filters"
            onClick={() => setFiltersExpanded((value) => !value)}>
            {filtersExpanded ? "상세 조건 접기" : "상세 조건 펼치기"}
          </button>
          <div id="schedule-filters" data-expanded={filtersExpanded} className="schedule-filters grid gap-3 md:grid-cols-5">
            <label className="text-sm font-extrabold text-ink-800 md:col-span-2">
              경기 검색
              <input
                className="mt-2 min-h-11 w-full rounded-lg border border-line-200 bg-white px-4 text-sm font-medium text-ink-900 outline-none transition placeholder:text-ink-500 focus:border-brand-500 focus:ring-4 focus:ring-brand-100"
                value={gameSearch}
                onChange={(event) => setGameSearch(event.target.value)}
                placeholder="팀, 구장 검색"
              />
            </label>
            <label className="text-sm font-extrabold text-ink-800">
              상태
              <select
                className="mt-2 min-h-11 w-full rounded-lg border border-line-200 bg-white px-4 text-sm font-medium text-ink-900"
                value={gameStatusFilter}
                onChange={handleStatusFilterChange}
              >
                <option value="ALL">전체</option>
                <option value="OPEN">일반 예매 중</option>
                <option value="PRESALE">선예매 중</option>
                <option value="UPCOMING">오픈 예정</option>
                <option value="SCHEDULED">정상 진행</option>
                <option value="POSTPONED">일정 변경</option>
                <option value="CANCELED">예매 중단</option>
              </select>
            </label>
            <label className="text-sm font-extrabold text-ink-800">
              구장
              <select
                className="mt-2 min-h-11 w-full rounded-lg border border-line-200 bg-white px-4 text-sm font-medium text-ink-900"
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
            <label className="text-sm font-extrabold text-ink-800">
              날짜
              <input
                type="date"
                className="mt-2 min-h-11 w-full rounded-lg border border-line-200 bg-white px-4 text-sm font-medium text-ink-900"
                value={dateFilter}
                onChange={(event) => setDateFilter(event.target.value)}
              />
            </label>
            <div className="flex flex-wrap items-end gap-3 md:col-span-4">
              <Button type="button" variant="ghost" onClick={resetGameFilters}>
                필터 초기화
              </Button>
              <p className="pb-3 text-xs font-bold text-ink-600">
                표시 {filteredGames.length}경기 / 2주 일정 {upcomingGames.length}경기
              </p>
            </div>
          </div>


        {gamesLoading ? <p role="status" className="py-12 text-center text-sm text-ink-600">경기 일정을 불러오는 중입니다.</p> : null}
        {gamesError ? <div role="alert" className="my-4 rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-700"><p>{gamesError}</p><Button type="button" variant="ghost" className="mt-3" onClick={() => { setGamesError(null); setGamesLoading(true); setLoadAttempt((value) => value + 1); }}>다시 불러오기</Button></div> : null}
        {!gamesLoading && !gamesError && filteredGames.length === 0 ? <div className="my-5 rounded-xl border border-dashed border-line-200 bg-surface-100 px-5 py-12 text-center"><p className="text-sm font-bold text-ink-700">{!teamFilter ? "먼저 홈팀을 선택해 주세요. 선택한 팀의 2주 이내 홈 경기만 표시됩니다." : upcomingGames.length === 0 ? `${teamFilter}의 2주 이내 예매 가능한 홈 경기 일정이 없습니다.` : "선택한 상세 조건에 맞는 홈 경기가 없습니다."}</p>{teamFilter && upcomingGames.length > 0 ? <><p className="mt-3 text-sm leading-6 text-ink-600">팀 일정은 있지만 검색어나 날짜 등의 조건으로 숨겨졌습니다.</p><Button type="button" variant="ghost" className="mt-4" onClick={resetDetailFilters}>상세 조건만 초기화</Button></> : teamFilter ? <p className="mt-3 text-sm leading-6 text-ink-600">다른 홈팀을 선택해 보세요. 이미 시작했거나 예매가 마감된 경기는 표시하지 않습니다.</p> : null}</div> : null}
        <ul className="match-list">
          {filteredGames.map((game, index) => (
            <li key={game.gameId} className="match-row" style={{ animationDelay: `${Math.min(index, 6) * 45}ms` }}>
              <time dateTime={game.startsAt} className="match-date">
                <span className="text-xs font-semibold text-ink-600">{new Date(game.startsAt).toLocaleDateString("ko-KR", { timeZone: "Asia/Seoul", month: "short" })}</span>
                <span className="match-day">{koreaDate(Date.parse(game.startsAt)).slice(-2)}</span>
                <span className="text-xs text-ink-600">{new Date(game.startsAt).toLocaleDateString("ko-KR", { timeZone: "Asia/Seoul", weekday: "short" })}</span>
              </time>
              <div className="min-w-0">
                <p className="mb-2 text-xs font-semibold text-ink-600">{game.stadiumName}</p>
                <h3 className="match-teams">{game.homeTeam} <span className="match-versus">vs</span> {game.awayTeam}</h3>
                <p className="mt-2 text-xs text-ink-600">{formatGameDate(game.startsAt)}</p>
                {game.status !== "SCHEDULED" ? <p className="mt-2 text-xs text-brand-700">{game.statusReason ?? "경기 운영 상태가 변경되었습니다."}</p> : null}
              </div>
              <div className="match-action">
                <span className={`rounded-full px-2.5 py-1 text-[11px] font-bold ${statusBadgeClass(game.status)}`}>{game.status === "SCHEDULED" ? ({ UPCOMING: "오픈 예정", PRESALE: "선예매 진행", OPEN: "예매 가능", CLOSED: "예매 마감" }[bookingPhase(game, now)]) : toGameStatusLabel(game.status)}</span>
                {game.status === "SCHEDULED" ? (
                  <><p className="text-xs text-ink-600">일반 오픈 {new Date(bookingTimes(game).general).toLocaleString("ko-KR", { timeZone: "Asia/Seoul", month: "numeric", day: "numeric", hour: "2-digit", minute: "2-digit", hour12: false })}</p><Button className="min-w-28" type="button" disabled={bookingPhase(game, now) === "UPCOMING" || bookingPhase(game, now) === "CLOSED"} onClick={() => enterSeats(game.gameId)}>{bookingPhase(game, now) === "PRESALE" ? "선예매 좌석 선택" : bookingPhase(game, now) === "UPCOMING" ? "오픈 예정" : "좌석 선택"}<span aria-hidden="true"> →</span></Button></>
                ) : <Link className="inline-flex min-h-10 items-center justify-center rounded-lg border border-line-200 px-5 text-sm font-bold" to={`/games/${game.gameId}/seats`}>상세 확인</Link>}
              </div>
            </li>
          ))}
        </ul>
      </section>
      <footer className="schedule-help">

        <nav aria-label="관람 도움말" className="flex flex-wrap gap-x-7 gap-y-3 text-sm font-semibold">
          <Link to="/group-bookings">단체 관람 신청</Link><Link to="/transactions">거래내역/영수증</Link><Link to="/memberships">선예매/멤버십 혜택 보기</Link><Link to="/support">고객지원</Link>
        </nav>
      </footer>
    </main>
  );
}
