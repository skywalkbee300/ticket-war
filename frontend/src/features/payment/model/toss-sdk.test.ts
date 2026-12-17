import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const scriptSelector = 'script[src="https://js.tosspayments.com/v2/standard"]';

function sdkScript(): HTMLScriptElement {
  const script = document.head.querySelector<HTMLScriptElement>(scriptSelector);
  if (!script) throw new Error("Expected the Toss SDK script to be present");
  return script;
}

describe("loadTossSdk", () => {
  beforeEach(() => vi.resetModules());

  afterEach(() => {
    delete window.TossPayments;
    document.head.querySelectorAll(scriptSelector).forEach((script) => script.remove());
  });

  it("reuses the already loaded SDK without inserting another script", async () => {
    const { loadTossSdk } = await import("./toss-sdk");
    window.TossPayments = vi.fn();

    await expect(loadTossSdk()).resolves.toBe(window.TossPayments);
    expect(document.head.querySelector(scriptSelector)).toBeNull();
  });

  it("shares one script load across concurrent callers", async () => {
    const { loadTossSdk } = await import("./toss-sdk");
    const first = loadTossSdk();
    const second = loadTossSdk();
    expect(second).toBe(first);
    expect(document.head.querySelectorAll(scriptSelector)).toHaveLength(1);

    window.TossPayments = vi.fn();
    sdkScript().dispatchEvent(new Event("load"));
    await expect(first).resolves.toBe(window.TossPayments);
    await expect(second).resolves.toBe(window.TossPayments);
  });

  it("removes a failed script and allows a new load", async () => {
    const { loadTossSdk } = await import("./toss-sdk");
    const first = loadTossSdk();
    const failedScript = sdkScript();
    failedScript.dispatchEvent(new Event("error"));
    await expect(first).rejects.toThrow("토스 결제 서버 연결을 확인해 주세요.");
    expect(document.head.querySelector(scriptSelector)).toBeNull();

    const retry = loadTossSdk();
    expect(sdkScript()).not.toBe(failedScript);
    window.TossPayments = vi.fn();
    sdkScript().dispatchEvent(new Event("load"));
    await expect(retry).resolves.toBe(window.TossPayments);
  });

  it("does not treat script load as success when the SDK was not initialized", async () => {
    const { loadTossSdk } = await import("./toss-sdk");
    const pending = loadTossSdk();
    sdkScript().dispatchEvent(new Event("load"));

    await expect(pending).rejects.toThrow("토스 결제창을 불러오지 못했습니다.");
  });
});
