type AuthChange = "SIGNED_IN" | "SIGNED_OUT";
const channelName = "ticket-war:auth-change";
const source = crypto.randomUUID();
interface AuthEvent { id: string; source: string; type: AuthChange }

function parseEvent(value: unknown): AuthEvent | null {
  if (!value || typeof value !== "object") return null;
  const event = value as Record<string, unknown>;
  return typeof event.id === "string" && typeof event.source === "string" && ["SIGNED_IN", "SIGNED_OUT"].includes(String(event.type))
    ? { id: event.id, source: event.source, type: event.type as AuthChange } : null;
}

export function publishAuthChange(type: AuthChange) {
  const event: AuthEvent = { id: crypto.randomUUID(), source, type };
  try {
    const channel = new BroadcastChannel(channelName);
    channel.postMessage(event);
    channel.close();
  } catch { /* Storage events cover browsers without BroadcastChannel. */ }
  try { localStorage.setItem(channelName, JSON.stringify(event)); }
  catch { /* No credentials are persisted; server validation remains authoritative. */ }
}

export function subscribeAuthChanges(onChange: (type: AuthChange) => void): () => void {
  const seen = new Set<string>();
  const receive = (value: unknown) => {
    const event = parseEvent(value);
    if (!event || event.source === source || seen.has(event.id)) return;
    seen.add(event.id);
    if (seen.size > 50) seen.delete(seen.values().next().value!);
    onChange(event.type);
  };
  const storage = (event: StorageEvent) => {
    if (event.key !== channelName || !event.newValue) return;
    try { receive(JSON.parse(event.newValue)); } catch { /* Ignore malformed signals. */ }
  };
  let channel: BroadcastChannel | null = null;
  try {
    channel = new BroadcastChannel(channelName);
    channel.onmessage = (event) => receive(event.data);
  } catch { /* Storage listener is sufficient as a fallback. */ }
  window.addEventListener("storage", storage);
  return () => { channel?.close(); window.removeEventListener("storage", storage); };
}
