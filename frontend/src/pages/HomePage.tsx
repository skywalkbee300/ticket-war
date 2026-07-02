import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import { getGamesApi } from "@/features/seat/api/seat-api";
import type { GameSummary } from "@/features/seat/model/types";
import { Button, Card } from "@/shared/ui";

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

export function HomePage() {
  const [games, setGames] = useState<GameSummary[]>([]);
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
          setGames([]);
        }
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

  const availableGames = useMemo(
    () => games.filter((game) => game.status === "SCHEDULED").slice(0, 3),
    [games]
  );

  return (
    <main className="app-shell">
      <NoticeBanner screen="HOME" />

      <section className="service-hero relative">
        <div className="absolute right-[-7rem] top-[-7rem] h-72 w-72 rounded-full bg-accent-100 blur-3xl" />
        <div className="relative grid gap-8 lg:grid-cols-[1.15fr_0.85fr] lg:items-center">
          <div>
            <p className="eyebrow">ticket-war sports</p>
            <h1 className="section-title mt-4">야구장 예매를 더 빠르고 선명하게.</h1>
            <p className="section-desc">
              스포츠를 선택하고, 원하는 경기를 고른 뒤, 좌석 선택부터 모바일 티켓 입장까지
              한 번에 이어가세요.
            </p>
            <div className="mt-7 flex flex-wrap gap-3">
              <Link to="/sports">
                <Button type="button">스포츠 예매 시작</Button>
              </Link>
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

          <div className="grid gap-3">
            <Link
              to="/sports"
              className="group rounded-[1.6rem] bg-ink-900 p-5 text-white shadow-[0_20px_60px_rgba(22,18,15,0.22)]"
            >
              <p className="text-xs font-black uppercase tracking-[0.22em] text-brand-100">baseball</p>
              <p className="mt-3 text-3xl font-black tracking-[-0.06em]">야구 예매</p>
              <p className="mt-2 text-sm font-medium text-white/75">
                경기 일정, 구장, 팀을 보고 바로 좌석을 선택합니다.
              </p>
              <span className="mt-5 inline-block text-sm font-black text-brand-100 group-hover:text-white">
                경기 보러가기
              </span>
            </Link>
            <div className="grid gap-3 sm:grid-cols-2">
              <Link className="rounded-[1.4rem] border border-line-200 bg-white/80 p-4" to="/memberships">
                <p className="text-sm font-black text-ink-900">멤버십</p>
                <p className="mt-1 text-xs leading-5 text-ink-600">선예매와 시즌권 혜택 확인</p>
              </Link>
              <Link className="rounded-[1.4rem] border border-line-200 bg-white/80 p-4" to="/notifications">
                <p className="text-sm font-black text-ink-900">알림</p>
                <p className="mt-1 text-xs leading-5 text-ink-600">
                  {unreadNotificationCount > 0
                    ? `읽지 않은 알림 ${unreadNotificationCount}건`
                    : "새 알림 없음"}
                </p>
              </Link>
            </div>
          </div>
        </div>
      </section>

      <section className="mt-6 grid gap-4 md:grid-cols-3">
        <Card title="스포츠 선택" description="지금은 야구 예매 흐름을 중심으로 제공합니다.">
          <Link to="/sports" className="text-sm font-black text-brand-700 hover:text-brand-500">
            스포츠 예매로 이동
          </Link>
        </Card>
        <Card title="단체 관람" description="단체 좌석 배정과 운영자 검토가 필요한 예매를 신청합니다.">
          <Link to="/group-bookings" className="text-sm font-black text-brand-700 hover:text-brand-500">
            단체 관람 신청
          </Link>
        </Card>
        <Card title="고객지원" description="예매번호나 티켓번호를 기준으로 문의를 등록합니다.">
          <Link to="/support" className="text-sm font-black text-brand-700 hover:text-brand-500">
            문의하기
          </Link>
        </Card>
      </section>

      <section className="mt-6">
        <Card title="곧 예매 가능한 경기" description="예매 가능한 경기 일부를 먼저 보여드립니다. 전체 일정은 스포츠 예매에서 확인하세요.">
          {availableGames.length === 0 ? (
            <p className="text-sm text-ink-700">현재 바로 예매 가능한 경기가 없습니다.</p>
          ) : (
            <ul className="grid gap-3 md:grid-cols-3">
              {availableGames.map((game) => (
                <li key={game.gameId} className="rounded-[1.4rem] border border-line-200 bg-white/80 p-4">
                  <p className="text-base font-black tracking-[-0.04em] text-ink-900">
                    {game.homeTeam} vs {game.awayTeam}
                  </p>
                  <p className="mt-1 text-xs font-bold text-ink-600">
                    {game.stadiumName} · {formatGameDate(game.startsAt)}
                  </p>
                  <Link to={`/games/${game.gameId}/seats`} className="mt-4 inline-block">
                    <Button type="button" variant="ghost" className="min-h-10 px-4">
                      좌석 선택
                    </Button>
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </section>
    </main>
  );
}
