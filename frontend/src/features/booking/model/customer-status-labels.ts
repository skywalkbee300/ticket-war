function labelFor(labels: Record<string, string>, status: string | null | undefined): string {
  if (!status) return "-";
  return Object.hasOwn(labels, status) ? labels[status] : "상태 확인 필요";
}

const reservationLabels: Record<string, string> = {
  HOLDING: "선점 중",
  PAYMENT_PENDING: "결제 대기",
  CONFIRMED: "예매 확정",
  CANCELED: "예매 취소",
  CANCELLED: "예매 취소",
  REFUNDED: "환불 완료",
  EXPIRED: "선점 만료",
  FAILED: "예매 실패",
};

const paymentLabels: Record<string, string> = {
  READY: "결제 대기",
  PENDING: "결제 대기",
  SUCCESS: "결제 완료",
  FAIL: "결제 실패",
  FAILED: "결제 실패",
  TIMEOUT: "결제 시간 만료",
  CANCELED: "결제 취소",
  CANCELLED: "결제 취소",
  REFUNDED: "환불 완료",
};

const ticketLabels: Record<string, string> = {
  ISSUED: "발권 완료",
  CHECKED_IN: "입장 완료",
  CANCELED: "티켓 취소",
  CANCELLED: "티켓 취소",
};

export const reservationStatusLabel = (status: string | null | undefined) => labelFor(reservationLabels, status);
export const paymentStatusLabel = (status: string | null | undefined) => labelFor(paymentLabels, status);
export const ticketStatusLabel = (status: string | null | undefined) => labelFor(ticketLabels, status);
