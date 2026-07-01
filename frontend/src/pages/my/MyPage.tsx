import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router";
import { getMyMembershipsApi } from "@/features/membership/api/membership-api";
import type { MembershipSubscription } from "@/features/membership/model/types";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import {
  loadUserPreferences,
  saveUserPreferences,
  type UserPreferences,
} from "@/features/user-experience/model/user-preferences";
import { getApiErrorMessage } from "@/shared/api";
import { getAccessToken } from "@/shared/auth/session";
import { getSessionProfileFromAccessToken } from "@/shared/auth/jwt";
import { Button, Card, Input } from "@/shared/ui";

const ROLE_LABEL: Record<string, string> = {
  USER: "일반 사용자",
  ADMIN: "관리자",
  SUPER_ADMIN: "슈퍼 관리자",
  OPS_ADMIN: "운영 관리자",
  POLICY_ADMIN: "정책 관리자",
  GAME_ADMIN: "경기 관리자",
  SEAT_ADMIN: "좌석 관리자",
  PAYMENT_ADMIN: "결제 관리자",
  BOX_OFFICE_ADMIN: "매표소 관리자",
  GATE_ADMIN: "검표 관리자",
  AUDITOR: "감사 담당자",
};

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

function toRoleLabel(role: string | null): string {
  if (!role) {
    return "확인 필요";
  }
  return ROLE_LABEL[role] ?? role;
}

function membershipSummary(memberships: MembershipSubscription[]): string {
  if (memberships.length === 0) {
    return "활성 멤버십 없음";
  }
  return memberships.map((membership) => membership.planName).join(", ");
}

