import { useEffect, useRef, useState } from "react";
import { Client, type IMessage } from "@stomp/stompjs";
import { env } from "@/shared/config/env";
import type { SeatStatusEvent } from "@/features/seat/model/types";

interface UseSeatEventsOptions {
  gameId: number | null;
  enabled?: boolean;
  onEvent: (event: SeatStatusEvent) => void;
}

export function useSeatEvents({ gameId, enabled = true, onEvent }: UseSeatEventsOptions) {
  const [connected, setConnected] = useState(false);
  const clientRef = useRef<Client | null>(null);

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
        setConnected(true);
        client.subscribe(`/topic/games/${gameId}`, (message: IMessage) => {
          try {
            const payload = JSON.parse(message.body) as SeatStatusEvent;
            onEvent(payload);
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
  }, [enabled, gameId, onEvent]);

  return { connected };
}
