import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { useAuth } from "@/features/auth/model";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import { getGamesApi } from "@/features/seat/api/seat-api";
import type { GameSummary } from "@/features/seat/model/types";
import { inUpcomingFortnight, bookingPhase } from "@/features/seat/model/booking-schedule";
import { useSeatSelectionEntry } from "@/features/seat/ui/use-seat-selection-entry";
import { Button, Card } from "@/shared/ui";

const quickLinks = [
  { to: "/sports", label: "스포츠", description: "야구 경기 예매" },
  { to: "/bookings", label: "마이예매", description: "예매/취소/환불 확인" },
  { to: "/tickets", label: "내 티켓", description: "QR 티켓과 입장 상태" },
  { to: "/memberships", label: "멤버십", description: "선예매와 시즌권 혜택" },
  { to: "/support", label: "고객센터", description: "문의와 답변 확인" },
];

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

export function HomePage() {
  const { isAuthenticated } = useAuth();
  const { enterSeats, pendingGameId } = useSeatSelectionEntry();
  const [games, setGames] = useState<GameSummary[]>([]);
  const [gamesLoading, setGamesLoading] = useState(true);
  const [gamesFailed, setGamesFailed] = useState(false);
  const [loadAttempt, setLoadAttempt] = useState(0);
  const [now, setNow] = useState(Date.now);
  useEffect(() => { const timer = window.setInterval(() => setNow(Date.now()), 30000); return () => window.clearInterval(timer); }, []);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState(0);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      try {
        const response = await getGamesApi();
        if (mounted) {
          setGames(response.games);
        }
      } catch {
        if (mounted) {
          setGamesFailed(true);
        }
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

  const availableGames = useMemo(
    () => games.filter((game) => game.status === "SCHEDULED" && inUpcomingFortnight(game, now) && bookingPhase(game, now) !== "CLOSED")
      .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt)).slice(0, 3),
    [games, now]
  );

  return (
    <main className="app-shell">
      <NoticeBanner screen="HOME" />

      <header className="schedule-heading">
        <div><h1 className="section-title">스포츠 티켓 예매를 한 곳에서.</h1><p className="section-desc">다음 경기를 찾고, 함께 응원할 자리를 골라보세요.</p></div>
        <Link to="/sports"><Button type="button">스포츠 예매 시작</Button></Link>
      </header>
      {pendingGameId ? <p role="status" className="mt-5 rounded-xl border border-line-200 bg-white px-5 py-4 text-sm leading-7 text-ink-700">로그인되었습니다. 선택한 경기의 ‘좌석 선택’을 누르면 예매 전용 창이 열립니다.</p> : null}
      <section className="mt-5">
        <Card title="다가오는 경기" description="경기 일정을 확인하고 좌석 선택으로 이동하세요. 전체 일정과 예매 상태는 스포츠 화면에서 확인할 수 있습니다.">
          {gamesLoading ? <p role="status" className="py-6 text-sm text-ink-600">경기 일정을 불러오는 중입니다.</p> : gamesFailed ? (
            <div role="alert" className="rounded-xl bg-red-50 p-5 text-sm text-red-700"><p>경기 일정을 불러오지 못했습니다.</p><Button type="button" variant="ghost" className="mt-3" onClick={() => { setGamesFailed(false); setGamesLoading(true); setLoadAttempt((value) => value + 1); }}>다시 불러오기</Button></div>
          ) : availableGames.length === 0 ? (
            <p className="py-6 text-sm text-ink-700">2주 이내 예정된 경기가 없습니다.</p>
          ) : (
            <ul className="divide-y divide-line-200 rounded-xl border border-line-200">
              {availableGames.map((game) => (
                <li
                  key={game.gameId}
                  className="flex flex-col gap-3 bg-white p-4 md:flex-row md:items-center md:justify-between"
                >
                  <div>
                    <p className="text-base font-black tracking-[-0.04em] text-ink-900">
                      {game.homeTeam} vs {game.awayTeam}
                    </p>
                    <p className="mt-1 text-xs font-bold text-ink-600">
                      {game.stadiumName} · {formatGameDate(game.startsAt)}
                    </p>
                  </div>
                  <Button
                    type="button"
                    variant="ghost"
                    className="min-h-10 px-4"
                    disabled={bookingPhase(game, now) === "UPCOMING"}
                    onClick={() => enterSeats(game.gameId)}
                  >
                    {bookingPhase(game, now) === "UPCOMING" ? "오픈 예정" : bookingPhase(game, now) === "PRESALE" ? "선예매 좌석 선택" : "좌석 선택"}
                  </Button>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </section>
      <nav aria-label="서비스 바로가기" className="home-shortcuts">
        {quickLinks.map((item) => <Link key={item.to} to={item.to}><span className="font-bold">{item.label}</span><span className="text-xs text-ink-600">{item.description}</span></Link>)}
        <Link to={isAuthenticated ? "/notifications" : "/login"}><span className="font-bold">알림 확인</span><span className="text-xs text-ink-600">{isAuthenticated ? `읽지 않은 알림 ${unreadNotificationCount}건` : "로그인 후 내 알림을 확인"}</span></Link>
      </nav>
    </main>
  );
}
