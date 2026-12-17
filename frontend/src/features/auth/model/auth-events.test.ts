import { afterEach, describe, expect, it, vi } from "vitest";
import { publishAuthChange, subscribeAuthChanges } from "./auth-events";

describe("auth change signals", () => {
  afterEach(() => { vi.unstubAllGlobals(); window.localStorage.clear(); });

  it("persists only a signal and ignores its own window and duplicate deliveries", () => {
    vi.stubGlobal("BroadcastChannel", undefined);
    const changed = vi.fn();
    const unsubscribe = subscribeAuthChanges(changed);
    publishAuthChange("SIGNED_IN");
    const stored = window.localStorage.getItem("ticket-war:auth-change")!;
    expect(Object.keys(JSON.parse(stored)).sort()).toEqual(["id", "source", "type"]);
    window.dispatchEvent(new StorageEvent("storage", { key: "ticket-war:auth-change", newValue: stored }));
    expect(changed).not.toHaveBeenCalled();
    const message = JSON.stringify({ id: "external-1", source: "other-window", type: "SIGNED_OUT" });
    for (let index = 0; index < 2; index++) window.dispatchEvent(new StorageEvent("storage", { key: "ticket-war:auth-change", newValue: message }));
    expect(changed).toHaveBeenCalledExactlyOnceWith("SIGNED_OUT");
    unsubscribe();
    window.dispatchEvent(new StorageEvent("storage", { key: "ticket-war:auth-change", newValue: JSON.stringify({ id: "external-2", source: "other-window", type: "SIGNED_IN" }) }));
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it("ignores malformed and unrelated storage events", () => {
    vi.stubGlobal("BroadcastChannel", undefined);
    const changed = vi.fn();
    const unsubscribe = subscribeAuthChanges(changed);
    for (const newValue of ["not-json", "null", '{"type":"SIGNED_IN"}', '{"id":"1","source":"other","type":"UNKNOWN"}']) window.dispatchEvent(new StorageEvent("storage", { key: "ticket-war:auth-change", newValue }));
    window.dispatchEvent(new StorageEvent("storage", { key: "unrelated", newValue: "{}" }));
    expect(changed).not.toHaveBeenCalled();
    unsubscribe();
  });
});
