import { useEffect, useState } from "react";
import { Link } from "react-router";
import {
  getMembershipPlansApi,
  getMyMembershipsApi,
  subscribeMembershipApi,
} from "@/features/membership/api/membership-api";
import type {
  BookingAudienceType,
  MembershipPlan,
  MembershipSubscription,
} from "@/features/membership/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const BENEFIT_LABELS: Record<BookingAudienceType, string> = {
  GENERAL: "일반 예매",
  PRESALE: "선예매",
  EARLY_PRESALE: "선선예매",
  SEASON_TICKET_HOLDER: "시즌권자 예매",
  RESERVED_SEAT_HOLDER: "예약석 대상자",
  INVITATION_GUEST: "초대권 대상자",
  GROUP_BOOKING_MANAGER: "단체 예매 담당자",
};

function formatPrice(price: number): string {
  if (price <= 0) {
    return "가입비 없음";
  }
  return `${price.toLocaleString()}원`;
}

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  return new Date(value).toLocaleString();
}

function formatBenefits(benefits: BookingAudienceType[]): string {
  if (benefits.length === 0) {
    return "추가 예매 자격 없음";
  }
  return benefits.map((benefit) => BENEFIT_LABELS[benefit] ?? benefit).join(", ");
}

export function MembershipPage() {
  const [plans, setPlans] = useState<MembershipPlan[]>([]);
  const [memberships, setMemberships] = useState<MembershipSubscription[]>([]);
  const [loading, setLoading] = useState(true);
  const [subscribingCode, setSubscribingCode] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadMemberships = async () => {
    const [planResponse, membershipResponse] = await Promise.all([
      getMembershipPlansApi(),
      getMyMembershipsApi(),
    ]);
    setPlans(planResponse.plans);
    setMemberships(membershipResponse.memberships);
  };

  useEffect(() => {
    let mounted = true;

    void (async () => {
      try {
        await loadMemberships();
        if (mounted) {
          setError(null);
        }
      } catch (loadError) {
        if (mounted) {
          setError(getApiErrorMessage(loadError, "멤버십 정보를 불러오지 못했습니다."));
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

  const handleSubscribe = async (plan: MembershipPlan) => {
    setSubscribingCode(plan.code);
    setMessage(null);
    setError(null);

    try {
      const subscription = await subscribeMembershipApi({ planCode: plan.code });
      setMessage(`${subscription.planName} 가입이 반영되었습니다.`);
      try {
        await loadMemberships();
      } catch (reloadError) {
        setError(
          getApiErrorMessage(
            reloadError,
            "가입은 완료됐지만 최신 멤버십 상태를 다시 불러오지 못했습니다. 새로고침해 주세요."
          )
        );
      }
    } catch (subscribeError) {
      setError(getApiErrorMessage(subscribeError, "멤버십 가입 처리 중 오류가 발생했습니다."));
    } finally {
      setSubscribingCode(null);
    }
  };

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          membership
        </p>
        <h1 className="section-title mt-3">멤버십 센터</h1>
        <p className="section-desc">
          선예매, 선선예매, 시즌권자 예매처럼 일반 오픈 전 접근 가능한 자격을 확인합니다.
        </p>
      </header>

      {message ? (
        <p className="mb-4 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700">
          {message}
        </p>
      ) : null}
      {error ? (
        <p className="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {error}
        </p>
      ) : null}

      <section className="grid gap-4 lg:grid-cols-[1.4fr_0.8fr]">
        <Card title="가입 가능한 멤버십" description="멤버십별 예매 접근 혜택을 확인합니다.">
          {loading ? <p className="text-sm text-ink-600">멤버십 정보를 불러오는 중입니다.</p> : null}
          {!loading && plans.length === 0 ? (
            <p className="text-sm text-ink-600">현재 가입 가능한 멤버십이 없습니다.</p>
          ) : null}
          <div className="space-y-3">
            {plans.map((plan) => (
              <article key={plan.code} className="rounded-2xl border border-ink-200 p-4">
                <div className="flex flex-col gap-3 md:flex-row md:items-start md:justify-between">
                  <div>
                    <p className="text-base font-semibold text-ink-900">{plan.name}</p>
                    <p className="mt-1 text-sm text-ink-600">
                      {plan.description ?? "구단 예매 정책에 따라 우선 예매 자격을 제공합니다."}
                    </p>
                    <dl className="mt-3 grid gap-2 text-xs text-ink-600 md:grid-cols-3">
                      <div>
                        <dt className="font-semibold text-ink-800">가입비</dt>
                        <dd>{formatPrice(plan.price)}</dd>
                      </div>
                      <div>
                        <dt className="font-semibold text-ink-800">기간</dt>
                        <dd>{plan.durationDays}일</dd>
                      </div>
                      <div>
                        <dt className="font-semibold text-ink-800">예매 혜택</dt>
                        <dd>{formatBenefits(plan.benefits)}</dd>
                      </div>
                    </dl>
                    {plan.subscribed ? (
                      <p className="mt-3 text-xs font-semibold text-green-700">
                        가입됨 · 만료 {formatDateTime(plan.subscriptionEndsAt)}
                      </p>
                    ) : null}
                  </div>
                  <Button
                    type="button"
                    onClick={() => void handleSubscribe(plan)}
                    disabled={plan.subscribed || subscribingCode === plan.code}
                  >
                    {plan.subscribed
                      ? "가입 완료"
                      : subscribingCode === plan.code
                        ? "처리 중"
                        : "가입하기"}
                  </Button>
                </div>
              </article>
            ))}
          </div>
        </Card>

        <Card title="내 멤버십" description="현재 예매 접근 자격으로 계산되는 활성 멤버십입니다.">
          {memberships.length === 0 ? (
            <p className="text-sm text-ink-600">
              활성 멤버십이 없습니다. 일반 예매 오픈 시각 이후 예매할 수 있습니다.
            </p>
          ) : (
            <ul className="space-y-3">
              {memberships.map((membership) => (
                <li
                  key={`${membership.planCode}-${membership.endsAt}`}
                  className="rounded-xl border border-ink-200 px-3 py-3"
                >
                  <p className="text-sm font-semibold text-ink-900">{membership.planName}</p>
                  <p className="mt-1 text-xs text-ink-600">
                    혜택: {formatBenefits(membership.benefits)}
                  </p>
                  <p className="mt-1 text-xs text-ink-600">
                    기간: {formatDateTime(membership.startsAt)} ~ {formatDateTime(membership.endsAt)}
                  </p>
                </li>
              ))}
            </ul>
          )}
          <Link to="/" className="mt-4 inline-block text-sm font-semibold text-brand-700">
            경기 목록으로 돌아가기
          </Link>
          <br />
          <Link
            to="/memberships/season-pass"
            className="mt-2 inline-block text-sm font-semibold text-brand-700"
          >
            시즌권 포털 보기
          </Link>
        </Card>
      </section>
    </main>
  );
}
