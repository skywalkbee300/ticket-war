import type { ChangeEvent } from "react";
import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { useAuth } from "@/features/auth/model";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import { getGamesApi } from "@/features/seat/api/seat-api";
import type { GameSummary } from "@/features/seat/model/types";
import { openSeatSelectionWindow } from "@/features/seat/ui/open-seat-selection-window";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예매 가능",
  POSTPONED: "일정 변경",
  CANCELED: "예매 중단",
};

const sportTabs = ["야구", "축구", "농구", "배구"];

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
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
  return parsed.toLocaleString(undefined, {
    month: "long",
    day: "numeric",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function SportsPage() {
  const { isAuthenticated } = useAuth();
  const [games, setGames] = useState<GameSummary[]>([]);
  const [gamesError, setGamesError] = useState<string | null>(null);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState(0);
  const [gameSearch, setGameSearch] = useState("");
  const [gameStatusFilter, setGameStatusFilter] = useState("ALL");
  const [stadiumFilter, setStadiumFilter] = useState("ALL");
  const [teamFilter, setTeamFilter] = useState("ALL");
  const [dateFilter, setDateFilter] = useState("");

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
      }
    })();

    return () => {
      mounted = false;
    };
  }, []);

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

  const nextAvailableGame = filteredGames.find((game) => game.status === "SCHEDULED");
  const scheduledCount = games.filter((game) => game.status === "SCHEDULED").length;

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

      <section className="service-hero">
        <div className="grid gap-6 lg:grid-cols-[1.35fr_0.65fr] lg:items-end">
          <div>
            <p className="eyebrow">sports ticket</p>
            <h1 className="section-title mt-3">스포츠</h1>
            <p className="section-desc">
              종목을 선택하고 경기 일정에서 원하는 경기를 예매하세요. 지금은 야구 예매 흐름을
              중심으로 제공합니다.
            </p>
            <div className="mt-5 flex flex-wrap gap-2">
              {sportTabs.map((sport) => {
                const active = sport === "야구";
                return (
                  <button
                    key={sport}
                    type="button"
                    disabled={!active}
                    className={[
                      "min-h-10 rounded-lg border px-5 text-sm font-black transition",
                      active
                        ? "border-brand-700 bg-brand-700 text-white"
                        : "border-line-200 bg-white text-ink-500",
                    ].join(" ")}
                  >
                    {sport}
                    {!active ? <span className="ml-2 text-[11px] font-bold">준비중</span> : null}
                  </button>
                );
              })}
            </div>
            <div className="mt-5 flex flex-wrap gap-2">
              {nextAvailableGame ? (
                <Button
                  type="button"
                  onClick={() => openSeatSelectionWindow(nextAvailableGame.gameId)}
                >
                  가장 빠른 경기 예매
                </Button>
              ) : null}
              <Link to="/bookings">
                <Button type="button" variant="ghost">
                  내 예매 확인
                </Button>
              </Link>
              <Link to="/tickets">
                <Button type="button" variant="ghost">
                  내 티켓 보기
                </Button>
              </Link>
            </div>
          </div>

          <div className="overflow-hidden rounded-2xl border border-line-200 bg-white">
            <div className="border-b border-line-200 p-4">
              <p className="text-xs font-bold text-ink-600">예매 가능 경기</p>
              <p className="mt-2 text-4xl font-black tracking-[-0.06em] text-brand-700">
                {scheduledCount}
              </p>
            </div>
            <Link
              to={isAuthenticated ? "/notifications" : "/login"}
              className="block border-b border-line-200 px-4 py-3 text-sm font-extrabold text-ink-900 hover:bg-brand-50"
            >
              {isAuthenticated
                ? `새 알림 ${unreadNotificationCount > 0 ? `${unreadNotificationCount}건 확인` : "없음"}`
                : "로그인 후 알림 확인"}
            </Link>
            <Link
              to="/memberships"
              className="block px-4 py-3 text-sm font-extrabold text-ink-900 hover:bg-brand-50"
            >
              선예매/멤버십 혜택 보기
            </Link>
          </div>
        </div>
      </section>

      <section className="mt-6 grid gap-4 md:grid-cols-3">
        <Card title="단체 관람" description="단체 좌석 배정과 운영자 검토가 필요한 예매를 신청합니다.">
          <Link to="/group-bookings" className="text-sm font-black text-brand-700 hover:text-brand-500">
            신청하기
          </Link>
        </Card>
        <Card title="거래내역/영수증" description="결제 수단, 환불 상태, 증빙 정보를 확인합니다.">
          <Link to="/transactions" className="text-sm font-black text-brand-700 hover:text-brand-500">
            거래내역 보기
          </Link>
        </Card>
        <Card title="고객지원" description="예매번호나 티켓번호를 기준으로 문의를 등록합니다.">
          <Link to="/support" className="text-sm font-black text-brand-700 hover:text-brand-500">
            문의하기
          </Link>
        </Card>
      </section>

      <section className="mt-6">
        <Card title="경기 찾기" description="팀, 구장, 날짜, 예매 상태로 원하는 경기를 좁혀보세요.">
          <div className="mb-5 grid gap-3 rounded-xl border border-line-200 bg-surface-50 p-4 md:grid-cols-5">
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
                <option value="SCHEDULED">예매 가능</option>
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
              팀
              <select
                className="mt-2 min-h-11 w-full rounded-lg border border-line-200 bg-white px-4 text-sm font-medium text-ink-900"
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
                표시 {filteredGames.length}경기 / 전체 {games.length}경기
              </p>
            </div>
          </div>

          {gamesError ? <p className="mb-3 text-sm font-bold text-red-600">{gamesError}</p> : null}
          {!gamesError && filteredGames.length === 0 ? (
            <p className="text-sm text-ink-700">조건에 맞는 경기가 없습니다.</p>
          ) : null}

          <ul className="divide-y divide-line-200 overflow-hidden rounded-xl border border-line-200">
            {filteredGames.map((game) => (
              <li
                key={game.gameId}
                className="grid gap-3 bg-white p-4 transition hover:bg-surface-50 md:grid-cols-[1fr_auto] md:items-center"
              >
                <div className="flex items-start gap-4">
                  <time className="min-w-16 rounded-lg border border-line-200 bg-surface-50 px-3 py-2 text-center">
                    <span className="block text-xs font-bold text-ink-600">
                      {new Date(game.startsAt).toLocaleDateString(undefined, { month: "short" })}
                    </span>
                    <span className="block text-2xl font-black text-ink-900">
                      {new Date(game.startsAt).getDate()}
                    </span>
                  </time>
                  <div>
                    <p className="text-lg font-black tracking-[-0.04em] text-ink-900">
                      {game.homeTeam} vs {game.awayTeam}
                    </p>
                    <p className="mt-1 text-sm font-medium text-ink-600">
                      {game.stadiumName} · {formatGameDate(game.startsAt)}
                    </p>
                    {game.status !== "SCHEDULED" ? (
                      <p className="mt-2 text-xs font-bold text-brand-700">
                        {game.statusReason ?? "경기 운영 상태가 변경되었습니다."}
                      </p>
                    ) : null}
                  </div>
                </div>
                <div className="flex flex-wrap items-center gap-2 md:justify-end">
                  <span
                    className={`rounded-full px-3 py-1 text-xs font-black ${statusBadgeClass(game.status)}`}
                  >
                    {toGameStatusLabel(game.status)}
                  </span>
                  {game.status === "SCHEDULED" ? (
                    <Button
                      type="button"
                      onClick={() => openSeatSelectionWindow(game.gameId)}
                    >
                      좌석 선택
                    </Button>
                  ) : (
                    <Link to={`/games/${game.gameId}/seats`}>
                      <Button type="button" variant="ghost">
                        상세 확인
                      </Button>
                    </Link>
                  )}
                </div>
              </li>
            ))}
          </ul>
        </Card>
      </section>
    </main>
  );
}
