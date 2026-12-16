export function resolveLoginDestination(state: unknown) {
  const value = state && typeof state === "object" ? state as Record<string, unknown> : {};
  const from = value.from;
  let to = "/";
  if (typeof from === "string" && from.startsWith("/") && !from.startsWith("//") && !/[\\\r\n]/.test(from)) {
    try {
      const url = new URL(from, "https://local.invalid");
      if (url.origin === "https://local.invalid" && !["/login", "/signup"].includes(url.pathname.replace(/\/$/, ""))) to = `${url.pathname}${url.search}${url.hash}`;
    } catch { /* Invalid return paths fall back to the home page. */ }
  }
  const id = value.bookingGameId;
  return { to, state: typeof id === "number" && Number.isSafeInteger(id) && id > 0 ? { bookingGameId: id } : null };
}
