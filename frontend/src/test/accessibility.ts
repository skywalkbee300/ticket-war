import { expect } from "vitest";

function textFromIds(element: Element, ids: string): string {
  return ids
    .split(/\s+/)
    .map((id) => element.ownerDocument.getElementById(id)?.textContent?.trim() ?? "")
    .filter(Boolean)
    .join(" ");
}

function accessibleName(element: Element): string {
  const ariaLabel = element.getAttribute("aria-label")?.trim();
  if (ariaLabel) {
    return ariaLabel;
  }

  const ariaLabelledBy = element.getAttribute("aria-labelledby");
  if (ariaLabelledBy) {
    const labelledText = textFromIds(element, ariaLabelledBy).trim();
    if (labelledText) {
      return labelledText;
    }
  }

  if ("labels" in element) {
    const labels = (element as HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement).labels;
    const labelText = labels?.[0]?.textContent?.trim();
    if (labelText) {
      return labelText;
    }
  }

  const textContent = element.textContent?.trim();
  if (textContent) {
    return textContent;
  }

  return element.getAttribute("title")?.trim() ?? "";
}

export function expectNoBasicA11yViolations(container: HTMLElement) {
  const unnamedButtons = [...container.querySelectorAll("button")]
    .filter((element) => !element.disabled)
    .filter((element) => !accessibleName(element));
  expect(unnamedButtons.map((element) => element.outerHTML)).toEqual([]);

  const unnamedLinks = [...container.querySelectorAll("a")].filter(
    (element) => !accessibleName(element)
  );
  expect(unnamedLinks.map((element) => element.outerHTML)).toEqual([]);

  const unlabeledControls = [
    ...container.querySelectorAll("input:not([type='hidden']), select, textarea"),
  ].filter((element) => !accessibleName(element));
  expect(unlabeledControls.map((element) => element.outerHTML)).toEqual([]);

  const dialogsWithoutName = [...container.querySelectorAll("[role='dialog']")].filter(
    (element) => !accessibleName(element)
  );
  expect(dialogsWithoutName.map((element) => element.outerHTML)).toEqual([]);
}
