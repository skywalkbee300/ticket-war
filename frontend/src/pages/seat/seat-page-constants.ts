import type { TicketDeliveryMethod, TicketType } from "@/features/seat/model/types";

export const MAX_PROCESSED_EVENT_IDS = 500;
export const MAX_HOLD_COUNT = 2;
export const DEFAULT_TICKET_TYPE: TicketType = "ADULT";
export const DEFAULT_DELIVERY_METHOD: TicketDeliveryMethod = "MOBILE_QR";
