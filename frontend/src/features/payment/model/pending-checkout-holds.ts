const STORAGE_KEY_PREFIX = "ticket-war:pending-checkout-holds:";

interface PendingCheckoutHoldsPayload {
  gameId: number;
  reservationIds: number[];
  storedAt: string;
}

function getStorageKey(gameId: number): string {
  return `${STORAGE_KEY_PREFIX}${gameId}`;
}

function readStorageItem(key: string): string | null {
  try {
    return window.sessionStorage.getItem(key);
  } catch {
    return null;
  }
}

function writeStorageItem(key: string, value: string): void {
  try {
    window.sessionStorage.setItem(key, value);
  } catch {
    // If storage is unavailable, server-side hold TTL still protects the reservation.
  }
}

function removeStorageItem(key: string): void {
  try {
    window.sessionStorage.removeItem(key);
  } catch {
    // Ignore storage cleanup failures.
  }
}

export function storePendingCheckoutHoldReservationIds(
  gameId: number,
  reservationIds: number[]
): void {
  if (!Number.isFinite(gameId) || gameId <= 0 || reservationIds.length === 0) {
    return;
  }

  const uniqueReservationIds = Array.from(new Set(reservationIds)).filter(
    (reservationId) => Number.isFinite(reservationId) && reservationId > 0
  );
  if (uniqueReservationIds.length === 0) {
    return;
  }

  const payload: PendingCheckoutHoldsPayload = {
    gameId,
    reservationIds: uniqueReservationIds,
    storedAt: new Date().toISOString(),
  };
  writeStorageItem(getStorageKey(gameId), JSON.stringify(payload));
}

export function clearPendingCheckoutHoldReservationIds(gameId: number): void {
  if (!Number.isFinite(gameId) || gameId <= 0) {
    return;
  }
  removeStorageItem(getStorageKey(gameId));
}

export function consumePendingCheckoutHoldReservationIds(gameId: number): number[] {
  const ids = readPendingCheckoutHoldReservationIds(gameId);
  clearPendingCheckoutHoldReservationIds(gameId);
  return ids;
}

export function readPendingCheckoutHoldReservationIds(gameId: number): number[] {
  if (!Number.isFinite(gameId) || gameId <= 0) {
    return [];
  }

  const storageKey = getStorageKey(gameId);
  const raw = readStorageItem(storageKey);
  if (!raw) {
    return [];
  }

  try {
    const parsed = JSON.parse(raw) as PendingCheckoutHoldsPayload;
    if (parsed.gameId !== gameId || !Array.isArray(parsed.reservationIds)) {
      return [];
    }
    return parsed.reservationIds.filter(
      (reservationId) => Number.isFinite(reservationId) && reservationId > 0
    );
  } catch {
    return [];
  }
}
