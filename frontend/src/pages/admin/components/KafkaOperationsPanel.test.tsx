import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  getAdminMsaKafkaOpsApi,
  retryAdminMsaKafkaFailedEventApi,
} from "@/features/admin-ops/api/admin-ops-api";
import { KafkaOperationsPanel } from "./KafkaOperationsPanel";

vi.mock("@/features/admin-ops/api/admin-ops-api", () => ({
  getAdminMsaKafkaOpsApi: vi.fn(),
  retryAdminMsaKafkaFailedEventApi: vi.fn(),
}));

const overview = {
  failedEvents: [
    {
      serviceName: "ticket-service",
      id: 3,
      eventId: "evt-ticket-3",
      eventType: "reservation.confirmed.v1",
      aggregateType: "reservation",
      aggregateId: "77",
      consumerName: "ticket-service",
      status: "FAILED",
      traceId: "trace-3",
      errorMessage: "ticket issue timeout",
      failureCount: 2,
      retryCount: 0,
      lastFailedAt: "2026-07-13T10:00:00+09:00",
      lastRetriedAt: null,
      resolvedAt: null,
      updatedAt: "2026-07-13T10:00:00+09:00",
    },
  ],
  unavailableServices: [{ serviceName: "reporting-service", reason: "timeout" }],
  consumerLag: {
    enabled: true,
    available: true,
    groups: [{ groupId: "ticket-service", totalLag: 12, partitions: [] }],
    error: null,
    observedAt: "2026-07-13T10:00:00+09:00",
  },
  observedAt: "2026-07-13T10:00:00+09:00",
};

describe("KafkaOperationsPanel", () => {
  beforeEach(() => {
    vi.mocked(getAdminMsaKafkaOpsApi).mockReset();
    vi.mocked(retryAdminMsaKafkaFailedEventApi).mockReset();
    vi.mocked(getAdminMsaKafkaOpsApi).mockResolvedValue(overview);
  });

  it("shows consumer lag, partial failures and saga recovery context", async () => {
    render(<KafkaOperationsPanel />);

    expect(await screen.findByText("12 lag")).toBeTruthy();
    expect(screen.getByText(/reporting-service: timeout/)).toBeTruthy();
    expect(screen.getByText("티켓 발급/취소 단계")).toBeTruthy();
    expect(screen.getByText("trace-3")).toBeTruthy();
  });

  it("requires confirmation and refreshes after retry", async () => {
    vi.spyOn(window, "confirm").mockReturnValue(true);
    vi.mocked(retryAdminMsaKafkaFailedEventApi).mockResolvedValue({
      failedEventId: 3,
      eventId: "evt-ticket-3",
      consumerName: "ticket-service",
      status: "RESOLVED",
      processed: true,
      message: "Retry processed.",
    });
    render(<KafkaOperationsPanel />);

    fireEvent.click(await screen.findByRole("button", { name: "원인 보정 후 재처리" }));

    await waitFor(() =>
      expect(retryAdminMsaKafkaFailedEventApi).toHaveBeenCalledWith("ticket-service", 3)
    );
    expect(await screen.findByText("evt-ticket-3 재처리가 완료되었습니다.")).toBeTruthy();
    expect(getAdminMsaKafkaOpsApi).toHaveBeenCalledTimes(2);
  });
});
