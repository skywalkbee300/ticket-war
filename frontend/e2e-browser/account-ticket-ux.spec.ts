import { expect, test } from "@playwright/test";

const auth = { accessToken: `test.${Buffer.from(JSON.stringify({ sub: "1", role: "USER" })).toString("base64url")}.test`, tokenType: "Bearer", expiresIn: 3600 };

test("login and logout synchronize between windows without persisting credentials", async ({ page, context }) => {
  let signedIn = true;
  await context.route("**/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/logout") { signedIn = false; await route.fulfill({ status: 204 }); }
    else if (path === "/api/v1/auth/login") { signedIn = true; await route.fulfill({ json: auth }); }
    else if (path === "/api/v1/auth/refresh") await route.fulfill(signedIn ? { json: auth } : { status: 401, json: {} });
    else if (path === "/api/v1/games") await route.fulfill({ json: { games: [] } });
    else if (path.includes("contents")) await route.fulfill({ json: { contents: [] } });
    else if (path.includes("notices")) await route.fulfill({ json: { notices: [] } });
    else await route.fulfill({ json: { unreadCount: 0 } });
  });
  await page.goto("/sports");
  const other = await context.newPage();
  await other.goto("/sports");
  await expect(page.getByRole("button", { name: "로그아웃", exact: true })).toBeVisible();
  await expect(other.getByRole("button", { name: "로그아웃", exact: true })).toBeVisible();
  await page.getByRole("button", { name: "로그아웃", exact: true }).click();
  await expect(other.getByRole("link", { name: "로그인", exact: true })).toBeVisible();
  await page.goto("/login");
  await page.getByLabel("이메일", { exact: true }).fill("fan@example.com");
  await page.getByLabel("비밀번호", { exact: true }).fill("password");
  await page.getByRole("button", { name: "로그인", exact: true }).click();
  await expect(other.getByRole("button", { name: "로그아웃", exact: true })).toBeVisible();
  const signal = await page.evaluate(() => JSON.parse(localStorage.getItem("ticket-war:auth-change") ?? "null"));
  expect(Object.keys(signal).sort()).toEqual(["id", "source", "type"]);
  await other.close();
});

test("tickets remain visible during refund outages and cancellation requires confirmation", async ({ page, context }, testInfo) => {
  let refundUnavailable = true;
  let cancelRequests = 0;
  const ticket = {
    ticketNumber: "demo-ticket", paymentRequestId: "demo-payment", gameId: 1,
    homeTeam: "LG 트윈스", awayTeam: "두산 베어스", stadiumName: "잠실 야구장",
    startsAt: new Date(Date.now() + 3 * 86400000).toISOString(), gameStatus: "SCHEDULED",
    section: "101구역", rowLabel: "A", seatNumber: 12, status: "ISSUED",
    giftStatus: "NONE", deliveryMethod: "MOBILE_QR", deliveryMethodLabel: "모바일 QR",
    deliveryMethodGuide: "모바일 QR로 입장합니다.", qrToken: "demo-entry-code", ticketType: "ADULT",
    priceSnapshot: 12000, bookingChannel: "ONLINE",
  };
  await context.route("**/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/refresh") await route.fulfill({ json: auth });
    else if (path === "/api/v1/tickets") await route.fulfill({ json: { tickets: [ticket] } });
    else if (path === "/api/v1/tickets/demo-ticket") await route.fulfill({ json: ticket });
    else if (path.includes("/payments/refundable")) await route.fulfill(refundUnavailable ? { status: 503, json: { message: "Unavailable" } } : { json: { payments: ticket.status === "ISSUED" ? [{ paymentRequestId: "demo-payment" }] : [] } });
    else if (path === "/api/v1/payments/demo-payment/cancel") {
      cancelRequests++;
      ticket.status = "CANCELLED";
      ticket.qrToken = "";
      await route.fulfill({ json: { paymentStatus: "CANCELLED" } });
    } else if (path.includes("contents")) await route.fulfill({ json: { contents: [] } });
    else if (path.includes("notices")) await route.fulfill({ json: { notices: [] } });
    else await route.fulfill({ json: { unreadCount: 0 } });
  });
  await page.goto("/tickets");
  await expect(page.getByRole("link", { name: "입장 QR 보기" })).toBeVisible();
  await expect(page.getByText(/환불 가능 여부를 확인하지 못했습니다/)).toBeVisible();
  await page.getByRole("link", { name: "입장 QR 보기" }).click();
  await expect(page.getByRole("heading", { name: "입장 티켓", exact: true })).toBeVisible();
  await expect(page.getByRole("img", { name: "모바일 입장 QR 코드" })).toBeVisible();
  await expect(page.getByRole("button", { name: "검표 코드 복사" })).toHaveCount(0);
  await page.goto("/tickets");
  await expect(page.getByText(/환불 가능 여부를 확인하지 못했습니다/)).toBeVisible();
  refundUnavailable = false;
  await page.getByRole("button", { name: "환불 가능 여부 다시 확인" }).click();
  await page.getByRole("button", { name: "취소/환불", exact: true }).click();
  const dialog = page.getByRole("dialog");
  await expect(dialog).toBeVisible();
  await expect(dialog.getByText("LG 트윈스 vs 두산 베어스")).toBeVisible();
  expect(cancelRequests).toBe(0);
  await page.screenshot({ path: testInfo.outputPath("refund-confirmation.png"), animations: "disabled" });
  await page.keyboard.press("Escape");
  await expect(dialog).toHaveCount(0);
  expect(cancelRequests).toBe(0);
  await page.getByRole("button", { name: "취소/환불", exact: true }).click();
  await dialog.getByRole("button", { name: "취소·환불 확정" }).click();
  await expect.poll(() => cancelRequests).toBe(1);
  await expect(page.getByText("취소됨", { exact: true })).toBeVisible();
});
