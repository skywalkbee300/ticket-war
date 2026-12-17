import { expect, test } from "@playwright/test";

test("coupon registration stays in checkout and receipt stage does not repeat PG payment selection", async ({ page }, testInfo) => {
  const deadline = new Date(Date.now() + 300000).toISOString();
  const auth = { accessToken: `test.${Buffer.from(JSON.stringify({ sub: "1", role: "USER" })).toString("base64url")}.test` };
  let registered = false;
  const coupon = { coupon: { id: 1, code: "WELCOME10", name: "환영 10% 할인", usagePolicy: "PUBLIC_ONCE_PER_USER", discountType: "PERCENT", discountValue: 10, gameId: null, ticketType: null, startsAt: null, endsAt: "2099-01-01T00:00:00Z", active: true }, status: "AVAILABLE", expiresAt: "2099-01-01T00:00:00Z" };
  await page.addInitScript(({ deadline }) => {
    sessionStorage.setItem("ticket-war:payment-deadline:1", deadline);
    sessionStorage.setItem("ticket-war:booking-window-game:holds:1", "[9001]");
    sessionStorage.setItem("ticket-war:checkout-draft:1", JSON.stringify({ deadline, ticketType: "ADULT", promotionCode: "", deliveryMethod: "MOBILE_QR", paymentMethodType: "CARD", step: "DISCOUNT" }));
  }, { deadline });
  await page.route("**/api/**", async route => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/refresh") await route.fulfill({ json: auth });
    else if (path === "/api/v1/coupons/register") { registered = true; await route.fulfill({ json: { coupons: [coupon] } }); }
    else if (path === "/api/v1/coupons") await route.fulfill({ json: { coupons: registered ? [coupon] : [] } });
    else if (path === "/api/v1/coupons/discount-policies") await route.fulfill({ json: { policies: [{ ticketType: "ADULT", percent: 0, requiresProof: false }, { ticketType: "DISABLED", percent: 50, requiresProof: true }] } });
    else if (path === "/api/v1/coupons/quote") await route.fulfill({ json: { items: [{ reservationId: 9001, amount: 5400 }], totalAmount: 5400, discountAmount: 6600, requiresProof: true } });
    else if (path === "/api/v1/reservations/9001/hold") await route.fulfill({ json: { reservationId: 9001, gameId: 1, seatId: 101, seatStatus: "HELD", holdExpiresAt: deadline, price: 12000, ticketType: "ADULT", deliveryMethod: "MOBILE_QR" } });
    else if (path === "/api/v1/games/1/seats") await route.fulfill({ json: { gameId: 1, gameStatus: "SCHEDULED", cancellationDeadlineMinutesBeforeGame: 30, seats: [{ seatId: 101, section: "101구역", rowLabel: "A", seatNumber: 8, grade: "R", price: 12000, status: "HELD", heldByMe: true, holdReservationId: 9001, holdExpiresAt: deadline }] } });
    else if (path.includes("refundable")) await route.fulfill({ json: { payments: [] } });
    else await route.fulfill({ json: { games: [], contents: [], notices: [], unreadCount: 0, activePermits: 1, maxConcurrentPermits: 300 } });
  });
  await page.goto("/seat-window/games/1?review=1");
  await page.getByRole("button", { name: "쿠폰 선택·등록" }).click();
  const dialog = page.getByRole("dialog", { name: "쿠폰 선택" });
  await expect(dialog.getByText(/보관 중인 쿠폰이 없습니다/)).toBeVisible();
  await dialog.getByLabel("쿠폰 번호 등록").fill("WELCOME10");
  await dialog.getByRole("button", { name: "등록", exact: true }).click();
  await dialog.getByRole("button", { name: "이 쿠폰 적용" }).click();
  await expect(dialog).toHaveCount(0);
  await page.getByLabel("권종", { exact: true }).selectOption("DISABLED");
  await expect(page.getByText(/온라인 자격 인증이 완료된 것은 아닙니다/)).toBeVisible();
  await page.getByRole("button", { name: "다음단계", exact: true }).click();
  await expect(page.getByLabel("티켓 수령 방식")).toHaveValue("PAPER_PICKUP");
  await expect(page.getByLabel("티켓 수령 방식")).toBeDisabled();
  await expect(page.getByRole("combobox", { name: "결제수단", exact: true })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "결제창으로 이동" })).toBeVisible();
  const summary = page.getByRole("complementary", { name: "예매 선택 요약" });
  await expect(summary).toContainText("WELCOME10");
  await expect(summary).not.toContainText("결제수단");
  await expect(summary).toContainText("5,400원");
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("coupon-receipt-summary.png"), fullPage: true });
});
