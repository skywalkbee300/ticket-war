import { expect, test, type APIRequestContext, type APIResponse } from "@playwright/test";

async function checked(response: APIResponse) {
  expect(response.ok(), `${response.url()} returned ${response.status()}: ${await response.text()}`).toBe(true);
  return response;
}

async function login(request: APIRequestContext, email: string) {
  const response = await checked(await request.post("/api/v1/auth/login", {
    data: { email, password: process.env.PLAYWRIGHT_SIM_PASSWORD ?? "password" },
  }));
  return { Authorization: `Bearer ${(await response.json()).accessToken}` };
}

test("isolated MSA completes Kafka issuance, one-time gift return and coupon restoration", async ({ request, baseURL }, testInfo) => {
  test.skip(process.env.PLAYWRIGHT_RUN_MSA !== "true", "Explicitly opt in to local sandbox mutations.");
  test.skip(testInfo.project.name !== "desktop-chromium", "Consume the local fixture only once.");
  test.setTimeout(180_000);
  expect(["localhost", "127.0.0.1"]).toContain(new URL(baseURL!).hostname);
  const owner = await login(request, "sim-browser@example.com");
  const recipient = await login(request, "sim-gift-recipient@example.com");
  const admin = await login(request, "sim-policy@example.com");
  const auditor = await login(request, "sim-auditor@example.com");
  const sandboxProbe = await request.post(`/api/v1/payments/e2e-probe-${Date.now()}/success`, { headers: owner });
  expect(sandboxProbe.status(), "Enable local PAYMENT_PUBLIC_SANDBOX_ACTIONS_ENABLED; never use a live PG approval").toBe(404);
  const games = await (await checked(await request.get("/api/v1/games"))).json();
  const game = games.games.find((g: { statusReason: string; startsAt: string }) =>
    g.statusReason === "Local operations validation scenario" && Date.parse(g.startsAt) > Date.now());
  expect(game, "A future dedicated local simulation game is required").toBeTruthy();
  const code = `E2E${Date.now()}`;
  const campaign = {
    code, name: "Local MSA regression", usagePolicy: "PUBLIC_ONCE_PER_USER",
    discountType: "FIXED_AMOUNT", discountValue: 1000, gameId: game.gameId,
    ticketType: "ADULT", startsAt: null, endsAt: new Date(Date.now() + 3600000).toISOString(), active: true,
  };
  let couponId: number | undefined;
  let reservationId: number | undefined;
  let paymentId: string | undefined;
  let ticketNumber: string | undefined;
  let transferred = false;
  let queueToken: string | undefined;
  const ticketPath = () => `/api/v1/tickets/${ticketNumber}`;
  try {
    couponId = (await (await checked(await request.post("/api/v1/admin/coupons", { headers: admin, data: campaign }))).json()).id;
    await checked(await request.post("/api/v1/coupons/register", { headers: owner, data: { code } }));
    const invalid = await request.post("/api/v1/coupons/register", { headers: owner, data: { code: `INVALID${code}` } });
    expect((await invalid.json()).code).toBe("COUPON_INVALID_CODE");
    const queue = await (await checked(await request.post("/api/v1/queue/token", { headers: owner, data: { gameId: game.gameId } }))).json();
    expect(queue.queuePosition).toBe(0);
    queueToken = queue.queueToken;
    const seats = await (await checked(await request.get(`/api/v1/games/${game.gameId}/seats`, { headers: owner }))).json();
    const seat = seats.seats.find((s: { status: string; price: number }) => s.status === "AVAILABLE" && s.price > 1000);
    expect(seat).toBeTruthy();
    const held = await (await checked(await request.post("/api/v1/reservations/hold/batch", {
      headers: { ...owner, "X-Queue-Token": queueToken! },
      data: { gameId: game.gameId, seatIds: [seat.seatId], ticketType: "ADULT", deliveryMethod: "MOBILE_QR" },
    }))).json();
    reservationId = held.holds[0].reservationId;
    const ownerSeats = await (await checked(await request.get(`/api/v1/games/${game.gameId}/seats`, { headers: owner }))).json();
    const ownerHold = ownerSeats.seats.find((item: { seatId: number }) => item.seatId === seat.seatId);
    expect(ownerHold.status).toBe("HELD");
    expect(ownerHold.heldByMe).toBe(true);
    expect(ownerHold.holdReservationId).toBe(reservationId);
    const peerSeats = await (await checked(await request.get(`/api/v1/games/${game.gameId}/seats`, { headers: recipient }))).json();
    const peerHold = peerSeats.seats.find((item: { seatId: number }) => item.seatId === seat.seatId);
    expect(peerHold.status).toBe("HELD");
    expect(peerHold.heldByMe).toBe(false);
    expect(peerHold.holdReservationId).toBeNull();
    const quote = await (await checked(await request.post("/api/v1/coupons/quote", {
      headers: owner, data: { reservationIds: [reservationId], ticketType: "ADULT", code, deliveryMethod: "MOBILE_QR" },
    }))).json();
    expect(quote.totalAmount).toBe(seat.price - 1000);
    const entry = await (await checked(await request.post("/api/v1/payments/entry/held/batch", {
      headers: owner, data: { gameId: game.gameId, items: [{ reservationId, seatId: seat.seatId, amount: quote.totalAmount,
        idempotencyKey: code, ticketType: "ADULT", promotionCode: code, deliveryMethod: "MOBILE_QR" }] },
    }))).json();
    paymentId = entry.payments[0].paymentRequestId;
    expect(entry.payments[0].reservationStatus).toBe("PAYMENT_PENDING");
    // The local-only sandbox action emits real outbox events; no PG order/approval is created.
    await checked(await request.post(`/api/v1/payments/${paymentId}/success`, { headers: owner }));
    await checked(await request.post(`/api/v1/payments/${paymentId}/success`, { headers: owner }));
    await expect.poll(async () => {
      const list = await (await checked(await request.get("/api/v1/tickets", { headers: owner }))).json();
      const ticket = list.tickets.find((t: { paymentRequestId: string }) => t.paymentRequestId === paymentId);
      ticketNumber = ticket?.ticketNumber;
      return ticket?.status;
    }, { timeout: 60_000, intervals: [500, 1000, 2000] }).toBe("ISSUED");
    const ticket = await (await checked(await request.get(ticketPath(), { headers: owner }))).json();
    expect(ticket.homeTeam).toBe(game.homeTeam);
    expect(ticket.seatId).toBe(seat.seatId);
    expect(ticket.qrToken).toBeTruthy();
    const bookedSeats = await (await checked(await request.get(`/api/v1/games/${game.gameId}/seats`, { headers: recipient }))).json();
    expect(bookedSeats.seats.find((item: { seatId: number }) => item.seatId === seat.seatId).status).toBe("BOOKED");
    expect(ticket.awayTeam).toBe(game.awayTeam);
    expect(ticket.priceSnapshot).toBe(quote.totalAmount);
    expect(ticket.promotionCode).toBe(code);
    const issued = await (await checked(await request.get("/api/v1/tickets", { headers: owner }))).json();
    expect(issued.tickets.filter((item: { paymentRequestId: string }) => item.paymentRequestId === paymentId)).toHaveLength(1);
    await expect.poll(async () => {
      const sagas = await (await checked(await request.get("/api/v1/admin/msa/sagas", { headers: auditor }))).json();
      return sagas.items.find((item: { paymentRequestId: string }) => item.paymentRequestId === paymentId)?.status;
    }, { timeout: 30_000 }).toBe("COMPLETED");
    await checked(await request.post(`${ticketPath()}/gift`, { headers: owner, data: { recipientEmail: "sim-gift-recipient@example.com", message: code } }));
    expect((await (await checked(await request.get(ticketPath(), { headers: owner }))).json()).qrToken).toBeTruthy();
    const accepted = await (await checked(await request.post(`${ticketPath()}/gift/accept`, { headers: recipient }))).json();
    transferred = true;
    expect(accepted.qrToken).toBeTruthy();
    expect(accepted.canReturnGift).toBe(true);
    expect((await request.get(ticketPath(), { headers: owner })).status()).toBe(404);
    const onward = await request.post(`${ticketPath()}/gift`, { headers: recipient, data: { recipientEmail: "sim-user@example.com" } });
    expect(onward.status()).toBe(409);
    await checked(await request.post(`${ticketPath()}/gift/return`, { headers: recipient }));
    transferred = false;
    expect((await (await checked(await request.get(ticketPath(), { headers: owner }))).json()).qrToken).toBeTruthy();
    const repeated = await request.post(`${ticketPath()}/gift`, { headers: owner, data: { recipientEmail: "sim-gift-recipient@example.com" } });
    expect(repeated.status()).toBe(409);
    await checked(await request.post(`/api/v1/payments/${paymentId}/cancel`, { headers: owner, data: { reason: code } }));
    await expect.poll(async () => {
      const wallet = await (await checked(await request.get("/api/v1/coupons", { headers: owner }))).json();
      return wallet.coupons.find((item: { coupon: { code: string } }) => item.coupon.code === code)?.status;
    }, { timeout: 60_000, intervals: [500, 1000, 2000] }).toBe("AVAILABLE");
    const releasedSeats = await (await checked(await request.get(`/api/v1/games/${game.gameId}/seats`, { headers: owner }))).json();
    expect(releasedSeats.seats.find((item: { seatId: number }) => item.seatId === seat.seatId).status).toBe("AVAILABLE");
    await expect.poll(async () => (await (await checked(await request.get(ticketPath(), { headers: owner }))).json()).status,
      { timeout: 30_000 }).toBe("CANCELLED");
    paymentId = undefined;
  } finally {
    if (transferred && ticketNumber) expect.soft((await request.post(`${ticketPath()}/gift/return`, { headers: recipient })).ok()).toBe(true);
    if (paymentId) expect.soft((await request.post(`/api/v1/payments/${paymentId}/cancel`, { headers: owner, data: { reason: `cleanup:${code}` } })).ok()).toBe(true);
    if (reservationId) {
      const released = await request.delete(`/api/v1/reservations/${reservationId}/hold`, { headers: owner });
      expect.soft([204, 404, 409]).toContain(released.status());
    }
    if (queueToken) await checked(await request.delete(`/api/v1/queue/session?gameId=${game.gameId}`, { headers: { ...owner, "X-Queue-Session": queueToken } }));
    if (couponId) await checked(await request.put(`/api/v1/admin/coupons/${couponId}`, { headers: admin, data: { ...campaign, active: false } }));
  }
});
