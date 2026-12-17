import { useEffect, useId, useRef } from "react";
import type { TicketSummary } from "@/features/ticket/model/types";
import { Button } from "@/shared/ui";
import { formatKoreaDateTime } from "@/shared/lib/korea-date";

export function ConfirmRefundDialog({ tickets, onClose, onConfirm }: {
  tickets: TicketSummary[];
  onClose: () => void;
  onConfirm: () => void;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  const cancel = useRef<HTMLButtonElement>(null);
  const titleId = useId();
  const descriptionId = useId();
  useEffect(() => {
    const element = dialog.current;
    if (!element) return;
    if (typeof element.showModal === "function") element.showModal();
    else element.setAttribute("open", "");
    cancel.current?.focus();
    return () => { if (typeof element.close === "function") element.close(); };
  }, []);
  const ticket = tickets[0];
  return <dialog ref={dialog} aria-labelledby={titleId} aria-describedby={descriptionId}
    onCancel={(event) => { event.preventDefault(); onClose(); }}
    className="fixed inset-0 m-auto w-[calc(100%_-_2rem)] max-w-lg rounded-2xl border border-line-200 bg-white p-6 text-ink-900 shadow-xl backdrop:bg-ink-900/40">
    <h2 id={titleId} className="text-xl font-black">이 티켓을 취소·환불할까요?</h2>
    {ticket ? <p className="mt-4 font-bold">{ticket.homeTeam} vs {ticket.awayTeam}</p> : null}
    {ticket ? <p className="mt-2 text-sm leading-6 text-ink-700">{ticket.stadiumName} · {formatKoreaDateTime(ticket.startsAt)}</p> : null}
    <ul className="my-4 space-y-2 rounded-xl bg-surface-50 p-4 text-sm">{tickets.map((item) => <li key={item.ticketNumber}>{item.section} · {item.rowLabel}열 {item.seatNumber}번</li>)}</ul>
    <p id={descriptionId} className="text-sm leading-7 text-ink-700">같은 결제에 연결된 위 티켓 {tickets.length}매가 취소 대상입니다. 취소 후에는 기존 좌석이 보장되지 않으며, 환불 가능 여부와 금액은 서버 정책에 따라 최종 확인됩니다.</p>
    <div className="mt-6 flex flex-wrap justify-end gap-3"><button ref={cancel} type="button" className="min-h-11 rounded-lg border border-line-200 px-4 text-sm font-bold" onClick={onClose}>유지하기</button><Button type="button" variant="danger" onClick={onConfirm}>취소·환불 확정</Button></div>
  </dialog>;
}
