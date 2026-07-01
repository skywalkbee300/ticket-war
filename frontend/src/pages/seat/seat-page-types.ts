export type PaymentAction = "ENTRY" | "REFUND" | null;

export type ConfirmDialogState = {
  title: string;
  description: string;
  confirmLabel: string;
};

export type QueueTokenState = {
  value: string;
  expiresAt: string;
  queuePosition: number;
  estimatedWaitSeconds: number;
};
