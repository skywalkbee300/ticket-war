import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { getSeatsApi, holdSeatApi } from "@/features/seat/api/seat-api";
import { useSeatEvents } from "@/features/seat/model/use-seat-events";
import type { SeatItem, SeatStatusEvent } from "@/features/seat/model/types";
import { ApiError, getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const MAX_PROCESSED_EVENT_IDS = 500;

function seatColor(status: string, isMine: boolean): string {
  if (isMine) {
    return "bg-blue-300 text-blue-900";
  }

  switch (status) {
    case "HELD":
      return "bg-amber-200 text-amber-900";
    case "BOOKED":
      return "bg-red-300 text-red-900";
    default:
      return "bg-emerald-200 text-emerald-900";
  }
}

function toRemainingSeconds(holdExpiresAt: string | null): number {
  if (!holdExpiresAt) {
    return 0;
  }

  const diffMs = new Date(holdExpiresAt).getTime() - Date.now();
  if (Number.isNaN(diffMs) || diffMs <= 0) {
    return 0;
  }
  return Math.ceil(diffMs / 1000);
}

function getHoldErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "RESERVATION_SEAT_ALREADY_HELD":
        return "이미 다른 사용자가 선점한 좌석입니다. 다른 좌석을 선택해 주세요.";
      case "RESERVATION_SEAT_ALREADY_BOOKED":
        return "이미 예약이 확정된 좌석입니다.";
      case "RESERVATION_HOLD_LIMIT_EXCEEDED":
        return "선점 가능한 좌석 수를 초과했습니다. 기존 Hold가 만료되면 다시 시도해 주세요.";
      case "RESERVATION_SEAT_NOT_HOLDABLE":
        return "현재 선점할 수 없는 좌석 상태입니다.";
      case "COMMON_UNAUTHORIZED":
        return "로그인이 필요합니다. 다시 로그인해 주세요.";
      default:
        return getApiErrorMessage(error, "좌석 Hold 처리 중 오류가 발생했습니다.");
    }
  }

  return getApiErrorMessage(error, "좌석 Hold 처리 중 오류가 발생했습니다.");
}

