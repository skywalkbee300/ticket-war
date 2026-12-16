import { useEffect, useState } from "react";
import { Outlet, useLocation } from "react-router";
import { bookingWindowGameId, clearBookingWindow, markBookingWindow, readBookingWindowHolds, clearBookingWindowHolds } from "@/features/seat/ui/booking-window";
import { getSeatsApi, releaseHoldApi } from "@/features/seat/api/seat-api";
import { releaseQueueSessionApi } from "@/features/queue/api/queue-api";
import { readPendingCheckoutHoldReservationIds, clearPendingCheckoutHoldReservationIds } from "@/features/payment/model/pending-checkout-holds";
import { ApiError } from "@/shared/api/errors";
import { Button } from "@/shared/ui";
import { clearPaymentDeadline } from "@/features/payment/model/payment-deadline";
import { clearCheckoutDraft } from "@/features/payment/model/checkout-draft";

export function BookingWindowLayout() {
  const { pathname } = useLocation();
  const routeGame = Number(pathname.match(/^\/seat-window\/games\/(\d+)/)?.[1]);
  const namedGame = Number(window.name.match(/^ticket-war-seat-(\d+)$/)?.[1]);
  const gameId = Number.isSafeInteger(routeGame) && routeGame > 0 ? routeGame
    : bookingWindowGameId() ?? (Number.isSafeInteger(namedGame) && namedGame > 0 ? namedGame : null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => { if (gameId) markBookingWindow(gameId); }, [gameId]);

  const closeWindow = () => {
    clearBookingWindow();
    if (window.opener && window.name.startsWith("ticket-war-seat-")) window.close();
    else window.location.assign("/sports");
  };

  const exit = async () => {
    if (busy || !window.confirm("예매를 종료할까요? 결제 전 선점한 좌석은 해제됩니다.")) return;
    setBusy(true); setError(null);
    try {
      if (gameId) {
        const ids = new Set([...readPendingCheckoutHoldReservationIds(gameId), ...readBookingWindowHolds(gameId)]);
        let lookupFailed = false;
        try {
          const snapshot = await getSeatsApi(gameId);
          for (const seat of snapshot.seats) {
            if (seat.heldByMe && seat.holdReservationId) ids.add(seat.holdReservationId);
          }
        } catch { lookupFailed = true; }
        const releases = await Promise.allSettled([...ids].map(async (id) => {
          try { await releaseHoldApi(id); } catch (exception) {
            if (!(exception instanceof ApiError && exception.status === 409)) throw exception;
          }
        }));
        const queue = await Promise.allSettled([releaseQueueSessionApi(gameId)]);
        if (lookupFailed || releases.some((result) => result.status === "rejected") || queue[0].status === "rejected") {
          throw new Error("Cleanup incomplete");
        }
        clearPendingCheckoutHoldReservationIds(gameId);
        clearBookingWindowHolds(gameId);
        clearPaymentDeadline(gameId);
        clearCheckoutDraft(gameId);
        window.sessionStorage.removeItem(`ticket-war:seat-room-expires-at:${gameId}`);
      }
      closeWindow();
    } catch {
      setError("일부 선점 상태의 해제를 확인하지 못했습니다. 다시 종료를 시도하거나 창을 닫을 수 있습니다. 남은 선점은 서버의 만료 시각에 자동 해제됩니다.");
    } finally { setBusy(false); }
  };

  return <>
    <header className="border-b border-line-200 bg-white px-4 py-3">
      <div className="mx-auto flex max-w-[1376px] items-center justify-between gap-3">
        <p className="text-sm font-black tracking-tight">야구장 예매 <span className="ml-2 text-xs font-medium text-ink-600">예매 전용 창</span></p>
        <Button variant="quiet" disabled={busy} onClick={() => void exit()}>{busy ? "종료 중..." : "예매 종료"}</Button>
      </div>
      {error ? <div role="alert" className="mx-auto mt-3 flex max-w-[1376px] flex-wrap items-center gap-3 text-sm text-red-700"><p className="max-w-3xl leading-relaxed">{error}</p><Button variant="quiet" disabled={busy} onClick={closeWindow}>선점 자동 만료를 기다리고 창 닫기</Button></div> : null}
    </header>
    <Outlet />
  </>;
}
