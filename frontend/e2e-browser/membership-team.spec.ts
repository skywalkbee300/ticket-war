import { expect, test } from "@playwright/test";

test("season member can confirm a fixed seat and see it after reopening", async ({ page }) => {
  const fixedSeat = { homeTeam: "LG 트윈스", seasonYear: 2026, stadiumName: "잠실 야구장", section: "101구역", rowLabel: "A", seatNumber: 12 };
  let assigned = false;
  await page.route("**/api/**", async route => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/refresh") {
      await route.fulfill({ json: { accessToken: `test.${Buffer.from(JSON.stringify({ sub: "1", role: "USER" })).toString("base64url")}.test` } });
    } else if (path === "/api/v1/memberships/plans") {
      await route.fulfill({ json: { plans: [{ id: 1, code: "LG_SEASON_TICKET_MEMBERSHIP", teamCode: "LG", teamName: "LG 트윈스", name: "2026 LG 트윈스 시즌권", benefits: ["SEASON_TICKET_HOLDER"], price: 0, subscribed: true, seasonYear: 2026 }] } });
    } else if (path === "/api/v1/memberships/me") {
      await route.fulfill({ json: { memberships: [] } });
    } else if (path === "/api/v1/memberships/season-pass/fixed-seat") {
      if (route.request().method() === "POST") {
        expect(route.request().postDataJSON()).toEqual({ planCode: "LG_SEASON_TICKET_MEMBERSHIP", seatId: 101 });
        assigned = true;
        await route.fulfill({ json: { fixedSeat } });
      } else {
        await route.fulfill({ json: { stadiumName: "잠실 야구장", fixedSeat: assigned ? fixedSeat : null, seats: [{ seatId: 101, section: "101구역", rowLabel: "A", seatNumber: 12, available: true }] } });
      }
    } else {
      await route.fulfill({ json: { unreadCount: 0 } });
    }
  });
  await page.goto("/memberships?team=LG");
  await page.getByRole("button", { name: "시즌권 고정 좌석 확인·선택" }).click();
  await page.getByLabel("시즌권 구역").selectOption("101구역");
  await page.getByLabel("시즌권 좌석").selectOption("101");
  await page.getByRole("button", { name: "고정 좌석 확정" }).click();
  await expect(page.getByText(/고정 좌석을 확정했습니다/)).toBeVisible();
  await page.reload();
  await page.getByRole("button", { name: "시즌권 고정 좌석 확인·선택" }).click();
  await expect(page.getByText("잠실 야구장 · 101구역 · A열 12번")).toBeVisible();
  await expect(page.getByRole("button", { name: "고정 좌석 확정" })).toHaveCount(0);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
});

test("membership products require a club and retain it on reload", async ({ page }, testInfo) => {
  const teams = [["LG", "LG 트윈스"], ["DOOSAN", "두산 베어스"]];
  const plans = teams.flatMap(([teamCode, teamName], index) => ["PRESALE_BASIC", "SEASON_TICKET_MEMBERSHIP"].map((type, i) => ({
    id: index * 2 + i + 1, code: `${teamCode}_${type}`, teamCode, teamName,
    name: `2026 ${teamName} ${i ? "시즌권" : "선예매 멤버십"}`, description: "해당 구단 홈경기 전용",
    price: 0, durationDays: 365, active: true, benefits: [i ? "SEASON_TICKET_HOLDER" : "PRESALE"],
    subscribed: false, subscriptionEndsAt: null, seasonYear: 2026,
  })));
  await page.route("**/api/**", async route => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/refresh") await route.fulfill({ json: { accessToken: `test.${Buffer.from(JSON.stringify({ sub: "1", role: "USER" })).toString("base64url")}.test` } });
    else if (path === "/api/v1/memberships/plans") await route.fulfill({ json: { plans } });
    else if (path === "/api/v1/memberships/me") await route.fulfill({ json: { memberships: [] } });
    else await route.fulfill({ json: { unreadCount: 0 } });
  });
  await page.goto("/memberships");
  await expect(page.getByRole("button", { name: "LG 트윈스", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "가입하기", exact: true })).toHaveCount(0);
  await page.getByRole("button", { name: "LG 트윈스", exact: true }).click();
  await expect(page).toHaveURL(/team=LG/);
  await expect(page.getByText("2026 LG 트윈스 선예매 멤버십", { exact: true })).toBeVisible();
  await expect(page.getByText("2026 두산 베어스 선예매 멤버십", { exact: true })).toHaveCount(0);
  await page.reload();
  await expect(page.getByRole("button", { name: "LG 트윈스", exact: true })).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByRole("button", { name: "가입하기", exact: true })).toHaveCount(2);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("club-memberships.png"), fullPage: true });
});
