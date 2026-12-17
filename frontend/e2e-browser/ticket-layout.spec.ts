import { expect, test } from "@playwright/test";

test("tickets prioritize entry and disclose secondary details only on request", async ({ page }, testInfo) => {
  const ticket = {
    ticketNumber: "layout-ticket", paymentRequestId: "internal-payment-id", gameId: 1,
    homeTeam: "LG 트윈스", awayTeam: "두산 베어스", stadiumName: "잠실 야구장",
    startsAt: "2026-10-20T18:30:00+09:00", gameStatus: "SCHEDULED",
    section: "101구역", rowLabel: "A", seatNumber: 12, status: "ISSUED", giftStatus: "NONE",
    deliveryMethod: "MOBILE_QR", deliveryMethodLabel: "모바일 QR", deliveryMethodGuide: "모바일 QR로 입장합니다.",
    qrToken: "demo-entry-code", ticketType: "ADULT", priceSnapshot: 12000, bookingChannel: "ONLINE",
    issuedAt: "2026-10-19T10:00:00+09:00",
  };
  await page.route("**/api/**", async route => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/refresh") await route.fulfill({ json: { accessToken: `test.${Buffer.from(JSON.stringify({ sub: "1", role: "USER" })).toString("base64url")}.test` } });
    else if (path === "/api/v1/tickets") await route.fulfill({ json: { tickets: [ticket] } });
    else if (path.includes("refundable")) await route.fulfill({ json: { payments: [] } });
    else if (path.includes("layout-ticket")) await route.fulfill({ json: ticket });
    else await route.fulfill({ json: { unreadCount: 0, notices: [] } });
  });
  await page.goto("/tickets");
  await expect(page.getByText("LG 트윈스 vs 두산 베어스", { exact: true })).toBeVisible();
  await expect(page.getByText("티켓 번호: layout-ticket")).toBeHidden();
  await page.screenshot({ path: testInfo.outputPath("ticket-list.png"), fullPage: true });
  await page.getByRole("link", { name: "입장 QR 보기" }).click();
  await expect(page.getByRole("img", { name: "모바일 입장 QR 코드", exact: true })).toBeVisible();
  await expect(page.getByText("internal-payment-id", { exact: true })).toHaveCount(0);
  await expect(page.getByLabel("받는 사용자 이메일")).toBeHidden();
  await expect(page.getByText("layout-ticket", { exact: true })).toBeHidden();
  await page.getByRole("button", { name: "입장 모드", exact: true }).click();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
  await page.getByRole("button", { name: "입장 모드 닫기", exact: true }).click();
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: "instant" }));
  await page.screenshot({ path: testInfo.outputPath("ticket-detail.png"), fullPage: true });
  await page.locator("summary").filter({ hasText: "티켓 선물하기" }).click();
  await expect(page.getByLabel("받는 사용자 이메일")).toBeVisible();
  await page.locator("summary").filter({ hasText: "예매 상세" }).click();
  await expect(page.getByText("성인", { exact: true })).toBeVisible();
  ticket.gameStatus = "CANCELED";
  await page.reload();
  await expect(page.getByText(/취소된 경기입니다/)).toBeVisible();
  await expect(page.getByRole("img", { name: "모바일 입장 QR 코드", exact: true })).toHaveCount(0);
});
