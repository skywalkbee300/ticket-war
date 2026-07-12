import { expect, test, type Page } from "@playwright/test";

const simulationPassword = process.env.PLAYWRIGHT_SIM_PASSWORD ?? "password";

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
});

test("user can log in and open ticket history", async ({ page }) => {
  await login(page, "sim-user@example.com");
  await page.goto("/tickets");
  await expect(page.getByRole("heading", { name: "내 티켓" })).toBeVisible();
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
    await login(page, "sim-browser@example.com");
    await page.goto("/sports");

    const simulationGame = page
      .getByRole("listitem")
      .filter({ hasText: "Simulation Bears vs Simulation Twins" });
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

    const holdButton = seatWindow.getByRole("button", { name: "결제하기 (1석)" });
    await expect(holdButton).toBeVisible();
    await holdButton.click();

    await expect(seatWindow.getByText(/선택하신 좌석이 선점되었습니다/)).toBeVisible();
    await seatWindow.getByRole("button", { name: "다음단계" }).click();
    await seatWindow.getByRole("button", { name: "결제하기", exact: true }).click();

    await expect(seatWindow).toHaveURL(/\/payments\/checkout\/sandbox/);
    await seatWindow.getByRole("button", { name: "결제 승인 (샌드박스)" }).click();

    await expect(seatWindow.getByRole("heading", { name: "예매 결과 확인" })).toBeVisible({
      timeout: 30_000,
    });
    await expect(seatWindow.getByRole("heading", { name: "예매가 완료되었습니다" })).toBeVisible();

    await seatWindow.getByRole("button", { name: "내 티켓 확인" }).first().click();
    await expect(seatWindow.getByRole("heading", { name: "내 티켓" })).toBeVisible();
  });
});
