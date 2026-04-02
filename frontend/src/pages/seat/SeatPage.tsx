import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { getSeatsApi } from "@/features/seat/api/seat-api";
import { useSeatEvents } from "@/features/seat/model/use-seat-events";
import type { SeatItem, SeatStatusEvent } from "@/features/seat/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

function seatColor(status: string): string {
  switch (status) {
    case "HELD":
      return "bg-amber-200 text-amber-900";
    case "BOOKED":
      return "bg-red-300 text-red-900";
    default:
      return "bg-emerald-200 text-emerald-900";
  }
}

const MAX_PROCESSED_EVENT_IDS = 500;

export function SeatPage() {
  const { gameId } = useParams<{ gameId: string }>();
  const parsedGameId = Number(gameId ?? "0");
  const [seats, setSeats] = useState<SeatItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [lastEvent, setLastEvent] = useState<string>("없음");

  const processedEventIdsRef = useRef<Set<string>>(new Set());
  const processedEventQueueRef = useRef<string[]>([]);
  const seatLastEventMsRef = useRef<Map<number, number>>(new Map());

  const loadSeats = useCallback(async () => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      setError("유효하지 않은 경기 ID입니다.");
      return;
    }

    try {
      const response = await getSeatsApi(parsedGameId);
      setSeats(response.seats);
      setError(null);
    } catch (err) {
      setError(getApiErrorMessage(err, "좌석 목록 조회 중 오류가 발생했습니다."));
    }
  }, [parsedGameId]);

  const handleReconnect = useCallback(() => {
    void loadSeats();
  }, [loadSeats]);

  useEffect(() => {
    void loadSeats();
  }, [loadSeats]);

  useEffect(() => {
    processedEventIdsRef.current.clear();
    processedEventQueueRef.current = [];
    seatLastEventMsRef.current.clear();
    setLastEvent("없음");
  }, [parsedGameId]);

  const handleSeatEvent = useCallback((event: SeatStatusEvent) => {
    if (!Number.isFinite(event.seatId) || event.seatId <= 0) {
      return;
    }

    const processedSet = processedEventIdsRef.current;
    if (processedSet.has(event.eventId)) {
      return;
    }

    processedSet.add(event.eventId);
    const queue = processedEventQueueRef.current;
    queue.push(event.eventId);
    if (queue.length > MAX_PROCESSED_EVENT_IDS) {
      const removed = queue.shift();
      if (removed) {
        processedSet.delete(removed);
      }
    }

    const eventMs = Number.isNaN(Date.parse(event.occurredAt)) ? 0 : Date.parse(event.occurredAt);
    const lastMs = seatLastEventMsRef.current.get(event.seatId) ?? -1;

    if (eventMs < lastMs) {
      return;
    }

    seatLastEventMsRef.current.set(event.seatId, eventMs);

    setSeats((prev) =>
      prev.map((seat) =>
        seat.seatId === event.seatId
          ? {
              ...seat,
              status: event.seatStatus,
            }
          : seat
      )
    );

    setLastEvent(`${event.eventType} (${event.eventId.slice(0, 8)})`);
  }, []);

  const { connected } = useSeatEvents({
    gameId: Number.isFinite(parsedGameId) && parsedGameId > 0 ? parsedGameId : null,
    onEvent: handleSeatEvent,
    onReconnect: handleReconnect,
  });

  const groupedSeats = useMemo(() => {
    const map = new Map<string, SeatItem[]>();

    seats.forEach((seat) => {
      const key = `${seat.section}-${seat.rowLabel}`;
      const list = map.get(key) ?? [];
      list.push(seat);
      map.set(key, list);
    });

    return Array.from(map.entries()).map(([key, value]) => ({
      key,
      seats: value.sort((a, b) => a.seatNumber - b.seatNumber),
    }));
  }, [seats]);

  return (
    <main className="app-shell">
      <header className="mb-6 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">seat realtime</p>
        <h1 className="section-title mt-3">경기 좌석 현황</h1>
        <p className="section-desc">경기 ID: {parsedGameId}</p>
        <p className="mt-2 text-sm text-ink-700">연결 상태: {connected ? "실시간 연결됨" : "연결 대기 중"}</p>
        <p className="mt-1 text-xs text-ink-600">최근 이벤트: {lastEvent}</p>
      </header>

      <div className="mb-4 flex gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Button type="button" onClick={() => void loadSeats()}>
          좌석 새로고침
        </Button>
      </div>

      {error ? <p className="mb-4 text-sm text-red-600">{error}</p> : null}

      <section className="grid gap-4">
        {groupedSeats.map((group) => (
          <Card key={group.key} title={group.key}>
            <div className="flex flex-wrap gap-2">
              {group.seats.map((seat) => (
                <div
                  key={seat.seatId}
                  className={`rounded-lg px-2 py-1 text-xs font-semibold ${seatColor(seat.status)}`}
                  title={`grade=${seat.grade}, price=${seat.price}`}
                >
                  {seat.seatNumber}
                </div>
              ))}
            </div>
          </Card>
        ))}
      </section>
    </main>
  );
}
