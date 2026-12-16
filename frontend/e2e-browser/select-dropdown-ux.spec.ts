import { expect, test } from "@playwright/test";

test("single-select arrows have a consistent inset without replacing native keyboard interaction", async ({ page }, testInfo) => {
  await page.route("**/api/**", (route) => route.fulfill({ json: { games: [], contents: [], notices: [], unreadCount: 0 } }));
  await page.goto("/sports");
  await page.evaluate(() => {
    const fixture = document.createElement("main");
    fixture.className = "mx-auto max-w-xl space-y-6 bg-white p-6";
    fixture.innerHTML = `<h1 class="text-2xl font-bold">티켓종류, 할인, 매수 선택</h1>
      <label class="checkout-field">권종<select><option>성인</option><option>청소년</option></select></label>
      <label class="checkout-field">수령 방식<select><option>모바일 QR</option><option>현장 종이 수령</option></select></label>
      <label>목록 선택<select multiple size="3"><option>일반</option><option>기타</option></select></label>`;
    document.body.replaceChildren(fixture);
  });
  const ticketType = page.getByRole("combobox", { name: "권종" });
  const style = await ticketType.evaluate((element) => {
    const css = getComputedStyle(element);
    return { appearance: css.appearance, position: css.backgroundPosition, padding: parseFloat(css.paddingInlineEnd) };
  });
  expect(style.appearance).toBe("none");
  expect(style.position).toContain("16px");
  expect(style.padding).toBeGreaterThanOrEqual(44);
  await ticketType.focus();
  await ticketType.press("ArrowDown");
  await ticketType.press("Enter");
  await expect(ticketType).toHaveValue("청소년");
  expect(await page.getByRole("listbox").evaluate((element) => getComputedStyle(element).backgroundImage)).toBe("none");
  await page.screenshot({ path: testInfo.outputPath("select-arrow-spacing.png") });
});
