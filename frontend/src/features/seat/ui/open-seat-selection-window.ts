const SEAT_WINDOW_WIDTH = 1280;
const SEAT_WINDOW_HEIGHT = 860;

export function getSeatSelectionWindowPath(gameId: number): string {
  return `/seat-window/games/${gameId}`;
}

export function getSeatSelectionReentryWindowPath(gameId: number): string {
  return `${getSeatSelectionWindowPath(gameId)}?reenter=1`;
}

export function openSeatSelectionWindow(gameId: number): void {
  const path = getSeatSelectionReentryWindowPath(gameId);
  const left = Math.max(0, Math.round((window.screen.width - SEAT_WINDOW_WIDTH) / 2));
  const top = Math.max(0, Math.round((window.screen.height - SEAT_WINDOW_HEIGHT) / 2));
  const features = [
    `width=${SEAT_WINDOW_WIDTH}`,
    `height=${SEAT_WINDOW_HEIGHT}`,
    `left=${left}`,
    `top=${top}`,
    "resizable=yes",
    "scrollbars=yes",
  ].join(",");

  const openedWindow = window.open(path, `ticket-war-seat-${gameId}`, features);
  if (!openedWindow) {
    window.location.assign(path);
  }
}
