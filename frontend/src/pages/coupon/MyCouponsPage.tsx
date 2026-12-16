import { CouponWallet } from "@/features/coupon/CouponWallet";
import { Card } from "@/shared/ui";
export function MyCouponsPage() { return <main className="app-shell"><header className="mb-8 space-y-3"><h1 className="section-title">내 쿠폰</h1><p className="section-desc">받은 쿠폰을 등록하고 예매할 때 선택하세요.</p></header><Card title="쿠폰함"><CouponWallet /></Card></main>; }