export function MyPage() {
  const [preferences, setPreferences] = useState<UserPreferences>(() => loadUserPreferences());
  const [draft, setDraft] = useState<UserPreferences>(() => loadUserPreferences());
  const [memberships, setMemberships] = useState<MembershipSubscription[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [message, setMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [passwordNotice, setPasswordNotice] = useState<string | null>(null);

  const profile = useMemo(() => getSessionProfileFromAccessToken(getAccessToken()), []);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      setLoading(true);
      try {
        const [membershipResponse, unreadResponse] = await Promise.all([
          getMyMembershipsApi(),
          getUnreadNotificationCountApi(),
        ]);
        if (!mounted) {
          return;
        }
        setMemberships(membershipResponse.memberships);
        setUnreadCount(unreadResponse.unreadCount);
        setErrorMessage(null);
      } catch (error) {
        if (!mounted) {
          return;
        }
        setErrorMessage(getApiErrorMessage(error, "마이페이지 정보를 불러오지 못했습니다."));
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

  function handleSavePreferences() {
    saveUserPreferences(draft);
    setPreferences(draft);
    setMessage("마이페이지 설정을 저장했습니다.");
    setPasswordNotice(null);
  }

  function handlePasswordGuide() {
    setPasswordNotice(
      "비밀번호 변경 API가 연결되면 이 영역에서 현재 비밀번호 확인 후 새 비밀번호로 변경할 예정입니다."
    );
    setMessage(null);
  }

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          my page
        </p>
        <h1 className="section-title mt-3">마이페이지</h1>
        <p className="section-desc">
          계정 정보, 멤버십 상태, 알림 설정, 예매/티켓/거래내역 진입점을 한 곳에서 확인합니다.
        </p>
      </header>

      {message ? (
        <p className="mb-4 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700">
          {message}
        </p>
      ) : null}
      {passwordNotice ? (
        <p className="mb-4 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-700">
          {passwordNotice}
        </p>
      ) : null}
      {errorMessage ? (
        <p className="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {errorMessage}
        </p>
      ) : null}

      <section className="grid gap-4 lg:grid-cols-[1fr_1fr]">
        <Card title="계정 요약" description="현재 로그인 세션 기준으로 확인 가능한 계정 정보입니다.">
          {loading ? <p className="text-sm text-ink-700">계정 정보를 불러오는 중입니다...</p> : null}
          <dl className="grid gap-3 text-sm text-ink-700 sm:grid-cols-2">
            <div>
              <dt className="font-semibold text-ink-900">사용자 ID</dt>
              <dd>{profile.userId ?? "-"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">이메일</dt>
              <dd>{profile.email ?? "토큰에 이메일 정보 없음"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">권한</dt>
              <dd>{toRoleLabel(profile.role)}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">표시 이름</dt>
              <dd>{preferences.displayName || "미설정"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">연락처</dt>
              <dd>{preferences.phoneNumber || "미설정"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">멤버십</dt>
              <dd>{membershipSummary(memberships)}</dd>
            </div>
          </dl>
          {memberships.length > 0 ? (
            <ul className="mt-4 space-y-2 text-xs text-ink-700">
              {memberships.map((membership) => (
                <li key={`${membership.planCode}-${membership.endsAt}`}>
                  {membership.planName} · {membership.status} · 만료 {formatDateTime(membership.endsAt)}
                </li>
              ))}
            </ul>
          ) : null}
        </Card>

        <Card title="빠른 이동" description="예매 후 확인해야 할 사용자 기능을 모았습니다.">
          <div className="grid gap-2 sm:grid-cols-2">
            <Link to="/bookings">
              <Button type="button" variant="ghost" className="w-full">
                내 예매
              </Button>
            </Link>
            <Link to="/tickets">
              <Button type="button" variant="ghost" className="w-full">
                내 티켓
              </Button>
            </Link>
            <Link to="/transactions">
              <Button type="button" variant="ghost" className="w-full">
                거래내역/영수증
              </Button>
            </Link>
            <Link to="/memberships">
              <Button type="button" variant="ghost" className="w-full">
                멤버십 센터
              </Button>
            </Link>
            <Link to="/notifications">
              <Button type="button" variant="ghost" className="w-full">
                내 알림 {unreadCount > 0 ? `(${unreadCount})` : ""}
              </Button>
            </Link>
            <Link to="/">
              <Button type="button" variant="ghost" className="w-full">
                경기 탐색
              </Button>
            </Link>
          </div>
        </Card>
      </section>

      <section className="mt-4 grid gap-4 lg:grid-cols-[1fr_1fr]">
        <Card title="개인정보 표시 설정" description="백엔드 프로필 API 연결 전까지 로컬 선호값으로 관리합니다.">
          <div className="grid gap-3">
            <label className="text-sm font-medium text-ink-800">
              표시 이름
              <Input
                className="mt-1"
                value={draft.displayName}
                onChange={(event) =>
                  setDraft((current) => ({ ...current, displayName: event.target.value }))
                }
                placeholder="예: 잠실 1루 팬"
              />
            </label>
            <label className="text-sm font-medium text-ink-800">
              연락처
              <Input
                className="mt-1"
                value={draft.phoneNumber}
                onChange={(event) =>
                  setDraft((current) => ({ ...current, phoneNumber: event.target.value }))
                }
                placeholder="예: 010-0000-0000"
              />
            </label>
            <div className="flex flex-wrap gap-2">
              <Button type="button" onClick={handleSavePreferences}>
                설정 저장
              </Button>
              <Button type="button" variant="ghost" onClick={handlePasswordGuide}>
                비밀번호 변경 안내
              </Button>
            </div>
          </div>
        </Card>

        <Card title="알림 설정" description="예매 상태 변화와 취소표 offer 알림 수신 여부를 정리합니다.">
          <div className="space-y-3 text-sm text-ink-800">
            <label className="flex items-start gap-2">
              <input
                type="checkbox"
                checked={draft.emailNotificationsEnabled}
                onChange={(event) =>
                  setDraft((current) => ({
                    ...current,
                    emailNotificationsEnabled: event.target.checked,
                  }))
                }
              />
              이메일 알림 수신
            </label>
            <label className="flex items-start gap-2">
              <input
                type="checkbox"
                checked={draft.ticketReminderEnabled}
                onChange={(event) =>
                  setDraft((current) => ({
                    ...current,
                    ticketReminderEnabled: event.target.checked,
                  }))
                }
              />
              경기 전 티켓 확인 알림 수신
            </label>
            <label className="flex items-start gap-2">
              <input
                type="checkbox"
                checked={draft.resaleOfferEnabled}
                onChange={(event) =>
                  setDraft((current) => ({
                    ...current,
                    resaleOfferEnabled: event.target.checked,
                  }))
                }
              />
              취소표 offer 알림 수신
            </label>
          </div>
          <p className="mt-4 text-xs text-ink-600">
            알림 실발송 채널이 늘어나면 이 설정을 서버 수신 설정 API와 연결할 수 있습니다.
          </p>
        </Card>
      </section>
    </main>
  );
}
