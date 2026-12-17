import { expect, test } from "@playwright/test";

test("guest logs in in the original window before opening a dedicated booking popup", async ({ page, context }) => {
  let authenticated = false;
  const start = new Date(Date.now() + 3 * 86400000).toISOString();
  const expiry = new Date(Date.now() + 600000).toISOString();
  const authResponse = { accessToken: `test.${Buffer.from(JSON.stringify({ sub: "1", role: "USER", email: "fan@example.com" })).toString("base64url")}.test`, tokenType: "Bearer", expiresIn: 3600 };
  await context.route("**/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/login") { authenticated = true; await route.fulfill({ json: authResponse }); }
    else if (path === "/api/v1/auth/refresh") await route.fulfill(authenticated ? { json: authResponse } : { status: 401, json: {} });
    else if (path === "/api/v1/games") await route.fulfill({ json: { games: [{ gameId: 1, homeTeam: "LG 트윈스", awayTeam: "두산 베어스", stadiumName: "잠실 야구장", startsAt: start, status: "SCHEDULED" }] } });
    else if (path.includes("contents")) await route.fulfill({ json: { contents: [] } });
    else if (path.includes("notices")) await route.fulfill({ json: { notices: [] } });
    else if (path === "/api/v1/games/1/seats") await route.fulfill({ json: { gameId: 1, seats: [], gameStatus: "SCHEDULED", cancellationDeadlineMinutesBeforeGame: 30 } });
    else if (path === "/api/v1/queue/token") await route.fulfill({ json: { gameId: 1, queueToken: "test-queue", expiresAt: expiry, queuePosition: 0, estimatedWaitSeconds: 0, activePermits: 1, maxConcurrentPermits: 300, tokenHeaderName: "X-Queue-Token" } });
    else if (path.includes("refundable")) await route.fulfill({ json: { payments: [] } });
    else await route.fulfill({ json: { unreadCount: 0 } });
  });
  await page.goto("/sports?homeTeam=LG%20트윈스");
  await page.getByRole("button", { name: "좌석 선택" }).click();
  await expect(page).toHaveURL(/\/login$/);
  expect(context.pages()).toHaveLength(1);
  await page.getByLabel("이메일", { exact: true }).fill("fan@example.com");
  await page.getByLabel("비밀번호", { exact: true }).fill("password");
  await page.getByRole("button", { name: "로그인", exact: true }).click();
  await expect(page).toHaveURL(/\/sports\?homeTeam=/);
  await expect(page.getByRole("status")).toContainText("로그인되었습니다");
  expect(context.pages()).toHaveLength(1);
  const popupEvent = page.waitForEvent("popup");
  await page.getByRole("button", { name: "좌석 선택" }).click();
  const popup = await popupEvent;
  await expect(popup).toHaveURL(/\/seat-window\/games\/1\?reenter=1/);
  await expect(popup.getByText("예매 전용 창", { exact: true })).toBeVisible();
  await expect(popup.getByRole("navigation", { name: "관람 도움말" })).toHaveCount(0);
  await expect(page).toHaveURL(/\/sports\?homeTeam=/);
  await popup.close();
});

test("team-first schedule stays compact and restores selection without backend dependencies", async ({ page }, testInfo) => {
  const start = new Date(Date.now() + 3 * 86400000).toISOString();
  const teams = ["두산 베어스", "키움 히어로즈", "LG 트윈스", "SSG 랜더스", "kt wiz", "삼성 라이온즈", "롯데 자이언츠", "KIA 타이거즈", "한화 이글스", "NC 다이노스"];
  const games = teams.map((homeTeam, index) => ({ gameId: index + 1, homeTeam, awayTeam: index === 0 ? "LG 트윈스" : "두산 베어스", stadiumName: "잠실", startsAt: start, status: "SCHEDULED" }));
  await page.route("**/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/games") await route.fulfill({ json: { games } });
    else if (path.includes("notices")) await route.fulfill({ json: { notices: [] } });
    else await route.fulfill({ status: 401, json: { message: "Not signed in" } });
  });
  await page.goto("/sports");
  await expect(page.locator(".eyebrow")).toHaveCount(0);
  await expect(page.getByText("MATCH SCHEDULE", { exact: true })).toHaveCount(0);
  await expect(page.getByText(/먼저 홈팀을 선택해 주세요/)).toBeVisible();
  const picker = page.locator(".team-picker");
  await expect(picker.getByRole("button")).toHaveCount(10);
  await expect.poll(() => picker.locator("img").evaluateAll((images) => images.every((image) => (image as HTMLImageElement).complete && (image as HTMLImageElement).naturalWidth > 0))).toBe(true);
  expect(await picker.evaluate((element) => element.scrollWidth <= element.clientWidth)).toBe(true);
  const columns = testInfo.project.name === "mobile-chromium" ? 2 : 5;
  expect(await picker.evaluate((element) => getComputedStyle(element).gridTemplateColumns.split(" ").length)).toBe(columns);
  const team = page.getByRole("button", { name: "두산 베어스", exact: true });
  await team.click();
  await expect(team).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByRole("heading", { name: "두산 베어스 vs LG 트윈스" })).toBeVisible();
  await expect(page.getByLabel("경기 검색")).toBeHidden();
  await page.getByRole("button", { name: "상세 조건 펼치기" }).click();
  await page.getByLabel("경기 검색").fill("없는 경기");
  await expect(page.getByText("선택한 상세 조건에 맞는 홈 경기가 없습니다.")).toBeVisible();
  await page.getByRole("button", { name: "키움 히어로즈", exact: true }).click();
  await expect(page.getByRole("heading", { name: "키움 히어로즈 vs 두산 베어스" })).toBeVisible();
  await page.reload();
  await expect(page.getByRole("button", { name: "키움 히어로즈", exact: true })).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByLabel("경기 검색")).toBeHidden();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  const heading = page.locator(".schedule-heading-copy h1");
  const description = page.locator(".schedule-heading-description");
  const summary = page.locator(".schedule-heading-summary");
  const headingBox = await heading.boundingBox();
  const descriptionBox = await description.boundingBox();
  const summaryBox = await summary.boundingBox();
  expect(headingBox && descriptionBox && summaryBox).toBeTruthy();
  expect(descriptionBox!.y - (headingBox!.y + headingBox!.height)).toBeGreaterThanOrEqual(12);
  if (testInfo.project.name === "mobile-chromium") {
    expect(summaryBox!.y - (descriptionBox!.y + descriptionBox!.height)).toBeGreaterThanOrEqual(24);
  } else {
    expect(summaryBox!.x - (descriptionBox!.x + descriptionBox!.width)).toBeGreaterThanOrEqual(32);
  }
  await page.evaluate(() => window.scrollTo(0, 0));
  await page.screenshot({ path: testInfo.outputPath("team-schedule.png"), fullPage: true, animations: "disabled" });
});
