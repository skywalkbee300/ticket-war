import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";
import { useAuth } from "@/features/auth/model";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import { getGamesApi } from "@/features/seat/api/seat-api";
import type { GameSummary } from "@/features/seat/model/types";
import { openSeatSelectionWindow } from "@/features/seat/ui/open-seat-selection-window";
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
  return parsed.toLocaleString(undefined, {
    month: "long",
    day: "numeric",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function HomePage() {
  const { isAuthenticated } = useAuth();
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

  const availableGames = useMemo(
    () => games.filter((game) => game.status === "SCHEDULED").slice(0, 3),
    [games]
  );

  return (
    <main className="app-shell">
      <NoticeBanner screen="HOME" />

      <section className="service-hero">
        <div className="grid gap-6 lg:grid-cols-[1.1fr_0.9fr] lg:items-stretch">
          <div>
            <p className="eyebrow">ticket-war ticketing</p>
            <h1 className="section-title mt-3">스포츠 티켓 예매를 한 곳에서.</h1>
            <p className="section-desc">
              경기 일정 확인, 좌석 선택, 결제, 모바일 티켓 확인까지 실제 예매 흐름에 맞춰
              필요한 메뉴만 빠르게 이동할 수 있게 정리했습니다.
            </p>
            <div className="mt-6 flex flex-wrap gap-2">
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

            <div className="mt-7 grid grid-cols-2 gap-2 sm:grid-cols-5">
              {quickLinks.map((item) => (
                <Link
                  key={item.to}
                  to={item.to}
                  className="rounded-xl border border-line-200 bg-surface-50 p-3 transition hover:border-brand-100 hover:bg-brand-50"
                >
                  <p className="text-sm font-black text-ink-900">{item.label}</p>
                  <p className="mt-1 text-xs leading-5 text-ink-600">{item.description}</p>
                </Link>
              ))}
            </div>
          </div>

          <div className="grid overflow-hidden rounded-2xl border border-line-200 bg-surface-50">
            <div className="border-b border-line-200 bg-ink-900 p-5 text-white">
              <p className="text-xs font-black uppercase tracking-[0.18em] text-brand-100">sports</p>
              <p className="mt-2 text-2xl font-black tracking-[-0.05em]">야구 예매</p>
              <p className="mt-2 text-sm leading-6 text-white/75">
                팀, 구장, 날짜로 경기를 찾고 바로 좌석 선택으로 이동합니다.
              </p>
            </div>
            <Link
              to="/sports"
              className="group flex items-center justify-between border-b border-line-200 bg-white px-5 py-4 transition hover:bg-brand-50"
            >
              <span>
                <span className="block text-sm font-black text-ink-900">KBO 경기 보기</span>
                <span className="mt-1 block text-xs text-ink-600">예매 가능한 경기와 변경 일정을 확인</span>
              </span>
              <span className="text-sm font-black text-brand-700">바로가기</span>
            </Link>
            <Link
              className="flex items-center justify-between bg-white px-5 py-4 transition hover:bg-brand-50"
              to={isAuthenticated ? "/notifications" : "/login"}
            >
              <span>
                <span className="block text-sm font-black text-ink-900">알림 확인</span>
                <span className="mt-1 block text-xs text-ink-600">
                  {isAuthenticated
                    ? unreadNotificationCount > 0
                      ? `읽지 않은 알림 ${unreadNotificationCount}건`
                      : "새 알림 없음"
                    : "로그인 후 내 알림을 확인"}
                </span>
              </span>
              <span className="text-sm font-black text-brand-700">보기</span>
            </Link>
          </div>
        </div>
      </section>

      <section className="mt-5 grid gap-4 md:grid-cols-3">
        <Card title="스포츠 선택" description="야구 예매 흐름을 중심으로 경기 탐색과 좌석 선택을 제공합니다.">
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

      <section className="mt-5">
        <Card title="곧 예매 가능한 경기" description="예매 가능한 경기 일부를 먼저 보여드립니다. 전체 일정은 스포츠 예매에서 확인하세요.">
          {availableGames.length === 0 ? (
            <p className="text-sm text-ink-700">현재 바로 예매 가능한 경기가 없습니다.</p>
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
                    onClick={() => openSeatSelectionWindow(game.gameId)}
                  >
                    좌석 선택
                  </Button>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </section>
    </main>
  );
}
