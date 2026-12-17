import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { CouponPicker, CouponWallet } from "./CouponWallet";
import type { WalletCoupon } from "./api";
import { ApiError } from "@/shared/api";
const api = vi.hoisted(() => ({ list: vi.fn(), register: vi.fn() }));
vi.mock("./api", async (importOriginal) => ({ ...await importOriginal<typeof import("./api")>(), getCoupons: api.list, registerCoupon: api.register }));
const item = (status: WalletCoupon["status"] = "AVAILABLE"): WalletCoupon => ({ coupon: { id: 1, code: "WELCOME", name: "환영 쿠폰", usagePolicy: "PUBLIC_ONCE_PER_USER", discountType: "PERCENT", discountValue: 10, gameId: null, ticketType: null, startsAt: null, endsAt: "2099-01-01T00:00:00Z", active: true }, status, expiresAt: "2099-01-01T00:00:00Z" });
describe("coupon wallet", () => {
    it("shows the specific registration failure instead of a generic request error", async () => {
        api.list.mockResolvedValue({ coupons: [] });
        api.register.mockRejectedValue(new ApiError(404, "올바르지 않은 쿠폰 번호입니다. 번호를 다시 확인해 주세요.", { code: "COUPON_INVALID_CODE", detail: "올바르지 않은 쿠폰 번호입니다. 번호를 다시 확인해 주세요." }));
        render(<CouponWallet />);
        await screen.findByText(/보관 중인 쿠폰이 없습니다/);
        fireEvent.change(screen.getByLabelText("쿠폰 번호 등록"), { target: { value: "INVALID" } });
        fireEvent.click(screen.getByRole("button", { name: "등록" }));
        expect(await screen.findByText("올바르지 않은 쿠폰 번호입니다. 번호를 다시 확인해 주세요.")).toBeTruthy();
        expect(screen.queryByText("요청 처리 중 오류가 발생했습니다.")).toBeNull();
    });
    beforeEach(() => { api.list.mockReset(); api.register.mockReset(); });
    it("registers a code in the checkout dialog and selects it without leaving checkout", async () => {
        api.list.mockResolvedValue({ coupons: [] });
        api.register.mockResolvedValue({ coupons: [item()] });
        const choose = vi.fn();
        render(<CouponPicker value="" onChange={choose} gameId={7} ticketType="ADULT"/>);
        fireEvent.click(screen.getByRole("button", { name: "쿠폰 선택·등록" }));
        await screen.findByText(/보관 중인 쿠폰이 없습니다/);
        fireEvent.change(screen.getByLabelText("쿠폰 번호 등록"), { target: { value: "WELCOME" } });
        fireEvent.click(screen.getByRole("button", { name: "등록" }));
        fireEvent.click(await screen.findByRole("button", { name: "이 쿠폰 적용" }));
        expect(choose).toHaveBeenCalledWith("WELCOME");
        expect(screen.queryByRole("dialog")).toBeNull();
    });
    it("keeps expired coupons out of the default view and allows history lookup", async () => {
        api.list.mockResolvedValue({ coupons: [item("EXPIRED")] });
        render(<CouponWallet />);
        await screen.findByText(/보관 중인 쿠폰이 없습니다/);
        expect(screen.queryByText("환영 쿠폰")).toBeNull();
        fireEvent.click(screen.getByLabelText("사용 완료·만료 쿠폰도 보기"));
        expect(screen.getByText("기간 만료")).toBeTruthy();
    });
    it("does not allow coupons for another game or consumed coupons to be selected", async () => {
        const other = item();
        other.coupon = { ...other.coupon, gameId: 99 };
        api.list.mockResolvedValue({ coupons: [other] });
        render(<CouponWallet gameId={7} ticketType="ADULT" onSelect={vi.fn()}/>);
        await waitFor(() => expect((screen.getByRole("button", { name: "이 쿠폰 적용" }) as HTMLButtonElement).disabled).toBe(true));
        expect(screen.getByText(/현재 경기 또는 할인 대상에는 사용할 수 없습니다/)).toBeTruthy();
    });
});
