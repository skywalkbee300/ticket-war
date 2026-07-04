import type { TicketDeliveryMethod, TicketType } from "@/features/seat/model/types";

export type CheckoutPaymentMethodType = "CARD" | "EASY_PAY" | "BANK_TRANSFER";

export const DEFAULT_PAYMENT_METHOD_TYPE: CheckoutPaymentMethodType = "CARD";

export const TICKET_TYPE_OPTIONS: Array<{ value: TicketType; label: string }> = [
  { value: "ADULT", label: "성인" },
  { value: "YOUTH", label: "청소년" },
  { value: "CHILD", label: "어린이" },
  { value: "SENIOR", label: "경로" },
  { value: "DISABLED", label: "장애인" },
  { value: "MERIT", label: "국가유공자" },
];

export const DELIVERY_METHOD_OPTIONS: Array<{ value: TicketDeliveryMethod; label: string }> = [
  { value: "MOBILE_QR", label: "모바일 QR" },
  { value: "PAPER_PICKUP", label: "현장 종이 수령" },
];

export const PAYMENT_METHOD_LABELS: Record<CheckoutPaymentMethodType, string> = {
  CARD: "신용/체크카드",
  EASY_PAY: "간편결제",
  BANK_TRANSFER: "계좌이체",
};

export const PAYMENT_METHOD_OPTIONS: Array<{
  value: CheckoutPaymentMethodType;
  label: string;
}> = Object.entries(PAYMENT_METHOD_LABELS).map(([value, label]) => ({
  value: value as CheckoutPaymentMethodType,
  label,
}));
