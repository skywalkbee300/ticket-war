export function formatKoreaDateTime(
  value: string | number | Date | null | undefined,
  options: Intl.DateTimeFormatOptions = {},
  fallback = "-"
): string {
  if (value === null || value === undefined || value === "") return fallback;
  const date = value instanceof Date ? value : new Date(value);
  if (!Number.isFinite(date.getTime())) return fallback;
  return date.toLocaleString("ko-KR", { ...options, timeZone: "Asia/Seoul" });
}
