import { expect, test, type Page } from "@playwright/test";

const simulationPassword = process.env.PLAYWRIGHT_SIM_PASSWORD ?? "password";

test("seat admission requirement renders the real hCaptcha widget", async ({ page }, testInfo) => {
  test.skip(process.env.PLAYWRIGHT_RUN_CAPTCHA !== "true", "Requires configured hCaptcha site key.");
  test.skip(testInfo.project.name !== "desktop-chromium", "Verify the external widget once.");
  await login(page, "sim-browser@example.com");
  const games = await (await page.request.get("/api/v1/games")).json();
  const game = games.games.find((item: { homeTeam: string; awayTeam: string; statusReason: string }) => item.homeTeam === "LG 트윈스" && item.awayTeam === "두산 베어스" && item.statusReason === "Local operations validation scenario");
  expect(game).toBeTruthy();
  // Force only the server requirement; the hCaptcha script and iframe remain real.
  await page.route("**/api/v1/queue/token", (route) => route.fulfill({
    status: 429,
    json: { status: 429, code: "CAPTCHA_REQUIRED", detail: "보안 인증이 필요합니다." },
  }));
  await page.goto(`/seat-window/games/${game.gameId}`);
  await expect(page.getByRole("heading", { name: "입장 전 보안 확인" })).toBeVisible();
  await expect(page.locator('iframe[src*="hcaptcha.com"]').first()).toBeVisible({ timeout: 30_000 });
});

