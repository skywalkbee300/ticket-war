import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  compensateAdminPaymentSagaApi,
  getAdminPaymentSagasApi,
  retryAdminPaymentSagaApi,
} from "@/features/admin-ops/api/admin-ops-api";
import { PaymentSagaOperationsPanel } from "./PaymentSagaOperationsPanel";

vi.mock("@/features/admin-ops/api/admin-ops-api", () => ({
  getAdminPaymentSagasApi: vi.fn(),
  retryAdminPaymentSagaApi: vi.fn(),
  compensateAdminPaymentSagaApi: vi.fn(),
}));

describe("PaymentSagaOperationsPanel", () => {
  beforeEach(() => {
    vi.mocked(getAdminPaymentSagasApi).mockReset();
    vi.mocked(retryAdminPaymentSagaApi).mockReset();
    vi.mocked(compensateAdminPaymentSagaApi).mockReset();
    vi.mocked(getAdminPaymentSagasApi).mockResolvedValue({
      observedAt: "2026-07-13T00:00:00Z",
      items: [
        {
          id: 1,
          paymentRequestId: "pay-1",
          reservationId: 20,
          userId: 30,
          gameId: 40,
          seatId: 50,
          ticketNumber: null,
          status: "MANUAL_REQUIRED",
          currentStep: "MANUAL_RECOVERY",
          lastEventId: "event-1",
          lastEventType: "reservation.failed.v1",
          failureService: "reservation-service",
          failureReason: "seat conflict",
          retryCount: 1,
          compensationCount: 0,
          startedAt: "2026-07-13T00:00:00Z",
          updatedAt: "2026-07-13T00:00:00Z",
          completedAt: null,
          compensatedAt: null,
        },
      ],
    });
    vi.stubGlobal("confirm", vi.fn(() => true));
    vi.stubGlobal("prompt", vi.fn(() => "manual refund"));
  });

  it("shows failed Saga and retries its last event", async () => {
    vi.mocked(retryAdminPaymentSagaApi).mockResolvedValue(undefined);
    render(<PaymentSagaOperationsPanel />);

    expect(await screen.findByText("pay-1")).not.toBeNull();
    expect(screen.getByText("seat conflict")).not.toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "마지막 이벤트 재처리" }));

    await waitFor(() => expect(retryAdminPaymentSagaApi).toHaveBeenCalledWith("pay-1"));
  });
});
