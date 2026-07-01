import { describe, expect, it } from "vitest";
import {
  DEFAULT_USER_PREFERENCES,
  loadUserPreferences,
  saveUserPreferences,
} from "./user-preferences";

function createMemoryStorage(): Storage {
  const map = new Map<string, string>();
  return {
    get length() {
      return map.size;
    },
    clear: () => map.clear(),
    getItem: (key: string) => map.get(key) ?? null,
    key: (index: number) => Array.from(map.keys())[index] ?? null,
    removeItem: (key: string) => {
      map.delete(key);
    },
    setItem: (key: string, value: string) => {
      map.set(key, value);
    },
  };
}

describe("user preferences", () => {
  it("returns defaults when storage is empty", () => {
    expect(loadUserPreferences(createMemoryStorage())).toEqual(DEFAULT_USER_PREFERENCES);
  });

  it("saves and loads user preferences", () => {
    const storage = createMemoryStorage();

    saveUserPreferences(
      {
        displayName: "두산팬",
        phoneNumber: "010-0000-0000",
        emailNotificationsEnabled: false,
        ticketReminderEnabled: true,
        resaleOfferEnabled: false,
      },
      storage
    );

    expect(loadUserPreferences(storage)).toEqual({
      displayName: "두산팬",
      phoneNumber: "010-0000-0000",
      emailNotificationsEnabled: false,
      ticketReminderEnabled: true,
      resaleOfferEnabled: false,
    });
  });
});
