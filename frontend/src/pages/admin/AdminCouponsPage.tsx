import { useEffect, useState } from "react";
import { couponPolicyLabel, getDiscountPolicies, listCampaigns, saveCampaign, saveDiscountPolicy, type Coupon, type CouponPolicy, type DiscountPolicy } from "@/features/coupon/api";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, Input } from "@/shared/ui";
import { TICKET_TYPE_OPTIONS } from "@/pages/seat/seat-checkout-options";
import { formatKoreaDateTime } from "@/shared/lib/korea-date";
export function AdminCouponsPage() {
    const [coupons, setCoupons] = useState<Coupon[]>([]);
    const [policies, setPolicies] = useState<DiscountPolicy[]>([]);
    const [error, setError] = useState<string | null>(null);
    const [notice, setNotice] = useState<string | null>(null);
    const [busy, setBusy] = useState(false);
    const [revision, setRevision] = useState(0);
    const [code, setCode] = useState("");
    const [name, setName] = useState("");
    const [policy, setPolicy] = useState<CouponPolicy>("PUBLIC_ONCE_PER_USER");
    const [discountType, setDiscountType] = useState<"PERCENT" | "FIXED_AMOUNT">("PERCENT");
    const [value, setValue] = useState(10);
    const [game, setGame] = useState("");
    const [ticketType, setTicketType] = useState("");
    const [expiry, setExpiry] = useState("");
    useEffect(() => { let active = true; void Promise.all([listCampaigns(), getDiscountPolicies()]).then(([c, p]) => { if (active) {
        setCoupons(c.coupons);
        setPolicies(p.policies);
        setError(null);
    } }).catch(e => { if (active)
        setError(getApiErrorMessage(e, "쿠폰 정책을 불러오지 못했습니다.")); }); return () => { active = false; }; }, [revision]);
    const run = async (action: () => Promise<unknown>, message: string) => { if (busy)
        return; setBusy(true); setError(null); setNotice(null); try {
        await action();
        setNotice(message);
        setRevision(v => v + 1);
    }
    catch (e) {
        setError(getApiErrorMessage(e, "설정을 저장하지 못했습니다."));
    }
    finally {
        setBusy(false);
    } };
    return <main className="app-shell space-y-6"><header className="space-y-3"><h1 className="section-title">쿠폰·할인 관리</h1><p className="section-desc">분리 예약 서비스의 쿠폰과 할인 대상별 정책을 관리합니다.</p></header>
    {error ? <p role="alert" className="text-sm text-red-700">{error}</p> : null}{notice ? <p role="status" className="text-sm text-emerald-800">{notice}</p> : null}
    <Card title="쿠폰 만들기" description="고유 코드는 번호를 비우면 안전한 랜덤 번호가 생성됩니다. 등록된 쿠폰의 원래 유효기간은 취소 후에도 유지됩니다."><form className="grid gap-5 sm:grid-cols-2" onSubmit={e => { e.preventDefault(); void run(() => saveCampaign({ code, name, usagePolicy: policy, discountType, discountValue: value, gameId: game ? Number(game) : null, ticketType: ticketType || null, startsAt: null, endsAt: new Date(expiry).toISOString(), active: true }), "쿠폰을 생성했습니다."); }}>
      <label className="checkout-field">쿠폰 이름<Input required maxLength={120} value={name} onChange={e => setName(e.target.value)}/></label>
      <label className="checkout-field">사용 정책<select value={policy} onChange={e => setPolicy(e.target.value as CouponPolicy)}>{Object.entries(couponPolicyLabel).map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></label>
      <label className="checkout-field">쿠폰 번호<Input required={policy !== "UNIQUE_ONCE"} maxLength={60} value={code} onChange={e => setCode(e.target.value)} placeholder={policy === "UNIQUE_ONCE" ? "비우면 랜덤 생성" : "예: WELCOME10"}/></label>
      <label className="checkout-field">유효기간 종료<Input required type="datetime-local" value={expiry} onChange={e => setExpiry(e.target.value)}/></label>
      <label className="checkout-field">할인 방식<select value={discountType} onChange={e => setDiscountType(e.target.value as typeof discountType)}><option value="PERCENT">정률 (%)</option><option value="FIXED_AMOUNT">정액 (원)</option></select></label>
      <label className="checkout-field">할인 값<Input required type="number" min={1} max={discountType === "PERCENT" ? 99 : undefined} value={value} onChange={e => setValue(Number(e.target.value))}/></label>
      <label className="checkout-field">경기 ID (선택)<Input type="number" min={1} value={game} onChange={e => setGame(e.target.value)} placeholder="비우면 전체 경기"/></label>
      <label className="checkout-field">적용 대상<select value={ticketType} onChange={e => setTicketType(e.target.value)}><option value="">전체 권종</option>{TICKET_TYPE_OPTIONS.map(o => <option key={o.value} value={o.value}>{o.label}</option>)}</select></label>
      <div className="sm:col-span-2"><Button type="submit" disabled={busy}>쿠폰 생성</Button></div>
    </form></Card>
    <Card title="등록한 쿠폰"><ul className="space-y-3">{coupons.map(c => <li key={c.id} className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-line-200 p-4"><div><p className="font-bold">{c.name} · {c.code}</p><p className="mt-2 text-xs leading-6 text-ink-600">{couponPolicyLabel[c.usagePolicy]} · {c.discountValue}{c.discountType === "PERCENT" ? "%" : "원"} · {formatKoreaDateTime(c.endsAt)}까지 · {c.active ? "활성" : "중지"}</p></div><Button variant="ghost" disabled={busy} onClick={() => void run(() => saveCampaign({ ...c, active: !c.active }, c.id), "쿠폰 상태를 변경했습니다.")}>{c.active ? "사용 중지" : "활성화"}</Button></li>)}</ul></Card>
    <Card title="할인 대상별 정책" description="기본 할인율은 0%입니다. 운영 정책에 맞는 할인율을 직접 설정하세요. 증빙을 확인할 자격에만 현장 확인을 요구합니다."><div className="space-y-4">{policies.map(p => <form key={p.ticketType} className="flex flex-wrap items-center gap-4 rounded-xl border border-line-200 p-4" onSubmit={e => { e.preventDefault(); void run(() => saveDiscountPolicy(p), "할인 정책을 저장했습니다."); }}><span className="w-24 font-bold">{TICKET_TYPE_OPTIONS.find(o => o.value === p.ticketType)?.label}</span><label className="flex items-center gap-2 text-sm">할인율<Input className="w-24" type="number" min={0} max={99} value={p.percent} onChange={e => setPolicies(prev => prev.map(x => x.ticketType === p.ticketType ? { ...x, percent: Number(e.target.value) } : x))}/>%</label><label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={p.requiresProof} onChange={e => setPolicies(prev => prev.map(x => x.ticketType === p.ticketType ? { ...x, requiresProof: e.target.checked } : x))}/>현장 증빙 확인</label><Button type="submit" variant="ghost" disabled={busy}>저장</Button></form>)}</div></Card>
  </main>;
}