export function SeatPage() {
  const { gameId } = useParams<{ gameId: string }>();
  const parsedGameId = Number(gameId ?? "0");

  const [seats, setSeats] = useState<SeatItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [holdError, setHoldError] = useState<string | null>(null);
  const [lastEvent, setLastEvent] = useState("없음");

  const [myHeldSeatId, setMyHeldSeatId] = useState<number | null>(null);
  const [holdExpiresAt, setHoldExpiresAt] = useState<string | null>(null);
  const [remainingSeconds, setRemainingSeconds] = useState(0);
  const [holdingSeatId, setHoldingSeatId] = useState<number | null>(null);

  const myHeldSeatIdRef = useRef<number | null>(null);
  const processedEventIdsRef = useRef<Set<string>>(new Set());
  const processedEventQueueRef = useRef<string[]>([]);
  const seatLastEventMsRef = useRef<Map<number, number>>(new Map());

  const clearMyHold = useCallback(() => {
    setMyHeldSeatId(null);
    setHoldExpiresAt(null);
    setRemainingSeconds(0);
  }, []);

  useEffect(() => {
    myHeldSeatIdRef.current = myHeldSeatId;
  }, [myHeldSeatId]);

  const loadSeats = useCallback(async () => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      setError("유효하지 않은 경기 ID입니다.");
      return;
    }

    try {
      const response = await getSeatsApi(parsedGameId);
      setSeats(response.seats);
      setError(null);

      // 재연결/재조회 시점에 "내가 들고 있던 좌석"이 실제로 여전히 HELD인지 보정
      const currentMySeatId = myHeldSeatIdRef.current;
      if (currentMySeatId !== null) {
        const currentMySeat = response.seats.find((seat) => seat.seatId === currentMySeatId);
        if (!currentMySeat || currentMySeat.status !== "HELD") {
          clearMyHold();
        }
      }
    } catch (err) {
      setError(getApiErrorMessage(err, "좌석 목록 조회 중 오류가 발생했습니다."));
    }
  }, [clearMyHold, parsedGameId]);

  const handleSeatHold = useCallback(
    async (seat: SeatItem) => {
      if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
        return;
      }

      if (holdingSeatId !== null) {
        return;
      }

      if (seat.seatId === myHeldSeatId) {
        return;
      }

      if (myHeldSeatId !== null && myHeldSeatId !== seat.seatId) {
        setHoldError("이미 Hold 중인 좌석이 있습니다. 만료 후 다시 시도해 주세요.");
        return;
      }

      if (seat.status !== "AVAILABLE" && seat.seatId !== myHeldSeatId) {
        setHoldError("선택할 수 없는 좌석입니다.");
        return;
      }

      setHoldError(null);
      setHoldingSeatId(seat.seatId);

      try {
        const response = await holdSeatApi({
          gameId: parsedGameId,
          seatId: seat.seatId,
        });

        setMyHeldSeatId(response.seatId);
        setHoldExpiresAt(response.holdExpiresAt);
        setSeats((prev) =>
          prev.map((item) =>
            item.seatId === response.seatId ? { ...item, status: response.seatStatus } : item
          )
        );
      } catch (err) {
        setHoldError(getHoldErrorMessage(err));
      } finally {
        setHoldingSeatId(null);
      }
    },
    [holdingSeatId, myHeldSeatId, parsedGameId]
  );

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
    setHoldError(null);
    clearMyHold();
    setHoldingSeatId(null);
  }, [clearMyHold, parsedGameId]);

  useEffect(() => {
    if (!holdExpiresAt) {
      setRemainingSeconds(0);
      return;
    }

    setRemainingSeconds(toRemainingSeconds(holdExpiresAt));

    const timer = window.setInterval(() => {
      const next = toRemainingSeconds(holdExpiresAt);
      setRemainingSeconds(next);

      if (next <= 0) {
        clearMyHold();
      }
    }, 1000);

    return () => {
      window.clearInterval(timer);
    };
  }, [clearMyHold, holdExpiresAt]);

  const handleSeatEvent = useCallback(
    (event: SeatStatusEvent) => {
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
        prev.map((seat) => (seat.seatId === event.seatId ? { ...seat, status: event.seatStatus } : seat))
      );

      const currentMySeatId = myHeldSeatIdRef.current;
      if (currentMySeatId === event.seatId) {
        if (event.eventType === "SEAT_HELD") {
          setHoldExpiresAt(event.holdExpiresAt);
        }

        if (
          event.eventType === "SEAT_HOLD_EXPIRED" ||
          event.eventType === "SEAT_RELEASED" ||
          event.eventType === "RESERVATION_CONFIRMED" ||
          event.eventType === "PAYMENT_FAILED" ||
          event.seatStatus !== "HELD"
        ) {
          clearMyHold();
        }
      }

      setLastEvent(`${event.eventType} (${event.eventId.slice(0, 8)})`);
    },
    [clearMyHold]
  );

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
        {myHeldSeatId ? (
          <p className="mt-2 text-sm font-medium text-blue-900">
            내 Hold 좌석: {myHeldSeatId}번 · 만료까지 {remainingSeconds}초
          </p>
        ) : null}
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

      {error ? <p className="mb-2 text-sm text-red-600">{error}</p> : null}
      {holdingSeatId ? (
        <p className="mb-2 text-sm text-ink-700">좌석 {holdingSeatId}번 Hold 처리 중입니다...</p>
      ) : null}
      {holdError ? <p className="mb-4 text-sm text-red-600">{holdError}</p> : null}

      <section className="grid gap-4">
        {groupedSeats.map((group) => (
          <Card key={group.key} title={group.key}>
            <div className="flex flex-wrap gap-2">
              {group.seats.map((seat) => {
                const isMine = seat.seatId === myHeldSeatId;
                const hasMyHold = myHeldSeatId !== null;
                const canSelect =
                  holdingSeatId === null &&
                  !isMine &&
                  !hasMyHold &&
                  seat.status === "AVAILABLE";
                const isDisabled = !canSelect;
                const disabledReason =
                  isMine
                    ? "내가 Hold 중인 좌석"
                    : holdingSeatId !== null
                    ? "다른 Hold 요청 처리 중"
                    : hasMyHold
                    ? "이미 Hold 중인 좌석이 있음"
                    : seat.status !== "AVAILABLE"
                    ? "선택 불가 상태"
                    : "";

                return (
                  <button
                    key={seat.seatId}
                    type="button"
                    className={`rounded-lg px-2 py-1 text-xs font-semibold transition-opacity ${seatColor(seat.status, isMine)} ${
                      isDisabled ? "cursor-not-allowed opacity-70" : "hover:opacity-90"
                    }`}
                    title={`grade=${seat.grade}, price=${seat.price}${
                      disabledReason ? `, reason=${disabledReason}` : ""
                    }`}
                    onClick={() => void handleSeatHold(seat)}
                    disabled={isDisabled}
                  >
                    {seat.seatNumber}
                  </button>
                );
              })}
            </div>
          </Card>
        ))}
      </section>
    </main>
  );
}
