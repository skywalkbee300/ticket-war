export interface UserPreferences {
  displayName: string;
  phoneNumber: string;
  emailNotificationsEnabled: boolean;
  ticketReminderEnabled: boolean;
  resaleOfferEnabled: boolean;
}

const STORAGE_KEY = "ticket-war:user-preferences";

export const DEFAULT_USER_PREFERENCES: UserPreferences = {
  displayName: "",
  phoneNumber: "",
  emailNotificationsEnabled: true,
  ticketReminderEnabled: true,
  resaleOfferEnabled: true,
};

export function loadUserPreferences(storage: Storage = window.localStorage): UserPreferences {
  try {
    const raw = storage.getItem(STORAGE_KEY);
    if (!raw) {
      return DEFAULT_USER_PREFERENCES;
    }

    const parsed = JSON.parse(raw) as Partial<UserPreferences>;
    return {
      ...DEFAULT_USER_PREFERENCES,
      ...parsed,
    };
  } catch {
    return DEFAULT_USER_PREFERENCES;
  }
}

export function saveUserPreferences(
  preferences: UserPreferences,
  storage: Storage = window.localStorage
): void {
  storage.setItem(STORAGE_KEY, JSON.stringify(preferences));
}