test("seat checkout uses the original hold deadline and renders Toss widgets without charging", async ({
  page, context,
}, testInfo) => {
  test.skip(process.env.PLAYWRIGHT_RUN_TOSS !== "true", "Requires the local Toss simulation profile.");
  test.skip(testInfo.project.name !== "desktop-chromium", "Run the hold fixture once.");
  test.setTimeout(90_000);
  const loginResponse = page.waitForResponse((response) =>
    response.url().endsWith("/api/v1/auth/login") && response.request().method() === "POST");
  await login(page, "sim-browser@example.com");
  const { accessToken } = await (await loginResponse).json();
  const reservations: number[] = [];
  try {
    await page.goto("/sports");
    await expect(page.getByRole("button", { name: "LG 트윈스", exact: true })).toBeAttached();
    await page.getByRole("button", { name: "LG 트윈스", exact: true }).click();
    const game = page.getByRole("listitem").filter({ hasText: "LG 트윈스 vs 두산 베어스" });
    const popup = context.waitForEvent("page");
    await game.getByRole("button", { name: "좌석 선택" }).click();
    const seats = await popup;
    seats.setDefaultTimeout(15_000);
    await expect(seats.getByText("예매 전용 창", { exact: true })).toBeVisible();
    await expect(seats.getByRole("link", { name: "홈으로", exact: true })).toHaveCount(0);
    await seats.getByRole("button", { name: /구역 선택 .* 선택 가능 [1-9]/ }).first().click();
    await seats.locator('button[title*="선택 가능"]:not([disabled])').first().click();
    const holdResponse = seats.waitForResponse((response) =>
      response.url().endsWith("/api/v1/reservations/hold/batch") && response.request().method() === "POST");
    await seats.getByRole("button", { name: "다음 단계 (1석)" }).click();
    const hold = await holdResponse;
    expect(hold.ok()).toBeTruthy();
    for (const item of (await hold.json()).holds) reservations.push(item.reservationId);
    await expect(seats.getByRole("timer", { name: "결제 가능 시간" })).toBeVisible();
    await expect(seats.getByText("좌석 선택 가능 시간", { exact: true })).toHaveCount(0);
    const originalDeadline = await seats.evaluate(() => Object.entries(sessionStorage).find(([key]) => key.startsWith("ticket-war:payment-deadline:"))?.[1]);
    expect(originalDeadline).toBeTruthy();
    await seats.reload();
    await expect(seats.getByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeVisible();
    expect(await seats.evaluate(() => Object.entries(sessionStorage).find(([key]) => key.startsWith("ticket-war:payment-deadline:"))?.[1])).toBe(originalDeadline);
    await seats.screenshot({ path: testInfo.outputPath("discount-desktop.png"), fullPage: true });
    await seats.setViewportSize({ width: 390, height: 844 });
    expect(await seats.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    await seats.screenshot({ path: testInfo.outputPath("discount-mobile.png"), fullPage: true });
    await seats.setViewportSize({ width: 1100, height: 860 });
    await seats.getByLabel("권종", { exact: true }).selectOption("ADULT");
    await seats.getByRole("button", { name: "다음단계" }).click();
    await seats.getByLabel("티켓 수령 방식").selectOption("PAPER_PICKUP");
    await seats.reload();
    await expect(seats.getByRole("heading", { name: "수령 방법과 결제 확인" })).toBeVisible();
    await expect(seats.getByLabel("티켓 수령 방식")).toHaveValue("PAPER_PICKUP");
    await expect(seats.getByRole("combobox", { name: "결제수단", exact: true })).toHaveCount(0);
    await seats.getByRole("button", { name: "이전단계" }).click();
    await expect(seats.getByLabel("권종", { exact: true })).toHaveValue("ADULT");
    await seats.getByRole("button", { name: "다음단계" }).click();
    let prepareAttempts = 0;
    await seats.route("**/api/v1/payments/checkout/prepare", async (route) => {
      if (prepareAttempts++ === 0) {
        await route.fulfill({ status: 503, json: { detail: "테스트 결제창 준비 실패" } });
      } else {
        await route.continue();
      }
    });
    const firstEntryResponse = seats.waitForResponse((response) =>
      response.url().endsWith("/api/v1/payments/entry/held/batch") && response.request().method() === "POST");
    await seats.getByRole("button", { name: "결제창으로 이동", exact: true }).click();
    const firstPayments = await (await firstEntryResponse).json();
    await expect(seats.getByText("테스트 결제창 준비 실패", { exact: true })).toBeVisible();
    const originalEntry = (await firstEntryResponse).request().postDataJSON();
    const omittedOptions = await context.request.post("/api/v1/payments/entry/held/batch", {
      headers: { Authorization: `Bearer ${accessToken}` },
      data: { gameId: originalEntry.gameId, items: originalEntry.items.map((item: {
        reservationId: number; seatId: number; amount: number; idempotencyKey: string; promotionCode?: string;
      }) => ({ reservationId: item.reservationId, seatId: item.seatId, amount: item.amount,
        idempotencyKey: item.idempotencyKey, promotionCode: item.promotionCode })) },
    });
    expect(omittedOptions.ok()).toBeTruthy();
    expect((await omittedOptions.json()).payments[0].paymentRequestId).toBe(firstPayments.payments[0].paymentRequestId);
    await seats.getByLabel("티켓 수령 방식").selectOption("MOBILE_QR");
    const entryResponse = seats.waitForResponse((response) =>
      response.url().endsWith("/api/v1/payments/entry/held/batch") && response.request().method() === "POST");
    const originalContext = seats.waitForResponse((response) => response.url().endsWith("/api/v1/payments/checkout/toss/context") && response.request().method() === "POST" && response.ok());
    await seats.getByRole("button", { name: "결제창으로 이동", exact: true }).click();
    const entry = await entryResponse;
    expect(await entry.request().headerValue("X-Queue-Token")).toBeNull();
    expect(entry.ok()).toBeTruthy();
    expect((await entry.json()).payments[0].paymentRequestId).toBe(firstPayments.payments[0].paymentRequestId);
    const restoredHold = await context.request.get(`/api/v1/reservations/${reservations[0]}/hold`, {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    expect(restoredHold.ok()).toBeTruthy();
    const savedOptions = await restoredHold.json();
    expect(savedOptions.ticketType).toBe("ADULT");
    expect(savedOptions.deliveryMethod).toBe("MOBILE_QR");
    expect(Date.parse(savedOptions.holdExpiresAt)).toBe(Date.parse(originalDeadline!));
    await expect(seats.getByRole("heading", { name: "토스 테스트 결제" })).toBeVisible();
    await expect(seats.getByText("예매 전용 창", { exact: true })).toBeVisible();
    await expect(seats.getByRole("link", { name: "내 예매 상태 확인" })).toHaveCount(0);
    await expect(seats.getByRole("link", { name: "좌석 선택으로 돌아가기" })).toHaveAttribute("href", /\/seat-window\/games\/\d+\?reenter=1/);
    await expect(seats.getByRole("button", { name: "결제하기", exact: true })).toBeEnabled({ timeout: 45_000 });
    const originalOrder = await (await originalContext).json();
    const reentry = await context.request.post("/api/v1/payments/checkout/prepare", {
      headers: { Authorization: `Bearer ${accessToken}`, Origin: new URL(page.url()).origin },
      data: { gameId: entry.request().postDataJSON().gameId, paymentRequestIds: firstPayments.payments.map((payment: { paymentRequestId: string }) => payment.paymentRequestId), paymentMethodType: "CARD", paymentMethodLabel: "신용/체크카드" },
    });
    expect(reentry.ok()).toBeTruthy();
    const reenteredContext = seats.waitForResponse((response) => response.url().endsWith("/api/v1/payments/checkout/toss/context") && response.request().method() === "POST" && response.ok());
    await seats.goto((await reentry.json()).checkoutUrl);
    expect((await (await reenteredContext).json()).orderId).toBe(originalOrder.orderId);
    await expect(seats.getByRole("button", { name: "결제하기", exact: true })).toBeEnabled({ timeout: 45_000 });
    await seats.screenshot({ path: testInfo.outputPath("payment-desktop.png"), fullPage: true });
    await seats.reload();
    await expect(seats.getByText("예매 전용 창", { exact: true })).toBeVisible();
    await expect(seats.getByRole("button", { name: "결제하기", exact: true })).toBeEnabled({ timeout: 45_000 });
    seats.on("dialog", (dialog) => dialog.accept());
    const releaseResponse = seats.waitForResponse((response) =>
      response.url().endsWith(`/api/v1/reservations/${reservations[0]}/hold`) && response.request().method() === "DELETE");
    const closed = seats.waitForEvent("close");
    await seats.getByRole("button", { name: "예매 종료", exact: true }).click();
    expect((await releaseResponse).status()).toBe(204);
    await closed;
    reservations.length = 0;
    await expect(page).toHaveURL(/\/sports\?homeTeam=/);
  } finally {
    for (const id of reservations) {
      const released = await context.request.delete(`/api/v1/reservations/${id}/hold`, {
        headers: { Authorization: `Bearer ${accessToken}`, Origin: new URL(page.url()).origin },
      });
      expect(released.status()).toBe(204);
    }
  }
});

async function login(page: Page, email: string) {
  await page.goto("/login");
  await page.getByLabel("이메일").fill(email);
  await page.getByLabel("비밀번호").fill(simulationPassword);
  await page.getByRole("button", { name: "로그인", exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
}

test("public home and sports schedule are available without login", async ({ page }) => {
  await page.goto("/");
  await expect(page.getByRole("heading", { name: /예매/ }).first()).toBeVisible();

  await page.goto("/sports");
  await expect(page.getByRole("heading", { name: "스포츠" })).toBeVisible();
  await expect(page.getByText(/경기/).first()).toBeVisible();
  await expect(page.getByRole("group", { name: "홈팀 선택", exact: true })).toBeVisible();
  await expect(page.getByText("먼저 홈팀을 선택해 주세요.", { exact: false })).toBeVisible();
  await expect(page.locator(".match-list > li")).toHaveCount(0);
  const teamSelector = page.getByRole("button", { name: "LG 트윈스", exact: true });
  await expect(teamSelector).toBeAttached();
  await teamSelector.click();
  expect(new URL(page.url()).searchParams.get("homeTeam")).toBe("LG 트윈스");
  await page.reload();
  await expect(teamSelector).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByText(/LG 트윈스 홈 경기/)).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
});

test("user can log in and open ticket history", async ({ page }) => {
  await login(page, "sim-user@example.com");
  await page.goto("/tickets");
  await expect(page.getByRole("heading", { name: "내 티켓" })).toBeVisible();
});

test("membership plans and subscriptions use the same calendar season", async ({ page }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop-chromium", "Apply the free membership fixture once.");
  const loginResponse = page.waitForResponse((response) => response.url().endsWith("/api/v1/auth/login") && response.request().method() === "POST");
  await login(page, "sim-user@example.com");
  const { accessToken } = await (await loginResponse).json();
  const headers = { Authorization: `Bearer ${accessToken}`, Origin: new URL(page.url()).origin };
  const plansResponse = await page.request.get("/api/v1/memberships/plans", { headers });
  expect(plansResponse.ok()).toBeTruthy();
  const { plans } = await plansResponse.json();
  expect(plans).toHaveLength(20);
  for (const plan of plans) {
    expect(plan.teamCode).toBeTruthy();
    expect(plan.teamName).toBeTruthy();
    expect(plan.code).toMatch(new RegExp(`^${plan.teamCode}_(PRESALE_BASIC|SEASON_TICKET_MEMBERSHIP)$`));
    expect(Date.parse(plan.seasonStartsAt)).toBe(Date.parse(`${plan.seasonYear}-01-01T00:00:00+09:00`));
    expect(Date.parse(plan.seasonEndsAt)).toBe(Date.parse(`${plan.seasonYear + 1}-01-01T00:00:00+09:00`));
  }
  const season = plans.find((plan: { code: string }) => plan.code === "LG_PRESALE_BASIC");
  expect(season).toBeTruthy();
  const common = await page.request.post("/api/v1/memberships/subscriptions", { headers, data: { planCode: "PRESALE_BASIC" } });
  expect(common.status()).toBe(404);
  const retired = await page.request.post("/api/v1/memberships/subscriptions", { headers, data: { planCode: "EARLY_PRESALE_PREMIUM" } });
  expect(retired.status()).toBe(404);
  await page.goto("/memberships?team=LG");
  await expect(page.getByText(`${season.seasonYear} 시즌 · 1월 1일 ~ 12월 31일`, { exact: true }).first()).toBeVisible();
  await expect(page.getByText("선선예매 멤버십", { exact: true })).toHaveCount(0);
  await page.goto("/memberships/season-pass");
  await expect(page.getByLabel("시즌 연도")).toBeVisible();
});

test("auditor can open the protected audit console", async ({ page }) => {
  await login(page, "sim-auditor@example.com");
  await page.goto("/admin/audit-logs");
  await expect(page.getByRole("heading", { name: "운영 감사로그" })).toBeVisible();
});

test.describe("booking transaction", () => {
  test.describe.configure({ retries: 0 });

  test("user can book a seat and open the issued ticket in a real browser", async ({
    page,
    context,
  }, testInfo) => {
    test.skip(process.env.PLAYWRIGHT_RUN_BOOKING !== "true", "Run with the simulation booking seed.");
    test.skip(testInfo.project.name !== "desktop-chromium", "The booking fixture is consumed once.");
    test.setTimeout(120_000);
    const loginResponse = page.waitForResponse((response) =>
      response.url().endsWith("/api/v1/auth/login") && response.ok());
    await login(page, "sim-browser@example.com");
    const { accessToken } = await (await loginResponse).json();
    const headers = { Authorization: `Bearer ${accessToken}` };
    await page.goto("/sports");

    await expect(page.getByRole("button", { name: "LG 트윈스", exact: true })).toBeAttached();
    await page.getByRole("button", { name: "LG 트윈스", exact: true }).click();
    const simulationGame = page
      .getByRole("listitem")
      .filter({ hasText: "LG 트윈스 vs 두산 베어스" });
    await expect(simulationGame).toBeVisible();
    const seatButton = simulationGame.getByRole("button", { name: "좌석 선택" });
    await expect(seatButton).toBeVisible();
    const popupPromise = context.waitForEvent("page");
    await seatButton.click();
    const seatWindow = await popupPromise;

    await expect(seatWindow.getByRole("heading", { name: "좌석 선택" })).toBeVisible({
      timeout: 30_000,
    });
    await expect(seatWindow.getByText(/좌석 선택 가능 시간/)).toBeVisible();

    const sectionButton = seatWindow.getByRole("button", { name: /구역 선택 .* 선택 가능 [1-9]/ }).first();
    await expect(sectionButton).toBeVisible();
    await sectionButton.click();

    const availableSeat = seatWindow.locator('button[title*="선택 가능"]:not([disabled])').first();
    await expect(availableSeat).toBeVisible();
    await availableSeat.click();

    const holdButton = seatWindow.getByRole("button", { name: "다음 단계 (1석)" });
    await expect(holdButton).toBeVisible();
    await holdButton.click();

    await expect(seatWindow.getByText(/선택하신 좌석이 선점되었습니다/)).toBeVisible();
    await seatWindow.getByRole("button", { name: "다음단계" }).click();
    await seatWindow.getByRole("button", { name: "결제창으로 이동", exact: true }).click();

    await expect(seatWindow).toHaveURL(/\/payments\/checkout\/sandbox/);
    const completion = seatWindow.waitForResponse((response) =>
      response.url().endsWith("/api/v1/payments/checkout/complete") && response.request().method() === "POST");
    await seatWindow.getByRole("button", { name: "결제 승인 (샌드박스)" }).click();
    const response = await completion;
    expect(response.ok()).toBe(true);
    const result = await response.json();
    expect(result.checkoutResult).toBe("SUCCESS");
    expect(result.allApplied).toBe(true);
    expect(result.payments).toHaveLength(1);
    const paymentRequestId = result.payments[0].paymentRequestId;

    await expect(seatWindow.getByRole("heading", { name: "예매 결과 확인" })).toBeVisible({
      timeout: 30_000,
    });
    await expect(seatWindow.getByRole("heading", { name: /예매가 완료되었습니다|결제가 접수되었습니다/ })).toBeVisible();

    // The payment response precedes Kafka reservation confirmation and ticket issuance.
    let ticketNumber: string | undefined;
    await expect.poll(async () => {
      const tickets = await context.request.get("/api/v1/tickets", { headers });
      expect(tickets.ok()).toBe(true);
      const ticket = (await tickets.json()).tickets.find((item: { paymentRequestId: string }) =>
        item.paymentRequestId === paymentRequestId);
      ticketNumber = ticket?.ticketNumber;
      return ticket?.status;
    }, { timeout: 60_000 }).toBe("ISSUED");
    expect(ticketNumber).toBeTruthy();

    // Ticket navigation belongs to the main window, not the booking popup.
    await page.goto("/tickets");
    await expect(page.getByRole("heading", { name: "내 티켓" })).toBeVisible();
    await page.locator(`a[href="/tickets/${encodeURIComponent(ticketNumber!)}"]`).click();
    await expect(page.getByRole("img", { name: "모바일 입장 QR 코드" })).toBeVisible();
    await seatWindow.close();
  });
});
