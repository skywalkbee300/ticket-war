import { formatKoreaDateTime } from "@/shared/lib/korea-date";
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
  return formatKoreaDateTime(date);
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

export interface ProviderTransactionParseError {
  rowNumber: number;
  rawLine: string;
  reason: string;
}

export interface ProviderTransactionParseResult {
  transactions: AdminPgTransaction[];
  errors: ProviderTransactionParseError[];
  delimiter: "CSV" | "TSV";
}

const PROVIDER_TRANSACTION_HEADER_ALIASES: Record<string, keyof AdminPgTransaction> = {
  paymentrequestid: "paymentRequestId",
  payment_request_id: "paymentRequestId",
  paymentid: "paymentRequestId",
  payment_id: "paymentRequestId",
  merchantuid: "paymentRequestId",
  merchant_uid: "paymentRequestId",
  status: "status",
  providerstatus: "status",
  provider_status: "status",
  amount: "amount",
  paidamount: "amount",
  paid_amount: "amount",
  providertransactionid: "providerTransactionId",
  provider_transaction_id: "providerTransactionId",
  transactionid: "providerTransactionId",
  transaction_id: "providerTransactionId",
  pgtransactionid: "providerTransactionId",
  pg_transaction_id: "providerTransactionId",
  paymentmethodtype: "paymentMethodType",
  payment_method_type: "paymentMethodType",
  paymentmethod: "paymentMethodType",
  payment_method: "paymentMethodType",
  method: "paymentMethodType",
  occurredat: "occurredAt",
  occurred_at: "occurredAt",
  approvedat: "occurredAt",
  approved_at: "occurredAt",
};

const DEFAULT_PROVIDER_TRANSACTION_COLUMNS: Array<keyof AdminPgTransaction> = [
  "paymentRequestId",
  "status",
  "amount",
  "providerTransactionId",
  "paymentMethodType",
  "occurredAt",
];

export function parseProviderTransactionRows(value: string): ProviderTransactionParseResult {
  const lines = value
    .split(/\r?\n/)
    .map((line, index) => ({ line: line.trim(), rowNumber: index + 1 }))
    .filter(({ line }) => Boolean(line));
  const delimiter = detectProviderTransactionDelimiter(lines.map(({ line }) => line));
  const errors: ProviderTransactionParseError[] = [];
  if (lines.length === 0) {
    return { transactions: [], errors, delimiter: delimiter === "\t" ? "TSV" : "CSV" };
  }

  const firstColumns = splitDelimitedLine(lines[0].line, delimiter);
  const headerColumns = resolveProviderTransactionHeader(firstColumns);
  const hasHeader = headerColumns.some(Boolean);
  const columns = hasHeader ? headerColumns : DEFAULT_PROVIDER_TRANSACTION_COLUMNS;
  const rows = hasHeader ? lines.slice(1) : lines;

  const transactions = rows
    .map(({ line, rowNumber }) => {
      const cells = splitDelimitedLine(line, delimiter);
      const transaction: Partial<AdminPgTransaction> = {};
      columns.forEach((column, index) => {
        if (column) {
          assignProviderTransactionCell(transaction, column, cells[index] ?? "");
        }
      });

      if (!transaction.paymentRequestId) {
        errors.push({ rowNumber, rawLine: line, reason: "paymentRequestId가 비어 있습니다." });
        return null;
      }
      if (!transaction.status) {
        errors.push({ rowNumber, rawLine: line, reason: "status가 비어 있습니다." });
        return null;
      }
      if (typeof transaction.amount !== "number" || !Number.isFinite(transaction.amount)) {
        errors.push({ rowNumber, rawLine: line, reason: "amount가 숫자가 아닙니다." });
        return null;
      }

      return transaction as AdminPgTransaction;
    })
    .filter((item): item is AdminPgTransaction => item !== null);

  return { transactions, errors, delimiter: delimiter === "\t" ? "TSV" : "CSV" };
}

export function parseProviderTransactions(value: string): AdminPgTransaction[] {
  return parseProviderTransactionRows(value).transactions;
}

function detectProviderTransactionDelimiter(lines: string[]): "," | "\t" {
  const sample = lines.find(Boolean) ?? "";
  return sample.includes("\t") && sample.split("\t").length >= sample.split(",").length
    ? "\t"
    : ",";
}

function resolveProviderTransactionHeader(columns: string[]): Array<keyof AdminPgTransaction | null> {
  return columns.map((column) => {
    const normalized = column.replace(/[\s-]/g, "").toLowerCase();
    return PROVIDER_TRANSACTION_HEADER_ALIASES[normalized] ?? null;
  });
}

function assignProviderTransactionCell(
  transaction: Partial<AdminPgTransaction>,
  column: keyof AdminPgTransaction,
  rawValue: string
) {
  const value = rawValue.trim();
  if (column === "amount") {
    transaction.amount = Number(value.replace(/,/g, ""));
    return;
  }
  if (column === "providerTransactionId" || column === "paymentMethodType" || column === "occurredAt") {
    transaction[column] = value || null;
    return;
  }
  transaction[column] = value;
}

function splitDelimitedLine(line: string, delimiter: "," | "\t"): string[] {
  if (delimiter === "\t") {
    return line.split("\t").map((cell) => cell.trim());
  }

  const cells: string[] = [];
  let current = "";
  let quoted = false;
  for (let index = 0; index < line.length; index += 1) {
    const char = line[index];
    const nextChar = line[index + 1];
    if (char === "\"" && quoted && nextChar === "\"") {
      current += "\"";
      index += 1;
      continue;
    }
    if (char === "\"") {
      quoted = !quoted;
      continue;
    }
    if (char === "," && !quoted) {
      cells.push(current.trim());
      current = "";
      continue;
    }
    current += char;
  }
  cells.push(current.trim());
  return cells;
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
