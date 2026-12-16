import { request } from "@/shared/api";
export type CouponPolicy = "PUBLIC_REPEATABLE" | "PUBLIC_ONCE_PER_USER" | "UNIQUE_ONCE";
export interface Coupon {
    id: number;
    code: string;
    name: string;
    usagePolicy: CouponPolicy;
    discountType: "PERCENT" | "FIXED_AMOUNT";
    discountValue: number;
    gameId: number | null;
    ticketType: string | null;
    startsAt: string | null;
    endsAt: string;
    active: boolean;
}
export interface WalletCoupon {
    coupon: Coupon;
    status: "AVAILABLE" | "RESERVED" | "USED" | "EXPIRED" | "INACTIVE" | "UPCOMING";
    expiresAt: string;
}
export interface DiscountPolicy {
    ticketType: string;
    percent: number;
    requiresProof: boolean;
}
export interface CouponQuote {
    items: {
        reservationId: number;
        baseAmount: number;
        discountAmount: number;
        couponDiscount: number;
        amount: number;
    }[];
    totalAmount: number;
    discountAmount: number;
    requiresProof: boolean;
}
export const getCoupons = () => request<{
    coupons: WalletCoupon[];
}>("/api/v1/coupons", { auth: true });
export const registerCoupon = (code: string) => request<{
    coupons: WalletCoupon[];
}>("/api/v1/coupons/register", { method: "POST", auth: true, body: { code } });
export const getDiscountPolicies = () => request<{
    policies: DiscountPolicy[];
}>("/api/v1/coupons/discount-policies", { auth: true });
export const quoteCoupon = (body: {
    reservationIds: number[];
    ticketType: string;
    code: string | null;
    deliveryMethod: string;
}) => request<CouponQuote>("/api/v1/coupons/quote", { method: "POST", auth: true, body });
export const listCampaigns = () => request<{
    coupons: Coupon[];
}>("/api/v1/admin/coupons", { auth: true });
export const saveCampaign = (body: Omit<Coupon, "id">, id?: number) => request<Coupon>(`/api/v1/admin/coupons${id ? `/${id}` : ""}`, { method: id ? "PUT" : "POST", auth: true, body });
export const saveDiscountPolicy = (body: DiscountPolicy) => request<{
    policies: DiscountPolicy[];
}>("/api/v1/admin/coupons/discount-policies", { method: "PUT", auth: true, body });
export const couponPolicyLabel: Record<CouponPolicy, string> = { PUBLIC_REPEATABLE: "공용 · 반복 사용", PUBLIC_ONCE_PER_USER: "공용 · 인당 1회", UNIQUE_ONCE: "고유 코드 · 전체 1회" };
export const couponStatusLabel: Record<WalletCoupon["status"], string> = { AVAILABLE: "사용 가능", RESERVED: "예매에 사용 중", USED: "사용 완료", EXPIRED: "기간 만료", INACTIVE: "사용 중지", UPCOMING: "사용 전" };
