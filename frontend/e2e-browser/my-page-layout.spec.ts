import { expect, test } from "@playwright/test";

test("my page prioritizes history and keeps account forms collapsed", async ({ page }, testInfo) => {
  await page.route("**/api/**", async route => {
    const path = new URL(route.request().url()).pathname;
    if (path === "/api/v1/auth/refresh") {
      await route.fulfill({ json: { accessToken: `test.${Buffer.from(JSON.stringify({ sub: "1", role: "USER" })).toString("base64url")}.test` } });
    } else if (path === "/api/v1/account/me") {
      await route.fulfill({ json: { userId: 1, email: "fan@example.com", displayName: "야구 팬", phoneNumber: "", role: "USER", status: "ACTIVE" } });
    } else if (path === "/api/v1/memberships/me") {
      await route.fulfill({ json: { memberships: [] } });
    } else if (path === "/api/v1/account/agreements") {
      await route.fulfill({ json: { agreements: [] } });
    } else {
      await route.fulfill({ json: { unreadCount: 3 } });
    }
  });
  await page.goto("/my");
  await expect(page.getByText("fan@example.com")).toBeVisible();
  const navigation = page.getByRole("navigation", { name: "내 이용 내역" });
  await expect(navigation.getByRole("link")).toHaveCount(6);
  await expect(navigation.getByRole("link", { name: "내 쿠폰" })).toBeVisible();
  await expect(page.getByLabel("표시 이름", { exact: true })).toBeHidden();
  await expect(page.getByRole("button", { name: "계정 비활성화", exact: true })).toBeHidden();
  await page.locator("summary").filter({ hasText: "개인정보 수정" }).click();
  await expect(page.getByLabel("표시 이름", { exact: true })).toBeVisible();
  await page.locator("summary").filter({ hasText: "개인정보 수정" }).click();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("my-page.png"), fullPage: true });
});
