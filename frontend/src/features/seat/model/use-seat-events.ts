import { useEffect, useRef, useState } from "react";
import { Client, type IMessage } from "@stomp/stompjs";
import { env } from "@/shared/config/env";
import type { SeatStatusEvent } from "@/features/seat/model/types";

interface UseSeatEventsOptions {
  gameId: number | null;
  enabled?: boolean;
  onEvent: (event: SeatStatusEvent) => void;
  onReconnect?: () => void;
}

const DEFAULT_EVENT_TYPE: SeatStatusEvent["eventType"] = "SEAT_RELEASED";
const DEFAULT_SEAT_STATUS = "AVAILABLE";

export function useSeatEvents({
  gameId,
  enabled = true,
  onEvent,
  onReconnect,
}: UseSeatEventsOptions) {
  const [connected, setConnected] = useState(false);
  const clientRef = useRef<Client | null>(null);
  const connectedOnceRef = useRef(false);
  const onEventRef = useRef(onEvent);
  const onReconnectRef = useRef(onReconnect);

  useEffect(() => {
    onEventRef.current = onEvent;
  }, [onEvent]);

  useEffect(() => {
    onReconnectRef.current = onReconnect;
  }, [onReconnect]);

  useEffect(() => {
    if (!enabled || !gameId) {
      setConnected(false);
      return;
    }

    const client = new Client({
      brokerURL: env.wsBaseUrl,
      reconnectDelay: 3000,
      debug: () => {},
      onConnect: () => {
        if (connectedOnceRef.current) {
          onReconnectRef.current?.();
        }
        connectedOnceRef.current = true;
        setConnected(true);
        client.subscribe(`/topic/games/${gameId}`, (message: IMessage) => {
          try {
            const payload = JSON.parse(message.body) as Partial<SeatStatusEvent>;
            if (!payload || typeof payload !== "object") {
              return;
            }
            onEventRef.current({
              eventType: (payload.eventType ?? DEFAULT_EVENT_TYPE) as SeatStatusEvent["eventType"],
              eventId:
                typeof payload.eventId === "string" && payload.eventId.length > 0
                  ? payload.eventId
                  : `${Date.now()}-${Math.random().toString(36).slice(2)}`,
              gameId: Number(payload.gameId ?? gameId),
              seatId: Number(payload.seatId ?? -1),
              seatStatus: String(payload.seatStatus ?? DEFAULT_SEAT_STATUS),
              reservationStatus:
                payload.reservationStatus === null || payload.reservationStatus === undefined
                  ? null
                  : String(payload.reservationStatus),
              paymentStatus:
                payload.paymentStatus === null || payload.paymentStatus === undefined
                  ? null
                  : String(payload.paymentStatus),
              actorUserId:
                payload.actorUserId === null || payload.actorUserId === undefined
                  ? null
                  : Number(payload.actorUserId),
              holdExpiresAt:
                payload.holdExpiresAt === null || payload.holdExpiresAt === undefined
                  ? null
                  : String(payload.holdExpiresAt),
              occurredAt:
                typeof payload.occurredAt === "string" && payload.occurredAt.length > 0
                  ? payload.occurredAt
                  : new Date().toISOString(),
            });
          } catch {
            // ignore malformed payload
          }
        });
      },
      onStompError: () => {
        setConnected(false);
      },
      onWebSocketClose: () => {
        setConnected(false);
      },
    });

    client.activate();
    clientRef.current = client;

    return () => {
      setConnected(false);
      clientRef.current?.deactivate();
      clientRef.current = null;
    };
  }, [enabled, gameId]);

  return { connected };
}
