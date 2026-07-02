export type GameStatus = "SCHEDULED" | "POSTPONED" | "CANCELED";

export type BookingChannel =
  | "ONLINE"
  | "BOX_OFFICE"
  | "SEASON_TICKET"
  | "INVITATION"
  | "ADMIN_HOLD"
  | "GROUP_BOOKING"
  | "RESALE";

export type SeatGrade = "VIP" | "R" | "S" | "A" | "B";

export interface AdminOpsReportSearchParams {
  from?: string;
  to?: string;
  status?: GameStatus | "";
}

export type SettlementStatus = "OPEN" | "VALIDATION_REQUIRED" | "CLOSED" | "REOPENED";
export type SettlementValidationStatus = "PASS" | "WARNING" | "BLOCKED";

export interface AdminOpsReportTotals {
  gameCount: number;
  soldTicketCount: number;
  cancelledTicketCount: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
}

export interface AdminOpsChannelReport {
  channel: BookingChannel;
  soldTicketCount: number;
  cancelledTicketCount: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
}

export interface AdminOpsSeatGradeReport {
  grade: SeatGrade;
  totalSeatCount: number;
  soldSeatCount: number;
  salesRate: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
}

export interface AdminOpsGameReport {
  gameId: number;
  homeTeam: string;
  awayTeam: string;
  stadiumName: string;
  startsAt: string;
  status: GameStatus;
  totalSeatCount: number;
  soldTicketCount: number;
  cancelledTicketCount: number;
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
  settlementStatus: SettlementStatus;
  settlementValidationStatus: SettlementValidationStatus;
  settlementClosedAt: string | null;
  channelReports: AdminOpsChannelReport[];
  seatGradeReports: AdminOpsSeatGradeReport[];
}

export interface AdminOpsReportResponse {
  from: string | null;
  to: string | null;
  gameStatus: GameStatus | null;
  totals: AdminOpsReportTotals;
  games: AdminOpsGameReport[];
}

export interface AdminOpsDashboardMoney {
  grossRevenue: number;
  refundAmount: number;
  netRevenue: number;
  successfulPaymentCount: number;
}

export interface AdminOpsDashboardQueue {
  activePermits: number;
  waitingPermits: number;
  availablePermits: number;
  maxConcurrentPermits: number;
}

export interface AdminOpsDashboardFailure {
  paymentFailureCount: number;
  paymentFailureRate: number;
  notificationFailureCount: number;
  pendingInquiryCount: number;
}

export interface AdminOpsDashboardOpenStatus {
  gameId: number;
  gameLabel: string;
  stadiumName: string;
  startsAt: string;
  gameStatus: string;
  openStatus: string;
}

export interface AdminOpsDashboardMetric {
  name: string;
  description: string;
  source: string;
}

export interface AdminOpsDashboardResponse {
  generatedAt: string;
  money: AdminOpsDashboardMoney;
  queue: AdminOpsDashboardQueue;
  failures: AdminOpsDashboardFailure;
  games: AdminOpsDashboardOpenStatus[];
  metrics: AdminOpsDashboardMetric[];
}

export interface AdminSettlementValidationIssue {
  severity: "BLOCKING" | "WARNING";
  code: string;
  message: string;
  count: number;
}

export interface AdminSettlementValidationResponse {
  gameId: number;
  validationStatus: SettlementValidationStatus;
  blockingIssueCount: number;
  warningIssueCount: number;
  issues: AdminSettlementValidationIssue[];
}

export interface AdminSettlementResponse {
  gameId: number;
  status: SettlementStatus;
  validationStatus: SettlementValidationStatus;
  blockingIssueCount: number;
  warningIssueCount: number;
  validationMessage: string | null;
  closedBy: number | null;
  closedAt: string | null;
  reopenedBy: number | null;
  reopenedAt: string | null;
  reason: string | null;
  updatedAt: string | null;
}

export interface AdminPgTransaction {
  paymentRequestId: string;
  providerTransactionId?: string | null;
  status: string;
  amount: number;
  occurredAt?: string | null;
  paymentMethodType?: string | null;
}

export interface AdminPaymentReconciliationRequest {
  gameId?: number | null;
  from?: string | null;
  to?: string | null;
  providerTransactions: AdminPgTransaction[];
}

export interface AdminPaymentReconciliationItem {
  paymentRequestId: string;
  providerTransactionId: string | null;
  result:
    | "MATCHED"
    | "MISSING_INTERNAL"
    | "MISSING_PROVIDER"
    | "AMOUNT_MISMATCH"
    | "STATUS_MISMATCH"
    | "DUPLICATE_PROVIDER"
    | "TRANSACTION_ID_MISMATCH"
    | "PAYMENT_METHOD_MISMATCH";
  internalStatus: string | null;
  providerStatus: string | null;
  internalAmount: number | null;
  providerAmount: number | null;
  internalPaymentMethodType: string | null;
  providerPaymentMethodType: string | null;
  message: string;
}

export interface AdminPaymentReconciliationSummary {
  matchedCount: number;
  missingInternalCount: number;
  missingProviderCount: number;
  amountMismatchCount: number;
  statusMismatchCount: number;
  duplicateProviderCount: number;
  transactionIdMismatchCount: number;
  paymentMethodMismatchCount: number;
  totalIssueCount: number;
}

export interface AdminPaymentReconciliationResponse {
  summary: AdminPaymentReconciliationSummary;
  items: AdminPaymentReconciliationItem[];
  csvContent: string;
}
