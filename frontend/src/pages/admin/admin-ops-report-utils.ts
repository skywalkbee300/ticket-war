import type {
  AdminPgTransaction,
  BookingChannel,
  GameStatus,
  SeatGrade,
} from "@/features/admin-report/model/types";

export const GAME_STATUSES: Array<"" | GameStatus> = ["", "SCHEDULED", "POSTPONED", "CANCELED"];

const GAME_STATUS_LABEL: Record<GameStatus, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

export const SETTLEMENT_STATUS_LABEL: Record<string, string> = {
  OPEN: "정산 전",
  VALIDATION_REQUIRED: "검증 필요",
  CLOSED: "마감 완료",
  REOPENED: "재오픈",
};

export const SETTLEMENT_VALIDATION_LABEL: Record<string, string> = {
  PASS: "통과",
  WARNING: "주의",
  BLOCKED: "차단",
};

const CHANNEL_LABEL: Record<BookingChannel, string> = {
  ONLINE: "온라인",
  BOX_OFFICE: "현장",
  SEASON_TICKET: "시즌권",
  INVITATION: "초대권",
  ADMIN_HOLD: "운영 잠금",
  GROUP_BOOKING: "단체",
  RESALE: "취소표",
};

const GRADE_LABEL: Record<SeatGrade, string> = {
  VIP: "VIP",
  R: "R",
  S: "S",
  A: "A",
  B: "B",
};

function addDays(date: Date, days: number): Date {
  const nextDate = new Date(date);
  nextDate.setDate(nextDate.getDate() + days);
  return nextDate;
}

function toDateTimeLocalInputValue(date: Date): string {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 16);
}

export const DEFAULT_REPORT_FROM = toDateTimeLocalInputValue(addDays(new Date(), -30));
export const DEFAULT_REPORT_TO = toDateTimeLocalInputValue(addDays(new Date(), 90));

export function toIsoDateTime(value: string): string | undefined {
  if (!value) {
    return undefined;
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}

export function formatCurrency(value: number): string {
  return `${value.toLocaleString()}원`;
}

export function formatNumber(value: number): string {
  return value.toLocaleString();
}

export function formatDateTime(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString();
}

export function getStatusLabel(status: GameStatus): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

export function getChannelLabel(channel: BookingChannel): string {
  return CHANNEL_LABEL[channel] ?? channel;
}

export function getGradeLabel(grade: SeatGrade): string {
  return GRADE_LABEL[grade] ?? grade;
}

export function parseProviderTransactions(value: string): AdminPgTransaction[] {
  return value
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean)
    .filter((line) => !line.toLowerCase().startsWith("paymentrequestid"))
    .map((line) => {
      const [paymentRequestId, status, amount, providerTransactionId, paymentMethodType] = line
        .split(",")
        .map((cell) => cell.trim());
      return {
        paymentRequestId,
        status,
        amount: Number(amount),
        providerTransactionId: providerTransactionId || null,
        paymentMethodType: paymentMethodType || null,
      };
    })
    .filter((item) => item.paymentRequestId && item.status && Number.isFinite(item.amount));
}

export function downloadTextFile(filename: string, content: string) {
  const blob = new Blob([content], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = filename;
  anchor.click();
  URL.revokeObjectURL(url);
}
