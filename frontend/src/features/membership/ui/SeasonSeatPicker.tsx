import { useState } from "react";
import { request, getApiErrorMessage } from "@/shared/api";
import { Button } from "@/shared/ui";

interface FixedSeat { homeTeam: string; seasonYear: number; stadiumName: string; section: string; rowLabel: string; seatNumber: number }
interface SeatOption { seatId: number; section: string; rowLabel: string; seatNumber: number; available: boolean }
interface Options { referenceGameId: number | null; stadiumName: string | null; fixedSeat: FixedSeat | null; seats: SeatOption[] }

export function SeasonSeatPicker({ planCode }: { planCode: string }) {
  const [options,setOptions]=useState<Options|null>(null);
  const [section,setSection]=useState("");
  const [seatId,setSeatId]=useState("");
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState<string|null>(null);
  const [notice,setNotice]=useState<string|null>(null);
  const load=async () => {
    setBusy(true);setError(null);
    try { setOptions(await request<Options>(`/api/v1/memberships/season-pass/fixed-seat?planCode=${encodeURIComponent(planCode)}`,{auth:true})); }
    catch(e) { setError(getApiErrorMessage(e,"고정 좌석을 불러오지 못했습니다.")); }
    finally {setBusy(false);}
  };
  const assign=async () => {
    if(busy || !seatId) return;
    setBusy(true);setError(null);
    try {
      const result=await request<{fixedSeat:FixedSeat}>("/api/v1/memberships/season-pass/fixed-seat",{method:"POST",auth:true,body:{planCode,seatId:Number(seatId)}});
      setOptions(old => old ? {...old,fixedSeat:result.fixedSeat}:old);
      setNotice("고정 좌석을 확정했습니다. 이번 시즌 해당 구단의 대상 홈경기에서 일반 예매가 차단됩니다.");
    } catch(e) {setError(getApiErrorMessage(e,"고정 좌석을 확정하지 못했습니다. 다시 확인해 주세요."));}
    finally {setBusy(false);}
  };
  return <div className="mt-4 space-y-4 border-t border-line-200 pt-4">
    <Button variant="ghost" disabled={busy} onClick={() => void load()}>{busy?"좌석 확인 중...":"시즌권 고정 좌석 확인·선택"}</Button>
    {error?<p role="alert" className="text-sm leading-6 text-red-700">{error}</p>:null}
    {notice?<p role="status" className="text-sm leading-6 text-emerald-800">{notice}</p>:null}
    {options?.fixedSeat ? <div className="rounded-xl bg-surface-50 p-4 text-sm leading-6"><p className="font-bold">고정 좌석 · {options.fixedSeat.seasonYear} {options.fixedSeat.homeTeam}</p><p>{options.fixedSeat.stadiumName} · {options.fixedSeat.section} · {options.fixedSeat.rowLabel}열 {options.fixedSeat.seatNumber}번</p><p className="mt-2 text-xs text-ink-600">좌석 변경·시즌권 해지는 관리자에게 문의해 주세요.</p></div> : options ? <div className="space-y-4">
      {options.seats.length===0?<p className="text-sm text-ink-600">배정할 수 있는 남은 홈경기 좌석이 없습니다.</p>:<>
        <p className="text-sm leading-6 text-ink-600">{options.stadiumName}의 고정 좌석을 선택하세요. 다른 홈경기에 이미 예매된 좌석이 있으면 최종 배정되지 않습니다.</p>
        <label className="block text-sm font-semibold">시즌권 구역<select className="mt-2 w-full rounded-xl border border-line-200 bg-white p-3" value={section} onChange={e=>{setSection(e.target.value);setSeatId("");}} disabled={busy}><option value="">구역 선택</option>{[...new Set(options.seats.map(s=>s.section))].map(s=><option key={s} value={s}>{s}</option>)}</select></label>
        <label className="block text-sm font-semibold">시즌권 좌석<select className="mt-2 w-full rounded-xl border border-line-200 bg-white p-3" value={seatId} onChange={e=>setSeatId(e.target.value)} disabled={busy||!section}><option value="">좌석 선택</option>{options.seats.filter(s=>s.section===section).map(s=><option key={s.seatId} value={s.seatId} disabled={!s.available}>{s.rowLabel}열 {s.seatNumber}번{s.available?"":" · 예매 불가"}</option>)}</select></label>
        <Button disabled={busy||!seatId} onClick={()=>void assign()}>고정 좌석 확정</Button>
      </>}
    </div>:null}
  </div>;
}
