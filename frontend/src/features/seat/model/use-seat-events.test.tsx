import { act, renderHook, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useSeatEvents } from "./use-seat-events";

interface MockClientInstance {
  activate: ReturnType<typeof vi.fn>;
  deactivate: ReturnType<typeof vi.fn>;
  subscribe: ReturnType<typeof vi.fn>;
  options: {
    onConnect?: () => void;
    onStompError?: () => void;
    onWebSocketClose?: () => void;
  };
}

const clients: MockClientInstance[] = [];

vi.mock("@/shared/config/env", () => ({
  env: {
    wsBaseUrl: "ws://localhost:8080/ws",
  },
}));

vi.mock("@stomp/stompjs", () => {
  class Client {
    activate = vi.fn();
    deactivate = vi.fn();
    subscribe = vi.fn();
    options: MockClientInstance["options"];

    constructor(options: MockClientInstance["options"]) {
      this.options = options;
      clients.push(this);
    }
  }

  return { Client };
});

describe("useSeatEvents", () => {
  beforeEach(() => {
    clients.length = 0;
  });

  it("does not connect when disabled or invalid game id", () => {
    const onEvent = vi.fn();

    const { result } = renderHook(() =>
      useSeatEvents({
        gameId: null,
        enabled: false,
        onEvent,
      })
    );

    expect(result.current.connected).toBe(false);
    expect(clients).toHaveLength(0);
  });

  it("connects and normalizes incoming seat events", async () => {
    const onEvent = vi.fn();
    const onReconnect = vi.fn();

    const { result } = renderHook(() =>
      useSeatEvents({
        gameId: 7,
        onEvent,
        onReconnect,
      })
    );

    expect(clients).toHaveLength(1);
    const client = clients[0];
    expect(client.activate).toHaveBeenCalledTimes(1);

    act(() => {
      client.options.onConnect?.();
    });

    await waitFor(() => {
      expect(result.current.connected).toBe(true);
    });
    expect(client.subscribe).toHaveBeenCalledWith("/topic/games/7", expect.any(Function));

    const subscribeHandler = client.subscribe.mock.calls[0][1] as (message: { body: string }) => void;

    act(() => {
      subscribeHandler({
        body: JSON.stringify({
          eventType: "SEAT_HELD",
          eventId: "event-1",
          gameId: 7,
          seatId: 12,
          seatStatus: "HELD",
          reservationStatus: "HELD",
          paymentStatus: null,
          actorUserId: 3,
          holdExpiresAt: "2026-01-01T00:00:00.000Z",
          occurredAt: "2026-01-01T00:00:00.000Z",
        }),
      });
    });

    expect(onEvent).toHaveBeenCalledWith({
      eventType: "SEAT_HELD",
      eventId: "event-1",
      gameId: 7,
      seatId: 12,
      seatStatus: "HELD",
      reservationStatus: "HELD",
      paymentStatus: null,
      actorUserId: 3,
      holdExpiresAt: "2026-01-01T00:00:00.000Z",
      occurredAt: "2026-01-01T00:00:00.000Z",
    });

    act(() => {
      subscribeHandler({ body: "{not-json" });
      client.options.onConnect?.();
    });
    expect(onReconnect).toHaveBeenCalledTimes(1);

    act(() => {
      client.options.onWebSocketClose?.();
    });
    await waitFor(() => {
      expect(result.current.connected).toBe(false);
    });

    act(() => {
      client.options.onStompError?.();
    });
    expect(result.current.connected).toBe(false);
  });

  it("deactivates stomp client on unmount", () => {
    const { unmount } = renderHook(() =>
      useSeatEvents({
        gameId: 9,
        onEvent: vi.fn(),
      })
    );

    const client = clients[0];
    unmount();
    expect(client.deactivate).toHaveBeenCalledTimes(1);
  });
});
