import { expect, test } from "@playwright/test";

test("real gateway rejects forged identities and cross-account ticket/payment access", async ({ request }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop-chromium", "API permissions do not depend on viewport.");
  const forged = { "X-Authenticated-User-Id": "1", "X-Authenticated-User-Role": "SUPER_ADMIN" };
  expect((await request.get("/api/v1/tickets", { headers: forged })).status()).toBe(401);
  expect((await request.get("/internal/user-directory/resolve-by-email")).status()).toBe(404);
  const password = process.env.PLAYWRIGHT_SIM_PASSWORD ?? "password";
  const login = await request.post("/api/v1/auth/login", { data: { email: "sim-user@example.com", password } });
  expect(login.ok()).toBe(true);
  const owner = { Authorization: `Bearer ${(await login.json()).accessToken}` };
  expect((await request.get("/api/v1/admin/coupons", { headers: { ...forged, ...owner } })).status()).toBe(403);
  const withoutQueue = await request.post("/api/v1/reservations/hold/batch", {
    headers: { ...owner, ...forged, "X-Authenticated-Game-Id": "-1" },
    data: { gameId: -1, seatIds: [-1] },
  });
  expect(withoutQueue.status()).toBe(403);
  const list = await request.get("/api/v1/tickets", { headers: owner });
  expect(list.ok()).toBe(true);
  const ticket = (await list.json()).tickets.find((item: { paymentRequestId?: string }) => item.paymentRequestId);
  expect(ticket, "Seed a dedicated simulation ticket before running the permission smoke").toBeTruthy();
  const otherLogin = await request.post("/api/v1/auth/login", { data: { email: "sim-resale-user@example.com", password } });
  expect(otherLogin.ok()).toBe(true);
  const other = { Authorization: `Bearer ${(await otherLogin.json()).accessToken}` };
  expect((await request.get(`/api/v1/tickets/${ticket.ticketNumber}`, { headers: other })).status()).toBe(404);
  expect((await request.get(`/api/v1/payments/${ticket.paymentRequestId}/receipt`, { headers: other })).status()).toBe(404);
  // Forging a trusted upstream identity must not change the JWT-authenticated owner.
  expect((await request.get(`/api/v1/tickets/${ticket.ticketNumber}`, { headers: { ...forged, ...other } })).status()).toBe(404);
});
