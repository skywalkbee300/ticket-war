import type { PaymentBatchResultResponse, PaymentResultResponse } from "@/features/payment/model/types";

export interface AdminForceReleaseRequest {
  reason: string;
}

export interface AdminForceReleaseResponse {
  adminId: number;
  reservationId: number;
  gameId: number;
  seatId: number;
  reservationStatus: string;
  seatStatus: string;
  reason: string;
  executedAt: string;
}

export interface AdminPaymentCancelRequest {
  reason: string;
}

export interface AdminPaymentBatchCancelRequest {
  paymentRequestIds: string[];
  reason: string;
}

export type AdminPaymentCancelResponse = PaymentResultResponse;
export type AdminPaymentBatchCancelResponse = PaymentBatchResultResponse;

export interface AdminAuditLogItem {
  id: number;
  actor: string;
  action: string;
  target: string;
  channel: string | null;
  scopeType: string | null;
  scopeId: string | null;
  reason: string | null;
  traceId: string | null;
  createdAt: string;
}

export interface AdminAuditLogListResponse {
  logs: AdminAuditLogItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminAuditLogSearchParams {
  from?: string;
  to?: string;
  action?: string;
  keyword?: string;
  page?: number;
  size?: number;
}

export interface KafkaFailedEventItem {
  serviceName: string;
  id: number;
  eventId: string;
  eventType: string;
  aggregateType: string | null;
  aggregateId: string | null;
  consumerName: string;
  status: string;
  traceId: string | null;
  errorMessage: string | null;
  failureCount: number;
  retryCount: number;
  lastFailedAt: string | null;
  lastRetriedAt: string | null;
  resolvedAt: string | null;
  updatedAt: string | null;
}

export interface KafkaServiceFailure {
  serviceName: string;
  reason: string;
}

export interface KafkaPartitionLag {
  topic: string;
  partition: number;
  committedOffset: number;
  latestOffset: number;
  lag: number;
}

export interface KafkaConsumerGroupLag {
  groupId: string;
  totalLag: number;
  partitions: KafkaPartitionLag[];
}

export interface KafkaConsumerLagSnapshot {
  enabled: boolean;
  available: boolean;
  groups: KafkaConsumerGroupLag[];
  error: string | null;
  observedAt: string;
}

export interface AdminMsaKafkaOpsOverview {
  failedEvents: KafkaFailedEventItem[];
  unavailableServices: KafkaServiceFailure[];
  consumerLag: KafkaConsumerLagSnapshot;
  observedAt: string;
}

export interface KafkaFailedEventRetryResponse {
  failedEventId: number;
  eventId: string;
  consumerName: string;
  status: string;
  processed: boolean;
  message: string;
}

export type PaymentSagaStatus =
  | "WAITING_RESERVATION"
  | "WAITING_TICKET"
  | "COMPLETED"
  | "COMPENSATING"
  | "COMPENSATED"
  | "MANUAL_REQUIRED";

export interface PaymentSagaItem {
  id: number;
  paymentRequestId: string;
  reservationId: number;
  userId: number;
  gameId: number;
  seatId: number;
  ticketNumber: string | null;
  status: PaymentSagaStatus;
  currentStep: string;
  lastEventId: string | null;
  lastEventType: string | null;
  failureService: string | null;
  failureReason: string | null;
  retryCount: number;
  compensationCount: number;
  startedAt: string;
  updatedAt: string;
  completedAt: string | null;
  compensatedAt: string | null;
}

export interface PaymentSagaListResponse {
  items: PaymentSagaItem[];
  observedAt: string;
}
