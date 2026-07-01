import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  createAdminBookingAccessGrantApi,
  createAdminPricingPolicyApi,
  createAdminPromotionCodeApi,
  getAdminBookingAccessGrantsApi,
  getAdminPricingPoliciesApi,
  getAdminPromotionCodesApi,
  updateAdminPricingPolicyApi,
  updateAdminPromotionCodeApi,
} from "@/features/admin-pricing/api/admin-pricing-api";
import type {
  AdminBookingAccessGrant,
  AdminPricingPolicy,
  AdminPromotionCode,
  BookingAudienceType,
  BookingChannel,
  DiscountType,
  SeatGrade,
  TicketType,
} from "@/features/admin-pricing/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

const GRADES: SeatGrade[] = ["VIP", "R", "S", "A", "B"];
const BOOKING_CHANNELS: BookingChannel[] = [
  "ONLINE",
  "BOX_OFFICE",
  "SEASON_TICKET",
  "INVITATION",
  "ADMIN_HOLD",
  "GROUP_BOOKING",
  "RESALE",
];
const TICKET_TYPES: TicketType[] = ["ADULT", "YOUTH", "CHILD", "SENIOR", "DISABLED", "MERIT"];
const DISCOUNT_TYPES: DiscountType[] = ["NONE", "FIXED_AMOUNT", "PERCENT"];
const AUDIENCE_TYPES: BookingAudienceType[] = [
  "GENERAL",
  "PRESALE",
  "EARLY_PRESALE",
  "SEASON_TICKET_HOLDER",
  "RESERVED_SEAT_HOLDER",
  "INVITATION_GUEST",
  "GROUP_BOOKING_MANAGER",
];

interface PricingFormState {
  name: string;
  gameId: string;
  section: string;
  grade: "" | SeatGrade;
  bookingChannel: "" | BookingChannel;
  ticketType: TicketType;
  basePriceOverride: string;
  discountType: DiscountType;
  discountValue: string;
  active: boolean;
  priority: string;
}

