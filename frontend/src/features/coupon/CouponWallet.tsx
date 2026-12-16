import { useEffect, useRef, useState } from "react";
import { couponPolicyLabel, couponStatusLabel, getCoupons, registerCoupon, type WalletCoupon } from "./api";
import { getApiErrorMessage } from "@/shared/api";
import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { Button, Input } from "@/shared/ui";
export function CouponWallet({ onSelect, gameId, ticketType }: {
    onSelect?: (code: string) => void;
    gameId?: number;
    ticketType?: string;
}) {
    const [items, setItems] = useState<WalletCoupon[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState<string | null>(null);
    const [notice, setNotice] = useState<string | null>(null);
    const [code, setCode] = useState("");
    const [busy, setBusy] = useState(false);
    const [revision, setRevision] = useState(0);
    const [showHistory, setShowHistory] = useState(false);
    const submitting = useRef(false);
    useEffect(() => {
        let active = true;
        void getCoupons().then(response => { if (active) {
            setItems(response.coupons);
            setError(null);
        } })
            .catch(exception => { if (active)
            setError(getApiErrorMessage(exception, "쿠폰함을 불러오지 못했습니다.")); })
            .finally(() => { if (active)
            setLoading(false); });
        return () => { active = false; };
    }, [revision]);
    const register = async (event: React.FormEvent) => {
        event.preventDefault();
        if (submitting.current || !code.trim())
            return;
        submitting.current = true;
        setBusy(true);
        setError(null);
        setNotice(null);
        try {
            const response = await registerCoupon(code.trim());
            setItems(response.coupons);
            setCode("");
            setNotice("쿠폰을 등록했습니다. 등록만으로 사용 처리되지는 않습니다.");
        }
        catch (exception) {
            setError(getApiErrorMessage(exception, "쿠폰을 등록하지 못했습니다."));
        }
        finally {
            submitting.current = false;
            setBusy(false);
        }
    };
    const current = items.filter(item => showHistory || ["AVAILABLE", "UPCOMING", "RESERVED"].includes(item.status));
    return <div className="space-y-6">
    <form onSubmit={event => void register(event)} className="space-y-3"><label className="block text-sm font-bold" htmlFor="wallet-coupon-code">쿠폰 번호 등록</label><div className="flex flex-col gap-3 sm:flex-row"><Input id="wallet-coupon-code" className="min-w-0 flex-1" value={code} maxLength={60} onChange={event => setCode(event.target.value)} placeholder="받은 쿠폰 번호를 입력하세요"/><Button type="submit" disabled={busy || !code.trim()}>{busy ? "등록 중..." : "등록"}</Button></div></form>
    {error ? <div role="alert" className="space-y-3 text-sm text-red-700"><p>{error}</p><Button variant="ghost" onClick={() => { setLoading(true); setRevision(v => v + 1); }}>쿠폰함 다시 확인</Button></div> : null}
    {notice ? <p role="status" className="text-sm text-emerald-800">{notice}</p> : null}
    <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={showHistory} onChange={event => setShowHistory(event.target.checked)}/>사용 완료·만료 쿠폰도 보기</label>
    {loading ? <p className="text-sm text-ink-600">쿠폰함을 불러오는 중입니다...</p> : null}
    {!loading && !error && current.length === 0 ? <p className="rounded-xl bg-surface-50 p-5 text-sm text-ink-600">보관 중인 쿠폰이 없습니다. 받은 쿠폰 번호를 등록해 주세요.</p> : null}
    <ul className="space-y-3">{current.map(item => {
            const matches = (item.coupon.gameId === null || gameId === undefined || item.coupon.gameId === gameId) && (item.coupon.ticketType === null || ticketType === undefined || item.coupon.ticketType === ticketType);
            return <li key={item.coupon.id} className="rounded-xl border border-line-200 p-5"><div className="flex flex-wrap items-start justify-between gap-3"><div><h3 className="font-bold">{item.coupon.name}</h3><p className="mt-2 text-2xl font-black">{item.coupon.discountValue.toLocaleString()}{item.coupon.discountType === "PERCENT" ? "%" : "원"} 할인</p></div><span className="text-xs font-semibold text-ink-600">{couponStatusLabel[item.status]}</span></div><p className="mt-3 text-xs leading-6 text-ink-600">{couponPolicyLabel[item.coupon.usagePolicy]} · 주문 전체 적용 · 다른 쿠폰과 중복 불가<br />{formatKoreaDateTime(item.expiresAt)}까지{item.coupon.gameId ? ` · 경기 #${item.coupon.gameId} 전용` : " · 전체 경기"}</p>{!matches ? <p className="mt-3 text-sm text-amber-800">현재 경기 또는 할인 대상에는 사용할 수 없습니다.</p> : null}{onSelect ? <Button className="mt-4" disabled={item.status !== "AVAILABLE" || !matches || busy} onClick={() => onSelect(item.coupon.code)}>이 쿠폰 적용</Button> : <p className="mt-3 break-all text-xs text-ink-500">{item.coupon.code}</p>}</li>;
        })}</ul>
    <p className="border-t border-line-200 pt-4 text-xs leading-6 text-ink-600">결제 실패·선점 만료 또는 예매 전체 취소 시 다시 사용할 수 있습니다. 원래 유효기간은 연장되지 않으며, 만료된 쿠폰은 사용 목록에서 제외됩니다.</p>
  </div>;
}
export function CouponPicker({ value, onChange, gameId, ticketType }: {
    value: string;
    onChange: (value: string) => void;
    gameId: number;
    ticketType: string;
}) {
    const [open, setOpen] = useState(false);
    const dialog = useRef<HTMLDialogElement>(null);
    useEffect(() => { if (open) {
        if (typeof dialog.current?.showModal === "function")
            dialog.current.showModal();
        else
            dialog.current?.setAttribute("open", "");
    } }, [open]);
    return <div className="space-y-3"><p className="text-sm font-bold">쿠폰</p><div className="flex flex-wrap items-center gap-3"><Button variant="ghost" onClick={() => setOpen(true)}>{value ? "쿠폰 변경" : "쿠폰 선택·등록"}</Button>{value ? <><span className="break-all text-sm">{value}</span><Button variant="quiet" onClick={() => onChange("")}>적용 해제</Button></> : <span className="text-sm text-ink-600">선택한 쿠폰 없음</span>}</div>{open ? <dialog ref={dialog} aria-labelledby="coupon-picker-title" onCancel={() => setOpen(false)} className="fixed inset-0 m-auto max-h-[85dvh] w-[calc(100%_-_2rem)] max-w-xl overflow-y-auto rounded-2xl border border-line-200 bg-white p-6 shadow-xl backdrop:bg-black/40"><div className="mb-6 flex items-center justify-between gap-4"><h2 id="coupon-picker-title" className="text-xl font-black">쿠폰 선택</h2><Button variant="quiet" onClick={() => setOpen(false)}>닫기</Button></div><CouponWallet gameId={gameId} ticketType={ticketType} onSelect={code => { onChange(code); setOpen(false); }}/></dialog> : null}</div>;
}
