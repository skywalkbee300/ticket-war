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

test("user can enter the real seat selection window", async ({ page, context }) => {
  test.skip(process.env.PLAYWRIGHT_RUN_BOOKING !== "true", "Run with the simulation booking seed.");
  await login(page, "sim-user@example.com");
  await page.goto("/sports");

  const seatButton = page.getByRole("button", { name: "좌석 선택" }).first();
  await expect(seatButton).toBeVisible();
  const popupPromise = context.waitForEvent("page");
  await seatButton.click();
  const seatWindow = await popupPromise;

  await expect(seatWindow.getByRole("heading", { name: "좌석 선택" })).toBeVisible({
    timeout: 30_000,
  });
  await expect(seatWindow.getByText(/좌석 선택 가능 시간/)).toBeVisible();
});