interface AccessGrantFormState {
  userId: string;
  gameId: string;
  audienceType: BookingAudienceType;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

interface PromotionFormState {
  code: string;
  name: string;
  gameId: string;
  bookingChannel: "" | BookingChannel;
  ticketType: "" | TicketType;
  discountType: DiscountType;
  discountValue: string;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

const EMPTY_PRICING_FORM: PricingFormState = {
  name: "",
  gameId: "",
  section: "",
  grade: "",
  bookingChannel: "",
  ticketType: "ADULT",
  basePriceOverride: "",
  discountType: "NONE",
  discountValue: "0",
  active: true,
  priority: "0",
};

const EMPTY_GRANT_FORM: AccessGrantFormState = {
  userId: "",
  gameId: "",
  audienceType: "PRESALE",
  startsAt: "",
  endsAt: "",
  active: true,
};

const EMPTY_PROMOTION_FORM: PromotionFormState = {
  code: "",
  name: "",
  gameId: "",
  bookingChannel: "",
  ticketType: "",
  discountType: "FIXED_AMOUNT",
  discountValue: "0",
  startsAt: "",
  endsAt: "",
  active: true,
};

function toNullableInteger(value: string): number | null {
  if (!value.trim()) {
    return null;
  }
  const parsed = Number(value);
  if (!Number.isInteger(parsed)) {
    return null;
  }
  return parsed;
}

function toRequiredInteger(value: string, fallback: number): number {
  const parsed = Number(value);
  if (!Number.isInteger(parsed)) {
    return fallback;
  }
  return parsed;
}

function toNullableText(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

function toPayloadDateTime(value: string): string | null {
  if (!value) {
    return null;
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return null;
  }
  return parsed.toISOString();
}

function formatNumber(value: number | null): string {
  if (value === null) {
    return "-";
  }
  return value.toLocaleString();
}

function formatDateTime(value: string): string {
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return parsed.toLocaleString();
}

function toPricingForm(policy: AdminPricingPolicy): PricingFormState {
  return {
    name: policy.name,
    gameId: policy.gameId === null ? "" : String(policy.gameId),
    section: policy.section ?? "",
    grade: policy.grade ?? "",
    bookingChannel: policy.bookingChannel ?? "",
    ticketType: policy.ticketType,
    basePriceOverride: policy.basePriceOverride === null ? "" : String(policy.basePriceOverride),
    discountType: policy.discountType,
    discountValue: String(policy.discountValue),
    active: policy.active,
    priority: String(policy.priority),
  };
}

function toPromotionForm(promotion: AdminPromotionCode): PromotionFormState {
  return {
    code: promotion.code,
    name: promotion.name,
    gameId: promotion.gameId === null ? "" : String(promotion.gameId),
    bookingChannel: promotion.bookingChannel ?? "",
    ticketType: promotion.ticketType ?? "",
    discountType: promotion.discountType,
    discountValue: String(promotion.discountValue),
    startsAt: promotion.startsAt ? promotion.startsAt.slice(0, 16) : "",
    endsAt: promotion.endsAt ? promotion.endsAt.slice(0, 16) : "",
    active: promotion.active,
  };
}

export function AdminPricingPage() {
  const [policies, setPolicies] = useState<AdminPricingPolicy[]>([]);
  const [grants, setGrants] = useState<AdminBookingAccessGrant[]>([]);
  const [promotions, setPromotions] = useState<AdminPromotionCode[]>([]);
  const [selectedPolicyId, setSelectedPolicyId] = useState<number | null>(null);
  const [selectedPromotionId, setSelectedPromotionId] = useState<number | null>(null);
  const [pricingForm, setPricingForm] = useState<PricingFormState>(EMPTY_PRICING_FORM);
  const [grantForm, setGrantForm] = useState<AccessGrantFormState>(EMPTY_GRANT_FORM);
  const [promotionForm, setPromotionForm] = useState<PromotionFormState>(EMPTY_PROMOTION_FORM);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const selectedPolicy = useMemo(
    () => policies.find((policy) => policy.id === selectedPolicyId) ?? null,
    [policies, selectedPolicyId]
  );

  const selectedPromotion = useMemo(
    () => promotions.find((promotion) => promotion.id === selectedPromotionId) ?? null,
    [promotions, selectedPromotionId]
  );

  const sync = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);

    try {
      const [policyResponse, grantResponse, promotionResponse] = await Promise.all([
        getAdminPricingPoliciesApi(),
        getAdminBookingAccessGrantsApi(),
        getAdminPromotionCodesApi(),
      ]);
      setPolicies(policyResponse.policies);
      setGrants(grantResponse.grants);
      setPromotions(promotionResponse.promotions);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "가격/권종 정책 조회 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void sync();
  }, [sync]);

  useEffect(() => {
    if (selectedPolicy) {
      setPricingForm(toPricingForm(selectedPolicy));
    }
  }, [selectedPolicy]);

  useEffect(() => {
    if (selectedPromotion) {
      setPromotionForm(toPromotionForm(selectedPromotion));
    }
  }, [selectedPromotion]);

  const buildPricingPayload = useCallback(() => {
    const gameId = toNullableInteger(pricingForm.gameId);
    const basePriceOverride = toNullableInteger(pricingForm.basePriceOverride);
    const discountValue = toRequiredInteger(pricingForm.discountValue, 0);
    const priority = toRequiredInteger(pricingForm.priority, 0);

    if (!pricingForm.name.trim()) {
      throw new Error("정책 이름을 입력해 주세요.");
    }
    if (pricingForm.gameId.trim() && gameId === null) {
      throw new Error("gameId는 정수로 입력해 주세요.");
    }
    if (pricingForm.basePriceOverride.trim() && basePriceOverride === null) {
      throw new Error("기준 가격 덮어쓰기는 정수로 입력해 주세요.");
    }
    if (discountValue < 0 || (pricingForm.discountType === "PERCENT" && discountValue > 100)) {
      throw new Error("할인 값은 0 이상이며, 비율 할인은 100 이하로 입력해 주세요.");
    }

    return {
      name: pricingForm.name.trim(),
      gameId,
      section: toNullableText(pricingForm.section),
      grade: pricingForm.grade || null,
      bookingChannel: pricingForm.bookingChannel || null,
      ticketType: pricingForm.ticketType,
      basePriceOverride,
      discountType: pricingForm.discountType,
      discountValue,
      active: pricingForm.active,
      priority,
    };
  }, [pricingForm]);

