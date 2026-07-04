import type { SeatItem } from "@/features/seat/model/types";

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

const SEAT_STATUS_LABEL: Record<string, string> = {
  AVAILABLE: "선택 가능",
  HELD: "선점 중",
  BOOKED: "예매 완료",
  BLOCKED: "판매 제외",
  RESERVED: "예약석",
  SEASON_LOCKED: "시즌권석",
  INVITATION_LOCKED: "초대권석",
  ADMIN_HELD: "운영 선점",
  GROUP_LOCKED: "단체 배정",
};

export function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

export function toSeatStatusLabel(status: string): string {
  return SEAT_STATUS_LABEL[status] ?? status;
}

export function seatColor(status: string, isMine: boolean): string {
  if (isMine) {
    return "bg-blue-300 text-blue-900";
  }

  switch (status) {
    case "HELD":
      return "bg-amber-200 text-amber-900";
    case "BOOKED":
      return "bg-red-300 text-red-900";
    case "BLOCKED":
    case "RESERVED":
    case "SEASON_LOCKED":
    case "INVITATION_LOCKED":
    case "ADMIN_HELD":
    case "GROUP_LOCKED":
      return "bg-slate-200 text-slate-700";
    default:
      return "bg-emerald-200 text-emerald-900";
  }
}

const GRADE_DOT_COLORS = [
  "bg-red-500",
  "bg-emerald-600",
  "bg-sky-600",
  "bg-pink-500",
  "bg-slate-600",
  "bg-teal-600",
  "bg-orange-500",
  "bg-violet-500",
  "bg-cyan-600",
  "bg-stone-700",
] as const;

export function gradeDotColor(grade: string): string {
  const hash = Array.from(grade).reduce((sum, char) => sum + char.charCodeAt(0), 0);
  return GRADE_DOT_COLORS[hash % GRADE_DOT_COLORS.length];
}

export function formatCurrency(value: number): string {
  return `${value.toLocaleString()}원`;
}

export function formatSeatLabel(seat: SeatItem): string {
  return `${seat.section}-${seat.rowLabel}-${seat.seatNumber}`;
}

export function toRemainingSeconds(holdExpiresAt: string | null): number {
  if (!holdExpiresAt) {
    return 0;
  }
  const diffMs = new Date(holdExpiresAt).getTime() - Date.now();
  if (Number.isNaN(diffMs) || diffMs <= 0) {
    return 0;
  }
  return Math.ceil(diffMs / 1000);
}

export function formatDuration(seconds: number): string {
  const normalized = Math.max(0, Math.floor(seconds));
  const minutes = Math.floor(normalized / 60);
  const remainingSeconds = normalized % 60;
  if (minutes <= 0) {
    return `${remainingSeconds}초`;
  }
  return `${minutes}분 ${remainingSeconds.toString().padStart(2, "0")}초`;
}