  const handleSubmitPricing = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      let payload: ReturnType<typeof buildPricingPayload>;
      try {
        payload = buildPricingPayload();
      } catch (error) {
        setErrorMessage(error instanceof Error ? error.message : "가격 정책 입력값을 확인해 주세요.");
        return;
      }

      setSubmitting(true);
      setErrorMessage(null);
      setNotice(null);

      try {
        const saved =
          selectedPolicyId === null
            ? await createAdminPricingPolicyApi(payload)
            : await updateAdminPricingPolicyApi(selectedPolicyId, payload);
        setNotice(`가격 정책을 저장했습니다. (${saved.name})`);
        setSelectedPolicyId(saved.id);
        await sync();
      } catch (error) {
        setErrorMessage(getApiErrorMessage(error, "가격 정책 저장 중 오류가 발생했습니다."));
      } finally {
        setSubmitting(false);
      }
    },
    [buildPricingPayload, selectedPolicyId, sync]
  );

  const handleSubmitGrant = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const userId = toNullableInteger(grantForm.userId);
      const gameId = toNullableInteger(grantForm.gameId);
      const startsAt = toPayloadDateTime(grantForm.startsAt);
      const endsAt = toPayloadDateTime(grantForm.endsAt);

      if (userId === null || userId <= 0) {
        setErrorMessage("userId는 1 이상의 정수로 입력해 주세요.");
        return;
      }
      if (grantForm.gameId.trim() && gameId === null) {
        setErrorMessage("gameId는 정수로 입력해 주세요.");
        return;
      }
      if (!startsAt || !endsAt) {
        setErrorMessage("자격 시작/종료 시각을 입력해 주세요.");
        return;
      }

      setSubmitting(true);
      setErrorMessage(null);
      setNotice(null);

      try {
        const created = await createAdminBookingAccessGrantApi({
          userId,
          gameId,
          audienceType: grantForm.audienceType,
          startsAt,
          endsAt,
          active: grantForm.active,
        });
        setNotice(`우선예매 자격을 생성했습니다. (grantId=${created.id})`);
        setGrantForm(EMPTY_GRANT_FORM);
        await sync();
      } catch (error) {
        setErrorMessage(getApiErrorMessage(error, "우선예매 자격 저장 중 오류가 발생했습니다."));
      } finally {
        setSubmitting(false);
      }
    },
    [grantForm, sync]
  );

  const buildPromotionPayload = useCallback(() => {
    const gameId = toNullableInteger(promotionForm.gameId);
    const discountValue = toRequiredInteger(promotionForm.discountValue, 0);

    if (!promotionForm.code.trim()) {
      throw new Error("프로모션 코드를 입력해 주세요.");
    }
    if (!promotionForm.name.trim()) {
      throw new Error("프로모션 이름을 입력해 주세요.");
    }
    if (promotionForm.gameId.trim() && gameId === null) {
      throw new Error("gameId는 정수로 입력해 주세요.");
    }
    if (discountValue < 0 || (promotionForm.discountType === "PERCENT" && discountValue > 100)) {
      throw new Error("할인 값은 0 이상이며, 비율 할인은 100 이하로 입력해 주세요.");
    }

    return {
      code: promotionForm.code.trim().toUpperCase(),
      name: promotionForm.name.trim(),
      gameId,
      bookingChannel: promotionForm.bookingChannel || null,
      ticketType: promotionForm.ticketType || null,
      discountType: promotionForm.discountType,
      discountValue,
      startsAt: toPayloadDateTime(promotionForm.startsAt),
      endsAt: toPayloadDateTime(promotionForm.endsAt),
      active: promotionForm.active,
    };
  }, [promotionForm]);

  const handleSubmitPromotion = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      let payload: ReturnType<typeof buildPromotionPayload>;
      try {
        payload = buildPromotionPayload();
      } catch (error) {
        setErrorMessage(error instanceof Error ? error.message : "프로모션 입력값을 확인해 주세요.");
        return;
      }

      setSubmitting(true);
      setErrorMessage(null);
      setNotice(null);

      try {
        const saved =
          selectedPromotionId === null
            ? await createAdminPromotionCodeApi(payload)
            : await updateAdminPromotionCodeApi(selectedPromotionId, payload);
        setNotice(`프로모션 코드를 저장했습니다. (${saved.code})`);
        setSelectedPromotionId(saved.id);
        await sync();
      } catch (error) {
        setErrorMessage(getApiErrorMessage(error, "프로모션 코드 저장 중 오류가 발생했습니다."));
      } finally {
        setSubmitting(false);
      }
    },
    [buildPromotionPayload, selectedPromotionId, sync]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          pricing
        </p>
        <h1 className="section-title mt-3">가격/권종/우선예매 정책 관리</h1>
        <p className="section-desc">
          경기별, 구역별, 등급별 가격 정책과 선예매/시즌권 대상자 자격을 관리합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/admin/policies">
          <Button type="button" variant="ghost">
            예매 정책 관리
          </Button>
        </Link>
        <Link to="/admin/games">
          <Button type="button" variant="ghost">
            경기/좌석 운영 관리
          </Button>
        </Link>
      </div>

      {errorMessage ? <p className="mb-4 text-sm text-red-600">{errorMessage}</p> : null}
      {notice ? <p className="mb-4 text-sm text-blue-700">{notice}</p> : null}

      <section className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_minmax(420px,0.8fr)]">
        <div className="grid gap-4">
          <Card
            title="가격 정책 목록"
            description="우선순위가 높은 정책이 더 먼저 적용됩니다. gameId/구역/등급/채널을 비우면 넓은 범위에 적용됩니다."
          >
            <div className="mb-3 flex justify-end">
              <Button type="button" variant="ghost" disabled={loading} onClick={() => void sync()}>
                새로고침
              </Button>
            </div>
            {policies.length === 0 ? (
              <p className="text-sm text-ink-600">
                {loading ? "가격 정책 조회 중..." : "등록된 가격 정책이 없습니다."}
              </p>
            ) : (
              <div className="max-h-[420px] overflow-auto">
                <table className="w-full border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-line-200 text-ink-700">
                      <th className="px-2 py-2 font-medium">정책</th>
                      <th className="px-2 py-2 font-medium">범위</th>
                      <th className="px-2 py-2 font-medium">권종</th>
                      <th className="px-2 py-2 font-medium">가격/할인</th>
                      <th className="px-2 py-2 font-medium">상태</th>
                    </tr>
                  </thead>
                  <tbody>
                    {policies.map((policy) => (
                      <tr
                        key={policy.id}
                        className={`cursor-pointer border-b border-line-100 hover:bg-slate-50 ${
                          selectedPolicyId === policy.id ? "bg-brand-50" : ""
                        }`}
                        onClick={() => setSelectedPolicyId(policy.id)}
                      >
                        <td className="px-2 py-2">
                          <p className="font-semibold text-ink-900">{policy.name}</p>
                          <p className="text-xs text-ink-500">priority {policy.priority}</p>
                        </td>
                        <td className="px-2 py-2 text-xs">
                          game {policy.gameId ?? "전체"} / {policy.section ?? "전체 구역"} /{" "}
                          {policy.grade ?? "전체 등급"} / {policy.bookingChannel ?? "전체 채널"}
                        </td>
                        <td className="px-2 py-2">{policy.ticketType}</td>
                        <td className="px-2 py-2 text-xs">
                          기준가 {formatNumber(policy.basePriceOverride)}
                          <br />
                          {policy.discountType} {policy.discountValue}
                        </td>
                        <td className="px-2 py-2">{policy.active ? "활성" : "비활성"}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>

          <Card title="우선예매 자격 목록" description="사용자별 선예매/시즌권/예약석 자격을 확인합니다.">
            {grants.length === 0 ? (
              <p className="text-sm text-ink-600">
                {loading ? "자격 조회 중..." : "등록된 우선예매 자격이 없습니다."}
              </p>
            ) : (
              <div className="max-h-72 overflow-auto">
                <table className="w-full border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-line-200 text-ink-700">
                      <th className="px-2 py-2 font-medium">userId</th>
                      <th className="px-2 py-2 font-medium">gameId</th>
                      <th className="px-2 py-2 font-medium">대상</th>
                      <th className="px-2 py-2 font-medium">기간</th>
                      <th className="px-2 py-2 font-medium">상태</th>
                    </tr>
                  </thead>
                  <tbody>
                    {grants.map((grant) => (
                      <tr key={grant.id} className="border-b border-line-100">
                        <td className="px-2 py-2">{grant.userId}</td>
                        <td className="px-2 py-2">{grant.gameId ?? "전체"}</td>
                        <td className="px-2 py-2">{grant.audienceType}</td>
                        <td className="px-2 py-2 text-xs">
                          {formatDateTime(grant.startsAt)}
                          <br />~ {formatDateTime(grant.endsAt)}
                        </td>
                        <td className="px-2 py-2">{grant.active ? "활성" : "비활성"}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>

          <Card
            title="프로모션/쿠폰 코드 목록"
            description="권종, 경기, 채널 범위에 맞춰 Hold 시점에 검증되는 코드입니다."
          >
            {promotions.length === 0 ? (
              <p className="text-sm text-ink-600">
                {loading ? "프로모션 조회 중..." : "등록된 프로모션 코드가 없습니다."}
              </p>
            ) : (
              <div className="max-h-72 overflow-auto">
                <table className="w-full border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-line-200 text-ink-700">
                      <th className="px-2 py-2 font-medium">코드</th>
                      <th className="px-2 py-2 font-medium">범위</th>
                      <th className="px-2 py-2 font-medium">할인</th>
                      <th className="px-2 py-2 font-medium">기간</th>
                      <th className="px-2 py-2 font-medium">상태</th>
                    </tr>
                  </thead>
                  <tbody>
                    {promotions.map((promotion) => (
                      <tr
                        key={promotion.id}
                        className={`cursor-pointer border-b border-line-100 hover:bg-slate-50 ${
                          selectedPromotionId === promotion.id ? "bg-amber-50" : ""
                        }`}
                        onClick={() => setSelectedPromotionId(promotion.id)}
                      >
                        <td className="px-2 py-2">
                          <p className="font-semibold text-ink-900">{promotion.code}</p>
                          <p className="text-xs text-ink-500">{promotion.name}</p>
                        </td>
                        <td className="px-2 py-2 text-xs">
                          game {promotion.gameId ?? "전체"} / {promotion.bookingChannel ?? "전체 채널"} /{" "}
                          {promotion.ticketType ?? "전체 권종"}
                        </td>
                        <td className="px-2 py-2 text-xs">
                          {promotion.discountType} {promotion.discountValue}
                        </td>
                        <td className="px-2 py-2 text-xs">
                          {promotion.startsAt ? formatDateTime(promotion.startsAt) : "즉시"}
                          <br />~ {promotion.endsAt ? formatDateTime(promotion.endsAt) : "제한 없음"}
                        </td>
                        <td className="px-2 py-2">{promotion.active ? "활성" : "비활성"}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </div>

        <div className="grid gap-4">
          <Card
            title={selectedPolicyId === null ? "가격 정책 생성" : "선택 가격 정책 수정"}
            description="비워둔 범위 값은 전체 대상으로 적용됩니다."
          >
            <form className="space-y-3" onSubmit={handleSubmitPricing}>
              <FormField label="정책 이름" htmlFor="pricingName">
                <Input
                  id="pricingName"
                  value={pricingForm.name}
                  onChange={(event) =>
                    setPricingForm((prev) => ({ ...prev, name: event.target.value }))
                  }
                  placeholder="예: 주말 R석 10% 할인"
                />
              </FormField>

              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="gameId" htmlFor="pricingGameId">
                  <Input
                    id="pricingGameId"
                    value={pricingForm.gameId}
                    onChange={(event) =>
                      setPricingForm((prev) => ({ ...prev, gameId: event.target.value }))
                    }
                    placeholder="비우면 전체"
                  />
                </FormField>
                <FormField label="구역" htmlFor="pricingSection">
                  <Input
                    id="pricingSection"
                    value={pricingForm.section}
                    onChange={(event) =>
                      setPricingForm((prev) => ({ ...prev, section: event.target.value }))
                    }
                    placeholder="비우면 전체"
                  />
                </FormField>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="좌석 등급" htmlFor="pricingGrade">
                  <select
                    id="pricingGrade"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={pricingForm.grade}
                    onChange={(event) =>
                      setPricingForm((prev) => ({
                        ...prev,
                        grade: event.target.value as "" | SeatGrade,
                      }))
                    }
                  >
                    <option value="">전체 등급</option>
                    {GRADES.map((grade) => (
                      <option key={grade} value={grade}>
                        {grade}
                      </option>
                    ))}
                  </select>
                </FormField>

                <FormField label="예매 채널" htmlFor="pricingChannel">
                  <select
                    id="pricingChannel"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={pricingForm.bookingChannel}
                    onChange={(event) =>
                      setPricingForm((prev) => ({
                        ...prev,
                        bookingChannel: event.target.value as "" | BookingChannel,
                      }))
                    }
                  >
                    <option value="">전체 채널</option>
                    {BOOKING_CHANNELS.map((channel) => (
                      <option key={channel} value={channel}>
                        {channel}
                      </option>
                    ))}
                  </select>
                </FormField>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="권종" htmlFor="pricingTicketType">
                  <select
                    id="pricingTicketType"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={pricingForm.ticketType}
                    onChange={(event) =>
                      setPricingForm((prev) => ({
                        ...prev,
                        ticketType: event.target.value as TicketType,
                      }))
                    }
                  >
                    {TICKET_TYPES.map((ticketType) => (
                      <option key={ticketType} value={ticketType}>
                        {ticketType}
                      </option>
                    ))}
                  </select>
                </FormField>

                <FormField label="기준 가격 덮어쓰기" htmlFor="pricingBasePrice">
                  <Input
                    id="pricingBasePrice"
                    type="number"
                    min={0}
                    value={pricingForm.basePriceOverride}
                    onChange={(event) =>
                      setPricingForm((prev) => ({
                        ...prev,
                        basePriceOverride: event.target.value,
                      }))
                    }
                    placeholder="비우면 좌석 가격"
                  />
                </FormField>
              </div>

              <div className="grid gap-3 sm:grid-cols-3">
                <FormField label="할인 타입" htmlFor="pricingDiscountType">
                  <select
                    id="pricingDiscountType"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={pricingForm.discountType}
                    onChange={(event) =>
                      setPricingForm((prev) => ({
                        ...prev,
                        discountType: event.target.value as DiscountType,
                      }))
                    }
                  >
                    {DISCOUNT_TYPES.map((discountType) => (
                      <option key={discountType} value={discountType}>
                        {discountType}
                      </option>
                    ))}
                  </select>
                </FormField>
                <FormField label="할인 값" htmlFor="pricingDiscountValue">
                  <Input
                    id="pricingDiscountValue"
                    type="number"
                    min={0}
                    value={pricingForm.discountValue}
                    onChange={(event) =>
                      setPricingForm((prev) => ({ ...prev, discountValue: event.target.value }))
                    }
                  />
                </FormField>
                <FormField label="우선순위" htmlFor="pricingPriority">
                  <Input
                    id="pricingPriority"
                    type="number"
                    value={pricingForm.priority}
                    onChange={(event) =>
                      setPricingForm((prev) => ({ ...prev, priority: event.target.value }))
                    }
                  />
                </FormField>
              </div>

              <label className="flex items-center gap-2 text-sm font-medium text-ink-700">
                <input
                  type="checkbox"
                  checked={pricingForm.active}
                  onChange={(event) =>
                    setPricingForm((prev) => ({ ...prev, active: event.target.checked }))
                  }
                />
                활성 정책
              </label>

              <div className="flex flex-wrap gap-2">
                <Button type="submit" disabled={submitting}>
                  {selectedPolicyId === null ? "가격 정책 생성" : "선택 정책 수정"}
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  onClick={() => {
                    setSelectedPolicyId(null);
                    setPricingForm(EMPTY_PRICING_FORM);
                  }}
                >
                  새 정책 작성
                </Button>
              </div>
            </form>
          </Card>

          <Card title="우선예매 자격 생성" description="선예매/시즌권/예약석 대상자를 등록합니다.">
            <form className="space-y-3" onSubmit={handleSubmitGrant}>
              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="userId" htmlFor="grantUserId">
                  <Input
                    id="grantUserId"
                    value={grantForm.userId}
                    onChange={(event) =>
                      setGrantForm((prev) => ({ ...prev, userId: event.target.value }))
                    }
                    placeholder="예: 10"
                  />
                </FormField>
                <FormField label="gameId" htmlFor="grantGameId">
                  <Input
                    id="grantGameId"
                    value={grantForm.gameId}
                    onChange={(event) =>
                      setGrantForm((prev) => ({ ...prev, gameId: event.target.value }))
                    }
                    placeholder="비우면 전체 경기"
                  />
                </FormField>
              </div>

              <FormField label="대상 유형" htmlFor="grantAudienceType">
                <select
                  id="grantAudienceType"
                  className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={grantForm.audienceType}
                  onChange={(event) =>
                    setGrantForm((prev) => ({
                      ...prev,
                      audienceType: event.target.value as BookingAudienceType,
                    }))
                  }
                >
                  {AUDIENCE_TYPES.map((audienceType) => (
                    <option key={audienceType} value={audienceType}>
                      {audienceType}
                    </option>
                  ))}
                </select>
              </FormField>

              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="시작 시각" htmlFor="grantStartsAt">
                  <Input
                    id="grantStartsAt"
                    type="datetime-local"
                    value={grantForm.startsAt}
                    onChange={(event) =>
                      setGrantForm((prev) => ({ ...prev, startsAt: event.target.value }))
                    }
                  />
                </FormField>
                <FormField label="종료 시각" htmlFor="grantEndsAt">
                  <Input
                    id="grantEndsAt"
                    type="datetime-local"
                    value={grantForm.endsAt}
                    onChange={(event) =>
                      setGrantForm((prev) => ({ ...prev, endsAt: event.target.value }))
                    }
                  />
                </FormField>
              </div>

              <label className="flex items-center gap-2 text-sm font-medium text-ink-700">
                <input
                  type="checkbox"
                  checked={grantForm.active}
                  onChange={(event) =>
                    setGrantForm((prev) => ({ ...prev, active: event.target.checked }))
                  }
                />
                활성 자격
              </label>

              <Button type="submit" disabled={submitting}>
                우선예매 자격 생성
              </Button>
            </form>
          </Card>

          <Card
            title={selectedPromotionId === null ? "프로모션 코드 생성" : "선택 프로모션 코드 수정"}
            description="쿠폰은 Hold 확정 시점에 활성/범위/중복 사용 여부를 검증합니다."
          >
            <form className="space-y-3" onSubmit={handleSubmitPromotion}>
              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="코드" htmlFor="promotionCode">
                  <Input
                    id="promotionCode"
                    value={promotionForm.code}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({ ...prev, code: event.target.value }))
                    }
                    placeholder="예: OPENING10"
                  />
                </FormField>
                <FormField label="이름" htmlFor="promotionName">
                  <Input
                    id="promotionName"
                    value={promotionForm.name}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({ ...prev, name: event.target.value }))
                    }
                    placeholder="예: 개막전 10% 쿠폰"
                  />
                </FormField>
              </div>

              <div className="grid gap-3 sm:grid-cols-3">
                <FormField label="gameId" htmlFor="promotionGameId">
                  <Input
                    id="promotionGameId"
                    value={promotionForm.gameId}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({ ...prev, gameId: event.target.value }))
                    }
                    placeholder="비우면 전체"
                  />
                </FormField>
                <FormField label="채널" htmlFor="promotionChannel">
                  <select
                    id="promotionChannel"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={promotionForm.bookingChannel}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({
                        ...prev,
                        bookingChannel: event.target.value as "" | BookingChannel,
                      }))
                    }
                  >
                    <option value="">전체 채널</option>
                    {BOOKING_CHANNELS.map((channel) => (
                      <option key={channel} value={channel}>
                        {channel}
                      </option>
                    ))}
                  </select>
                </FormField>
                <FormField label="권종" htmlFor="promotionTicketType">
                  <select
                    id="promotionTicketType"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={promotionForm.ticketType}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({
                        ...prev,
                        ticketType: event.target.value as "" | TicketType,
                      }))
                    }
                  >
                    <option value="">전체 권종</option>
                    {TICKET_TYPES.map((type) => (
                      <option key={type} value={type}>
                        {type}
                      </option>
                    ))}
                  </select>
                </FormField>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="할인 타입" htmlFor="promotionDiscountType">
                  <select
                    id="promotionDiscountType"
                    className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                    value={promotionForm.discountType}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({
                        ...prev,
                        discountType: event.target.value as DiscountType,
                      }))
                    }
                  >
                    {DISCOUNT_TYPES.map((discountType) => (
                      <option key={discountType} value={discountType}>
                        {discountType}
                      </option>
                    ))}
                  </select>
                </FormField>
                <FormField label="할인 값" htmlFor="promotionDiscountValue">
                  <Input
                    id="promotionDiscountValue"
                    type="number"
                    min={0}
                    value={promotionForm.discountValue}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({
                        ...prev,
                        discountValue: event.target.value,
                      }))
                    }
                  />
                </FormField>
              </div>

              <div className="grid gap-3 sm:grid-cols-2">
                <FormField label="시작 시각" htmlFor="promotionStartsAt">
                  <Input
                    id="promotionStartsAt"
                    type="datetime-local"
                    value={promotionForm.startsAt}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({ ...prev, startsAt: event.target.value }))
                    }
                  />
                </FormField>
                <FormField label="종료 시각" htmlFor="promotionEndsAt">
                  <Input
                    id="promotionEndsAt"
                    type="datetime-local"
                    value={promotionForm.endsAt}
                    onChange={(event) =>
                      setPromotionForm((prev) => ({ ...prev, endsAt: event.target.value }))
                    }
                  />
                </FormField>
              </div>

              <label className="flex items-center gap-2 text-sm font-medium text-ink-700">
                <input
                  type="checkbox"
                  checked={promotionForm.active}
                  onChange={(event) =>
                    setPromotionForm((prev) => ({ ...prev, active: event.target.checked }))
                  }
                />
                활성 코드
              </label>

              <div className="flex flex-wrap gap-2">
                <Button type="submit" disabled={submitting}>
                  {selectedPromotionId === null ? "프로모션 생성" : "선택 프로모션 수정"}
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  onClick={() => {
                    setSelectedPromotionId(null);
                    setPromotionForm(EMPTY_PROMOTION_FORM);
                  }}
                >
                  새 프로모션 작성
                </Button>
              </div>
            </form>
          </Card>
        </div>
      </section>
    </main>
  );
}
