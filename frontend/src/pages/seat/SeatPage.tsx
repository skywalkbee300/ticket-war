import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { quoteCoupon } from "@/features/coupon/api";
import { CaptchaChallenge } from "@/features/security/CaptchaChallenge";
import { Link, useLocation, useNavigate, useParams, useSearchParams } from "react-router";
import { isBookingWindow, trackBookingWindowHolds } from "@/features/seat/ui/booking-window";
import { readBookingWindowHolds, clearBookingWindowHolds } from "@/features/seat/ui/booking-window";
import { clearPaymentDeadline, readPaymentDeadline, storePaymentDeadline, usePaymentRemainingSeconds } from "@/features/payment/model/payment-deadline";
import { PaymentCountdown } from "@/features/payment/ui/PaymentCountdown";
import { readCheckoutDraft, storeCheckoutDraft, clearCheckoutDraft } from "@/features/payment/model/checkout-draft";
import {
  getRefundablePaymentsApi,
  paymentBatchCancelApi,
  paymentBatchEntryApi,
  paymentCheckoutPrepareApi,
} from "@/features/payment/api/payment-api";
import {
  consumeCheckoutResult,
  storeCheckoutSummary,
} from "@/features/payment/model/checkout-result-storage";
import {
  clearPendingCheckoutHoldReservationIds,
  consumePendingCheckoutHoldReservationIds,
  storePendingCheckoutHoldReservationIds,
} from "@/features/payment/model/pending-checkout-holds";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import type { PaymentCheckoutCompleteResponse } from "@/features/payment/model/types";
import {
  getQueueStatusApi,
  issueQueueTokenApi,
  releaseQueueSessionApi,
  releaseQueueSessionOnPageExitApi,
} from "@/features/queue/api/queue-api";
import { getSeatsApi, getOwnedHoldApi, holdSeatBatchApi, releaseHoldApi } from "@/features/seat/api/seat-api";
import {
  filterAndSortSeats,
  findAdjacentSeatRecommendations,
  getSelectedSeatSummary,
  groupSeatsBySectionRow,
} from "@/features/seat/model/seat-selection";
import type { SeatFilterState } from "@/features/seat/model/seat-selection";
import { useSeatEvents } from "@/features/seat/model/use-seat-events";
import type {
  SeatItem,
  SeatStatusEvent,
  TicketDeliveryMethod,
  TicketType,
} from "@/features/seat/model/types";
import { ApiError, getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";
import { AdjacentRecommendationsPanel } from "./components/AdjacentRecommendationsPanel";
import { SeatCheckoutReviewPanel } from "./components/SeatCheckoutReviewPanel";
import { CheckoutResultPanel } from "./components/CheckoutResultPanel";
import { SeatActionSummaryPanel } from "./components/SeatActionSummaryPanel";
import { SeatFilterPanel } from "./components/SeatFilterPanel";
import { SeatMapPanel } from "./components/SeatMapPanel";
import {
  DEFAULT_PAYMENT_METHOD_TYPE,
  type CheckoutPaymentMethodType,
} from "./seat-checkout-options";
import {
  formatDuration,
  formatSeatLabel,
  toGameStatusLabel,
  toRemainingSeconds,
} from "./seat-display";
import {
  DEFAULT_DELIVERY_METHOD,
  DEFAULT_TICKET_TYPE,
  MAX_HOLD_COUNT,
  MAX_PROCESSED_EVENT_IDS,
} from "./seat-page-constants";
import {
  getHoldErrorMessage,
  getPaymentErrorMessage,
  getReleaseErrorMessage,
  isQueueReentryRequiredError,
} from "./seat-page-errors";
import type { ConfirmDialogState, PaymentAction, QueueTokenState } from "./seat-page-types";
import { ContentGuidePanel } from "@/features/booking-ops/ui/ContentGuidePanel";
import { NoticeBanner } from "@/features/booking-ops/ui/NoticeBanner";

const SEAT_ROOM_SELECTION_SECONDS = 600;
const SEAT_ROOM_EXPIRES_AT_STORAGE_PREFIX = "ticket-war:seat-room-expires-at:";

function getSeatRoomExpiresAtStorageKey(gameId: number): string {
  return `${SEAT_ROOM_EXPIRES_AT_STORAGE_PREFIX}${gameId}`;
}

function readStoredSeatRoomExpiresAt(gameId: number): string | null {
  if (!Number.isFinite(gameId) || gameId <= 0) {
    return null;
  }
  try {
    return window.sessionStorage.getItem(getSeatRoomExpiresAtStorageKey(gameId));
  } catch {
    return null;
  }
}

function writeStoredSeatRoomExpiresAt(gameId: number, expiresAt: string): void {
  if (!Number.isFinite(gameId) || gameId <= 0) {
    return;
  }
  try {
    window.sessionStorage.setItem(getSeatRoomExpiresAtStorageKey(gameId), expiresAt);
  } catch {
    // Seat room TTL is still enforced by the server token if sessionStorage is unavailable.
  }
}

function clearStoredSeatRoomExpiresAt(gameId: number): void {
  if (!Number.isFinite(gameId) || gameId <= 0) {
    return;
  }
  try {
    window.sessionStorage.removeItem(getSeatRoomExpiresAtStorageKey(gameId));
  } catch {
    // Ignore storage cleanup failures.
  }
}

function isStoredSeatRoomExpired(gameId: number): boolean {
  const storedExpiresAt = readStoredSeatRoomExpiresAt(gameId);
  return storedExpiresAt !== null && toRemainingSeconds(storedExpiresAt) <= 0;
}

function resolveSeatRoomExpiresAt(gameId: number, serverExpiresAt: string): string {
  const storedExpiresAt = readStoredSeatRoomExpiresAt(gameId);
  if (!storedExpiresAt || toRemainingSeconds(storedExpiresAt) <= 0) {
    return serverExpiresAt;
  }

  const storedMs = Date.parse(storedExpiresAt);
  const serverMs = Date.parse(serverExpiresAt);
  if (Number.isNaN(storedMs) || Number.isNaN(serverMs)) {
    return serverExpiresAt;
  }
  return storedMs <= serverMs ? storedExpiresAt : serverExpiresAt;
}

function distributeCheckoutSummaryPrices(seats: SeatItem[], totalAmount: number): number[] {
  if (seats.length === 0) {
    return [];
  }

  const originalTotal = seats.reduce((sum, seat) => sum + seat.price, 0);
  if (totalAmount <= 0) {
    return seats.map(() => 0);
  }
  if (originalTotal <= 0) {
    const baseAmount = Math.floor(totalAmount / seats.length);
    const remainder = totalAmount - baseAmount * seats.length;
    return seats.map((_, index) => baseAmount + (index === seats.length - 1 ? remainder : 0));
  }

  let allocatedAmount = 0;
  return seats.map((seat, index) => {
    if (index === seats.length - 1) {
      return totalAmount - allocatedAmount;
    }
    const distributedAmount = Math.round((totalAmount * seat.price) / originalTotal);
    allocatedAmount += distributedAmount;
    return distributedAmount;
  });
}

export function SeatPage() {
  const { pathname } = useLocation();
  const dedicatedWindow = isBookingWindow(pathname);
  const { gameId } = useParams<{ gameId: string }>();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const parsedGameId = Number(gameId ?? "0");
  const forceSeatRoomReentry = searchParams.get("reenter") === "1";
  const [initialDraft] = useState(() => forceSeatRoomReentry ? null : readCheckoutDraft(parsedGameId));
  const resumeCheckoutReview = searchParams.get("review") === "1" && !forceSeatRoomReentry && initialDraft !== null;
  const [draftGameId, setDraftGameId] = useState(parsedGameId);
  const [paymentDeadline, setPaymentDeadline] = useState(() => forceSeatRoomReentry ? null : readPaymentDeadline(parsedGameId));
  const [checkoutActive, setCheckoutActive] = useState(() => !forceSeatRoomReentry && readPaymentDeadline(parsedGameId) !== null);
  const paymentRemainingSeconds = usePaymentRemainingSeconds(paymentDeadline);

  const [seats, setSeats] = useState<SeatItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [holdError, setHoldError] = useState<string | null>(null);
  const [holdNotice, setHoldNotice] = useState<string | null>(null);
  const [queueStatusError, setQueueStatusError] = useState<string | null>(null);
  const [refundDeadlineMinutes, setRefundDeadlineMinutes] = useState<number | null>(null);
  const [, setLastEvent] = useState("없음");
  const [captchaToken, setCaptchaToken] = useState<string>("");
  const [captchaRequired, setCaptchaRequired] = useState(false);
  const [queueStatus, setQueueStatus] = useState<{
    activePermits: number;
    maxConcurrentPermits: number;
    availablePermits: number;
    queuePosition: number;
    estimatedWaitSeconds: number;
  } | null>(null);
  const [queueTokenState, setQueueTokenState] = useState<QueueTokenState | null>(null);
  const [queueReentryRequired, setQueueReentryRequired] = useState(false);
  const [queueReentrying, setQueueReentrying] = useState(false);
  const [seatRoomReentryPending, setSeatRoomReentryPending] =
    useState(forceSeatRoomReentry);
  const [seatRoomReentryRevision, setSeatRoomReentryRevision] = useState(0);
  const [seatRoomExpired, setSeatRoomExpired] = useState(() =>
    forceSeatRoomReentry ? false : isStoredSeatRoomExpired(parsedGameId)
  );
  const [gameStatus, setGameStatus] = useState<string>("SCHEDULED");
  const [gameStatusReason, setGameStatusReason] = useState<string | null>(null);
  const [seatFilters, setSeatFilters] = useState<SeatFilterState>({
    section: "ALL",
    grade: "ALL",
    availableOnly: false,
    priceSort: "NONE",
    minPrice: "",
    maxPrice: "",
  });
  const [desiredAdjacentCount, setDesiredAdjacentCount] = useState(2);
  const [ticketType, setTicketType] = useState<TicketType>(initialDraft?.ticketType ?? DEFAULT_TICKET_TYPE);
  const [promotionCode, setPromotionCode] = useState(initialDraft?.promotionCode ?? "");
  const [deliveryMethod, setDeliveryMethod] =
    useState<TicketDeliveryMethod>(initialDraft?.deliveryMethod ?? DEFAULT_DELIVERY_METHOD);
  const [paymentMethodType, setPaymentMethodType] =
    useState<CheckoutPaymentMethodType>(initialDraft?.paymentMethodType ?? DEFAULT_PAYMENT_METHOD_TYPE);
  const [checkoutStep, setCheckoutStep] = useState<"DISCOUNT" | "DELIVERY">(initialDraft?.step ?? "DISCOUNT");

  const [activeHoldSeatId, setActiveHoldSeatId] = useState<number | null>(null);
  const [selectedSeatIds, setSelectedSeatIds] = useState<number[]>([]);
  const [batchHolding, setBatchHolding] = useState(false);
  const [cancellingHoldSeatId, setCancellingHoldSeatId] = useState<number | null>(null);
  const [, setClockTick] = useState(0);

  const [refundablePaymentRequests, setRefundablePaymentRequests] = useState<
    Array<{ seatId: number; paymentRequestId: string }>
  >([]);
  const [paymentAction, setPaymentAction] = useState<PaymentAction>(null);
  const [confirmDialog, setConfirmDialog] = useState<ConfirmDialogState | null>(null);
  const [checkoutResultNotice, setCheckoutResultNotice] =
    useState<PaymentCheckoutCompleteResponse | null>(null);

  const myHeldSeatIdsRef = useRef<Set<number>>(new Set());
  const processedEventIdsRef = useRef<Set<string>>(new Set());
  const processedEventQueueRef = useRef<string[]>([]);
  const seatLastEventMsRef = useRef<Map<number, number>>(new Map());
  const parsedGameIdRef = useRef(parsedGameId);
  const isSeatRoomAdmittedRef = useRef(false);
  const queueSessionReleasedRef = useRef(false);
  const latestQueueTokenRef = useRef<string | undefined>(undefined);

  const loadSeats = useCallback(async () => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      setError("유효하지 않은 경기 ID입니다.");
      return;
    }
    try {
      const [seatResponse, refundableResponse] = await Promise.all([
        getSeatsApi(parsedGameId),
        getRefundablePaymentsApi(parsedGameId),
      ]);

      const ownedHolds = readPaymentDeadline(parsedGameId)
        ? (await Promise.all(readBookingWindowHolds(parsedGameId).map(async (id) => {
          try { return await getOwnedHoldApi(id); }
          catch (exception) {
            if (exception instanceof ApiError && (exception.status === 404 || exception.status === 409)) return null;
            throw exception;
          }
        }))).filter((hold) => hold !== null) : [];
      if (ownedHolds.length > 0) {
        const serverDeadline = ownedHolds.map((hold) => hold.holdExpiresAt)
          .sort((a, b) => Date.parse(a) - Date.parse(b))[0];
        storePaymentDeadline(parsedGameId, serverDeadline);
        setPaymentDeadline(serverDeadline);
      }
      setSeats(seatResponse.seats.map((seat) => {
        const hold = ownedHolds.find((item) => item.seatId === seat.seatId);
        return hold ? { ...seat, heldByMe: true, status: hold.seatStatus, holdReservationId: hold.reservationId,
          holdExpiresAt: hold.holdExpiresAt, price: hold.price ?? seat.price, ticketType: hold.ticketType,
          deliveryMethod: hold.deliveryMethod } : seat;
      }));
      setRefundDeadlineMinutes(seatResponse.cancellationDeadlineMinutesBeforeGame ?? null);
      setGameStatus(seatResponse.gameStatus ?? "SCHEDULED");
      setGameStatusReason(seatResponse.gameStatusReason ?? null);
      setRefundablePaymentRequests(
        refundableResponse.payments.map((payment) => ({
          seatId: payment.seatId,
          paymentRequestId: payment.paymentRequestId,
        }))
      );
      setError(null);
    } catch (err) {
      setError(getApiErrorMessage(err, "좌석 목록 조회 중 오류가 발생했습니다."));
    }
  }, [parsedGameId]);

  useEffect(() => {
    if (!forceSeatRoomReentry && readPaymentDeadline(parsedGameId)) void loadSeats();
  }, [forceSeatRoomReentry, loadSeats, parsedGameId]);

  const normalizedCaptchaToken = useMemo(() => {
    const token = captchaToken.trim();
    return token.length > 0 ? token : undefined;
  }, [captchaToken]);

  const normalizedPromotionCode = useMemo(() => {
    const code = promotionCode.trim().toUpperCase();
    return code.length > 0 ? code : null;
  }, [promotionCode]);

  const applyQueueTokenSnapshot = useCallback(
    (snapshot: {
      activePermits: number;
      maxConcurrentPermits: number;
      queuePosition: number;
      estimatedWaitSeconds: number;
    }) => {
      setQueueStatus({
        activePermits: snapshot.activePermits,
        maxConcurrentPermits: snapshot.maxConcurrentPermits,
        availablePermits: Math.max(0, snapshot.maxConcurrentPermits - snapshot.activePermits),
        queuePosition: snapshot.queuePosition,
        estimatedWaitSeconds: snapshot.estimatedWaitSeconds,
      });
    },
    []
  );

  const loadQueueStatus = useCallback(async () => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      return;
    }
    try {
      const status = await getQueueStatusApi(parsedGameId);
      setQueueStatus({
        activePermits: status.activePermits,
        maxConcurrentPermits: status.maxConcurrentPermits,
        availablePermits: status.availablePermits,
        queuePosition: status.queuePosition,
        estimatedWaitSeconds: status.estimatedWaitSeconds,
      });
      setQueueStatusError(null);
    } catch (err) {
      setQueueStatusError(getApiErrorMessage(err, "대기열 상태를 불러오지 못했습니다."));
    }
  }, [parsedGameId]);

  const releaseQueueSessionOnce = useCallback(async () => {
    const currentGameId = parsedGameIdRef.current;
    if (
      !Number.isFinite(currentGameId) ||
      currentGameId <= 0 ||
      !isSeatRoomAdmittedRef.current ||
      queueSessionReleasedRef.current
    ) {
      return;
    }

    queueSessionReleasedRef.current = true;
    const expectedToken = latestQueueTokenRef.current;
    const release = expectedToken
      ? releaseQueueSessionApi(currentGameId, expectedToken)
      : releaseQueueSessionApi(currentGameId);
    await release.catch(() => {
      if (expectedToken) releaseQueueSessionOnPageExitApi(currentGameId, expectedToken);
      else releaseQueueSessionOnPageExitApi(currentGameId);
    });
  }, []);

  const releaseQueueSessionOnExit = useCallback(() => {
    const currentGameId = parsedGameIdRef.current;
    if (
      !Number.isFinite(currentGameId) ||
      currentGameId <= 0 ||
      !isSeatRoomAdmittedRef.current ||
      queueSessionReleasedRef.current
    ) {
      return;
    }

    queueSessionReleasedRef.current = true;
    if (latestQueueTokenRef.current) {
      releaseQueueSessionOnPageExitApi(currentGameId, latestQueueTokenRef.current);
    }
    else releaseQueueSessionOnPageExitApi(currentGameId);
  }, []);

  useEffect(() => {
    if (!forceSeatRoomReentry || !Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      setSeatRoomReentryPending(false);
      return;
    }

    let cancelled = false;
    setSeatRoomReentryPending(true);
    setSeatRoomExpired(false);
    latestQueueTokenRef.current = undefined;
    setQueueTokenState(null);
    setQueueReentryRequired(false);
    setQueueStatusError(null);
    setHoldError(null);
    setHoldNotice(null);
    setSelectedSeatIds([]);
    setCheckoutStep("DISCOUNT");
    setActiveHoldSeatId(null);
    setSeats([]);
    clearPaymentDeadline(parsedGameId);
    clearCheckoutDraft(parsedGameId);
    setPaymentDeadline(null);
    setCheckoutActive(false);
    setRefundablePaymentRequests([]);
    clearStoredSeatRoomExpiresAt(parsedGameId);

    queueSessionReleasedRef.current = true;
    void releaseQueueSessionApi(parsedGameId)
      .catch(() => {
        releaseQueueSessionOnPageExitApi(parsedGameId);
      })
      .finally(() => {
        if (cancelled) {
          return;
        }

        queueSessionReleasedRef.current = false;
        setSeatRoomReentryPending(false);
        setSeatRoomReentryRevision((revision) => revision + 1);
        void navigate({ search: "" }, { replace: true });
      });

    return () => {
      cancelled = true;
    };
  }, [forceSeatRoomReentry, navigate, parsedGameId]);

  const requestQueueToken = useCallback(
    async () => {
      if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
        throw new Error("유효하지 않은 경기 ID입니다.");
      }
      if (isStoredSeatRoomExpired(parsedGameId)) {
        setSeatRoomExpired(true);
        setQueueTokenState(null);
        setQueueReentryRequired(false);
        throw new ApiError(410, "좌석 선택 시간이 만료되었습니다.", {
          code: "SEAT_ROOM_EXPIRED",
        });
      }

      let queue;
      try {
        queue = await issueQueueTokenApi(
          { gameId: parsedGameId },
          { captchaToken: normalizedCaptchaToken }
        );
        setCaptchaRequired(false);
      } catch (err) {
        if (err instanceof ApiError && err.code?.startsWith("CAPTCHA_")) {
          setCaptchaRequired(true);
          setCaptchaToken("");
        }
        throw err;
      }
      const expiresAt =
        queue.queuePosition === 0
          ? resolveSeatRoomExpiresAt(parsedGameId, queue.expiresAt)
          : queue.expiresAt;
      if (queue.queuePosition === 0) {
        writeStoredSeatRoomExpiresAt(parsedGameId, expiresAt);
        setSeatRoomExpired(false);
      }

      latestQueueTokenRef.current = queue.queueToken;
      setQueueTokenState({
        value: queue.queueToken,
        expiresAt,
        queuePosition: queue.queuePosition,
        estimatedWaitSeconds: queue.estimatedWaitSeconds,
      });
      setQueueReentryRequired(false);
      setQueueStatusError(null);
      applyQueueTokenSnapshot({
        activePermits: queue.activePermits,
        maxConcurrentPermits: queue.maxConcurrentPermits,
        queuePosition: queue.queuePosition,
        estimatedWaitSeconds: queue.estimatedWaitSeconds,
      });
      return { queueToken: queue.queueToken, queuePosition: queue.queuePosition };
    },
    [applyQueueTokenSnapshot, normalizedCaptchaToken, parsedGameId]
  );

  const issueQueueToken = useCallback(
    async (forceReissue = false) => {
      if (!forceReissue && queueTokenState && toRemainingSeconds(queueTokenState.expiresAt) > 0) {
        return {
          queueToken: queueTokenState.value,
          queuePosition: queueTokenState.queuePosition,
        };
      }

      return requestQueueToken();
    },
    [queueTokenState, requestQueueToken]
  );

  const handleQueueReentry = useCallback(async () => {
    if (queueReentrying || seatRoomExpired) {
      return;
    }
    setQueueReentrying(true);
    setHoldError(null);
    try {
      const queue = await issueQueueToken(true);
      if (queue.queuePosition === 0) {
        await loadSeats();
      }
      await loadQueueStatus();
    } catch (err) {
      setHoldError(getHoldErrorMessage(err));
      if (isQueueReentryRequiredError(err)) {
        setQueueReentryRequired(true);
      }
    } finally {
      setQueueReentrying(false);
    }
  }, [issueQueueToken, loadQueueStatus, loadSeats, queueReentrying, seatRoomExpired]);

  const myHeldSeats = useMemo(
    () =>
      seats
        .filter((seat) => seat.heldByMe && seat.status === "HELD")
        .sort((a, b) => a.seatNumber - b.seatNumber),
    [seats]
  );

  const activeHoldSeat = useMemo(() => {
    if (myHeldSeats.length === 0) {
      return null;
    }
    if (activeHoldSeatId === null) {
      return myHeldSeats[0];
    }
    return myHeldSeats.find((seat) => seat.seatId === activeHoldSeatId) ?? myHeldSeats[0];
  }, [activeHoldSeatId, myHeldSeats]);

  const queueTokenRemainingSeconds = queueTokenState
    ? toRemainingSeconds(queueTokenState.expiresAt)
    : 0;
  const isSeatRoomAdmitted =
    queueTokenState !== null && queueTokenState.queuePosition === 0 && queueTokenRemainingSeconds > 0;
  const isWaitingForSeatRoom =
    queueTokenState !== null && queueTokenState.queuePosition > 0 && queueTokenRemainingSeconds > 0;
  const displayedSeatRoomRemainingSeconds = Math.min(
    Math.max(queueTokenRemainingSeconds, 0),
    SEAT_ROOM_SELECTION_SECONDS
  );
  const isGameCanceled = gameStatus === "CANCELED";
  const maxSelectableSeatCount = Math.max(0, MAX_HOLD_COUNT - myHeldSeats.length);

  useEffect(() => {
    if (seatRoomExpired || !queueReentryRequired || queueReentrying || isGameCanceled) {
      return;
    }

    const timer = window.setTimeout(() => {
      void handleQueueReentry();
    }, 1000);

    return () => {
      window.clearTimeout(timer);
    };
  }, [handleQueueReentry, isGameCanceled, queueReentryRequired, queueReentrying, seatRoomExpired]);

  useEffect(() => {
    parsedGameIdRef.current = parsedGameId;
    isSeatRoomAdmittedRef.current = isSeatRoomAdmitted;
  }, [isSeatRoomAdmitted, parsedGameId]);

  useEffect(() => {
    if (isSeatRoomAdmitted) {
      queueSessionReleasedRef.current = false;
    }
  }, [isSeatRoomAdmitted, queueTokenState?.value]);

  const filteredSeats = useMemo(
    () => filterAndSortSeats(seats, seatFilters),
    [seatFilters, seats]
  );
  const selectedSeatSummary = useMemo(
    () => getSelectedSeatSummary(seats, selectedSeatIds),
    [seats, selectedSeatIds]
  );
  const selectedSeatIdSet = useMemo(() => new Set(selectedSeatIds), [selectedSeatIds]);
  const adjacentRecommendations = useMemo(
    () => {
      if (seatFilters.section === "ALL") {
        return [];
      }
      return findAdjacentSeatRecommendations(
        filteredSeats,
        maxSelectableSeatCount > 0 ? Math.min(desiredAdjacentCount, maxSelectableSeatCount) : 0,
        selectedSeatIdSet
      );
    },
    [desiredAdjacentCount, filteredSeats, maxSelectableSeatCount, seatFilters.section, selectedSeatIdSet]
  );
  const sectionSummaries = useMemo(
    () => {
      const sections = Array.from(new Set(seats.map((seat) => seat.section))).sort();
      return sections
        .map((section) => {
          const sectionSeats = seats.filter((seat) => seat.section === section);
          const prices = sectionSeats.map((seat) => seat.price);
          return {
            section,
            total: sectionSeats.length,
            available: sectionSeats.filter((seat) => seat.status === "AVAILABLE" && !seat.heldByMe)
              .length,
            minPrice: prices.length > 0 ? Math.min(...prices) : 0,
            maxPrice: prices.length > 0 ? Math.max(...prices) : 0,
          };
        })
        .filter((summary) => summary.total > 0)
        .sort((a, b) => {
          if (a.available !== b.available) {
            return b.available - a.available;
          }
          return a.section.localeCompare(b.section);
        });
    },
    [seats]
  );

  useEffect(() => {
    const nextHeldSeatIds = new Set(myHeldSeats.map((seat) => seat.seatId));
    myHeldSeatIdsRef.current = nextHeldSeatIds;

    if (myHeldSeats.length === 0) {
      setActiveHoldSeatId(null);
      return;
    }

    if (activeHoldSeatId === null || !nextHeldSeatIds.has(activeHoldSeatId)) {
      setActiveHoldSeatId(myHeldSeats[0].seatId);
    }
  }, [activeHoldSeatId, myHeldSeats]);

  useEffect(() => {
    if (myHeldSeats.length === 0 && !queueTokenState) {
      return;
    }
    const timer = window.setInterval(() => {
      setClockTick((prev) => prev + 1);
    }, 1000);

    return () => {
      window.clearInterval(timer);
    };
  }, [myHeldSeats.length, queueTokenState]);

  useEffect(() => {
    if (!queueTokenState || checkoutActive) {
      return;
    }
    if (queueTokenRemainingSeconds > 0) {
      return;
    }

    if (queueTokenState.queuePosition === 0) {
      setSeatRoomExpired(true);
      setQueueTokenState(null);
      setQueueReentryRequired(false);
      releaseQueueSessionOnExit();
      return;
    }

    setQueueTokenState(null);
    setQueueReentryRequired(true);
  }, [queueTokenRemainingSeconds, queueTokenState, releaseQueueSessionOnExit, checkoutActive]);

  useEffect(() => {
    setSelectedSeatIds((prev) => {
      const selectableSeatIds = new Set(
        seats.filter((seat) => !seat.heldByMe && seat.status === "AVAILABLE").map((seat) => seat.seatId)
      );
      const next = prev
        .filter((seatId) => selectableSeatIds.has(seatId))
        .slice(0, maxSelectableSeatCount);
      if (next.length === prev.length && next.every((seatId, index) => seatId === prev[index])) {
        return prev;
      }
      return next;
    });
  }, [maxSelectableSeatCount, seats]);

  useEffect(() => {
    setDesiredAdjacentCount((prev) => Math.min(Math.max(1, prev), Math.max(1, maxSelectableSeatCount)));
  }, [maxSelectableSeatCount]);

  useEffect(() => {
    if (resumeCheckoutReview) return;
    const pendingReservationIds = consumePendingCheckoutHoldReservationIds(parsedGameId);
    if (pendingReservationIds.length === 0) {
      return;
    }

    setHoldNotice("결제창에서 좌석 선택 화면으로 돌아와 선점 좌석을 해제하고 있습니다.");
    void Promise.allSettled(
      pendingReservationIds.map((reservationId) => releaseHoldApi(reservationId))
    ).then((results) => {
      const failedCount = results.filter((result) => result.status === "rejected").length;
      if (failedCount > 0) {
        setHoldError("일부 선점 좌석을 자동 해제하지 못했습니다. 좌석 상태를 새로 확인해 주세요.");
      } else {
        setHoldNotice("결제창에서 돌아와 선점 좌석을 해제했습니다.");
      }
      void loadSeats();
    });
  }, [loadSeats, parsedGameId, resumeCheckoutReview]);

  const releaseHoldBySeat = useCallback(
    async (targetSeat: SeatItem) => {
      if (targetSeat.holdReservationId === null) {
        setHoldError("해제할 예약 정보를 찾지 못했습니다. 좌석을 새로고침해 주세요.");
        return;
      }
      if (
        cancellingHoldSeatId !== null ||
        batchHolding ||
        paymentAction !== null
      ) {
        return;
      }

      setHoldError(null);
      setHoldNotice(null);
      setCancellingHoldSeatId(targetSeat.seatId);

      try {
        await releaseHoldApi(targetSeat.holdReservationId);

        setSeats((prev) =>
          prev.map((seat) =>
            seat.seatId === targetSeat.seatId
              ? {
                  ...seat,
                  status: "AVAILABLE",
                  heldByMe: false,
                  holdReservationId: null,
                  holdExpiresAt: null,
                }
              : seat
          )
        );
        setHoldNotice(`좌석 ${targetSeat.seatId}번 선점을 해제했습니다.`);
        void loadSeats();
      } catch (err) {
        setHoldError(getReleaseErrorMessage(err));
      } finally {
        setCancellingHoldSeatId(null);
      }
    },
    [
      batchHolding,
      cancellingHoldSeatId,
      loadSeats,
      paymentAction,
    ]
  );

  const handleSeatClick = useCallback(
    async (seat: SeatItem) => {
      if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
        return;
      }
      if (
        batchHolding ||
        cancellingHoldSeatId !== null ||
        paymentAction !== null ||
        !isSeatRoomAdmitted
      ) {
        if (!isSeatRoomAdmitted) {
          setHoldError("좌석 선택방 입장 후 좌석을 선택할 수 있습니다.");
        }
        return;
      }

      if (isGameCanceled) {
        setHoldError("취소된 경기는 좌석을 선택할 수 없습니다.");
        return;
      }

      if (seat.heldByMe && seat.status === "HELD") {
        await releaseHoldBySeat(seat);
        return;
      }

      if (seat.status !== "AVAILABLE") {
        setHoldError("선택할 수 없는 좌석입니다.");
        return;
      }

      setSelectedSeatIds((prev) => {
        if (prev.includes(seat.seatId)) {
          return prev.filter((seatId) => seatId !== seat.seatId);
        }

        const maxSelectable = Math.max(0, MAX_HOLD_COUNT - myHeldSeats.length);
        if (prev.length >= maxSelectable) {
          setHoldError(`최대 ${MAX_HOLD_COUNT}개 좌석까지만 선점할 수 있습니다.`);
          return prev;
        }
        setHoldError(null);
        return [...prev, seat.seatId];
      });
    },
    [
      batchHolding,
      cancellingHoldSeatId,
      myHeldSeats.length,
      parsedGameId,
      paymentAction,
      releaseHoldBySeat,
      isSeatRoomAdmitted,
      isGameCanceled,
    ]
  );

  const updateSeatFilter = useCallback(
    (key: keyof SeatFilterState, value: string | boolean) => {
      setSeatFilters((prev) => ({
        ...prev,
        [key]: value,
      }));
    },
    []
  );

  const selectRecommendedSeats = useCallback(
    (recommendedSeats: SeatItem[]) => {
      if (!isSeatRoomAdmitted || isGameCanceled || recommendedSeats.length > maxSelectableSeatCount) {
        return;
      }
      setHoldError(null);
      setSelectedSeatIds(recommendedSeats.map((seat) => seat.seatId));
    },
    [isGameCanceled, isSeatRoomAdmitted, maxSelectableSeatCount]
  );

  const enterCheckoutWithSeats = useCallback(async (
    checkoutSeats: SeatItem[],
    options: { rethrowOnError?: boolean } = {}
  ) => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      return;
    }

    if (
      checkoutSeats.length === 0 ||
      cancellingHoldSeatId !== null ||
      batchHolding ||
      paymentAction !== null ||
      queueReentrying
    ) {
      return;
    }

    if (isGameCanceled) {
      setHoldError("취소된 경기는 결제창으로 이동할 수 없습니다.");
      return;
    }

    setHoldError(null);
    setHoldNotice(null);
    setPaymentAction("ENTRY");

    try {
      if (paymentRemainingSeconds !== null && paymentRemainingSeconds <= 0) {
        throw new ApiError(409, "결제 가능 시간이 만료되었습니다.");
      }
      const invalidHoldSeat = checkoutSeats.find((seat) => seat.holdReservationId === null);
      if (invalidHoldSeat) {
        throw new Error(`좌석 ${invalidHoldSeat.seatId}번의 선점 정보가 없어 결제를 진행할 수 없습니다.`);
      }

      const quote = ticketType !== "ADULT" || normalizedPromotionCode
        ? await quoteCoupon({ reservationIds: checkoutSeats.map(seat=>seat.holdReservationId!), ticketType, code: normalizedPromotionCode, deliveryMethod }) : null;
      if(quote && (quote.items.length!==checkoutSeats.length || checkoutSeats.some(seat=>{
        const amount=quote.items.find(item=>item.reservationId===seat.holdReservationId)?.amount;
        return amount===undefined || !Number.isSafeInteger(amount) || amount<=0;
      }))) throw new Error("할인 금액을 확인하지 못했습니다. 쿠폰과 좌석을 다시 확인해 주세요.");
      const response = await paymentBatchEntryApi({
        gameId: parsedGameId,
        items: checkoutSeats.map((seat) => ({
          seatId: seat.seatId,
          amount: quote?.items.find(item=>item.reservationId===seat.holdReservationId)?.amount ?? seat.price,
          idempotencyKey: `checkout-${parsedGameId}-${seat.holdReservationId}-${seat.seatId}`,
          reservationId: seat.holdReservationId ?? undefined,
          ticketType,
          promotionCode: normalizedPromotionCode,
          deliveryMethod,
        })),
      });
      storePendingCheckoutHoldReservationIds(
        parsedGameId,
        response.payments.map((entry) => entry.reservationId)
      );
      const prepareResponse = await paymentCheckoutPrepareApi({
        gameId: parsedGameId,
        paymentRequestIds: response.payments.map((entry) => entry.paymentRequestId),
      });
      const summarySeatPrices = distributeCheckoutSummaryPrices(
        checkoutSeats,
        prepareResponse.totalAmount
      );

      storeCheckoutSummary({
        gameId: parsedGameId,
        provider: prepareResponse.provider,
        checkoutExpiresAt: prepareResponse.expiresAt,
        paymentRequestCount: prepareResponse.paymentRequestCount,
        totalAmount: prepareResponse.totalAmount,
        refundDeadlineMinutes,
        seats: checkoutSeats.map((seat, index) => ({
          seatId: seat.seatId,
          label: formatSeatLabel(seat),
          price: summarySeatPrices[index] ?? seat.price,
          ticketType,
          deliveryMethod,
          promotionCode: normalizedPromotionCode,
        })),
        storedAt: new Date().toISOString(),
      });

      await releaseQueueSessionOnce();
      clearStoredSeatRoomExpiresAt(parsedGameId);
      setQueueTokenState(null);
      setQueueReentryRequired(false);

      const checkoutUrl = prepareResponse.checkoutUrl;

      if (/^https?:\/\//i.test(checkoutUrl)) {
        window.location.assign(checkoutUrl);
        return;
      }

      await navigate(checkoutUrl);
    } catch (err) {
      clearPendingCheckoutHoldReservationIds(parsedGameId);
      setHoldError(getPaymentErrorMessage(err));
      if (isQueueReentryRequiredError(err)) {
        setQueueReentryRequired(true);
      }
      void loadSeats();
      if (options.rethrowOnError) {
        throw err;
      }
    } finally {
      setPaymentAction(null);
      void loadQueueStatus();
    }
  }, [
    batchHolding,
    cancellingHoldSeatId,
    deliveryMethod,
    loadSeats,
    loadQueueStatus,
    navigate,
    normalizedPromotionCode,
    parsedGameId,
    paymentAction,
    queueReentrying,
    releaseQueueSessionOnce,
    paymentRemainingSeconds,
    refundDeadlineMinutes,
    isGameCanceled,
    ticketType,
  ]);

  const enterCheckoutWithSelectedSeats = useCallback(async () => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      return;
    }
    if (
      selectedSeatIds.length === 0 ||
      cancellingHoldSeatId !== null ||
      batchHolding ||
      paymentAction !== null ||
      queueReentrying
    ) {
      return;
    }

    if (queueReentryRequired) {
      setHoldError("좌석 선택방 입장 세션이 만료되었습니다. 대기열 재진입 후 다시 시도해 주세요.");
      return;
    }

    if (!isSeatRoomAdmitted) {
      setHoldError("아직 좌석 선택방 입장 순서가 아닙니다. 대기열 상태를 확인해 주세요.");
      return;
    }

    if (isGameCanceled) {
      setHoldError("취소된 경기는 결제창으로 이동할 수 없습니다.");
      return;
    }

    setHoldError(null);
    setHoldNotice(null);
    setBatchHolding(true);

    const selectedSeatSnapshot = selectedSeatIds.flatMap((seatId) => {
      const seat = seats.find((item) => item.seatId === seatId);
      return seat ? [seat] : [];
    });
    let createdReservationIds: number[] = [];

    try {
      const queueIssue = await issueQueueToken();
      if (queueIssue.queuePosition > 0) {
        throw new ApiError(429, "아직 입장 순서가 아닙니다.", { code: "QUEUE_NOT_READY" });
      }

      const holdResponse = await holdSeatBatchApi(
        {
          gameId: parsedGameId,
          seatIds: selectedSeatIds,
          ticketType: DEFAULT_TICKET_TYPE,
          promotionCode: null,
          deliveryMethod: DEFAULT_DELIVERY_METHOD,
        },
        { queueToken: queueIssue.queueToken }
      );
      createdReservationIds = holdResponse.holds.map((hold) => hold.reservationId);
      trackBookingWindowHolds(parsedGameId, createdReservationIds);

      const heldSeatsForCheckout = holdResponse.holds.flatMap((hold) => {
        const currentSeat = selectedSeatSnapshot.find((seat) => seat.seatId === hold.seatId);
        if (!currentSeat) {
          return [];
        }
        return [
          {
            ...currentSeat,
            status: hold.seatStatus,
            heldByMe: true,
            holdReservationId: hold.reservationId,
            holdExpiresAt: hold.holdExpiresAt,
            price: hold.price ?? currentSeat.price,
            basePrice: hold.basePrice ?? currentSeat.basePrice,
            discountAmount: hold.discountAmount ?? currentSeat.discountAmount,
            ticketType: hold.ticketType ?? DEFAULT_TICKET_TYPE,
            pricingPolicyName: hold.pricingPolicyName ?? currentSeat.pricingPolicyName,
            promotionCode: hold.promotionCode ?? null,
            promotionDiscountAmount:
              hold.promotionDiscountAmount ?? currentSeat.promotionDiscountAmount ?? null,
            deliveryMethod: hold.deliveryMethod ?? DEFAULT_DELIVERY_METHOD,
            deliveryMethodLabel: hold.deliveryMethodLabel ?? currentSeat.deliveryMethodLabel,
            deliveryMethodGuide: hold.deliveryMethodGuide ?? currentSeat.deliveryMethodGuide,
          } satisfies SeatItem,
        ];
      });

      if (heldSeatsForCheckout.length !== selectedSeatIds.length) {
        throw new Error("선점한 좌석 정보를 확인하지 못했습니다. 좌석을 다시 선택해 주세요.");
      }

      const deadline = heldSeatsForCheckout.map((seat) => seat.holdExpiresAt).filter((value): value is string => value !== null)
        .sort((a, b) => Date.parse(a) - Date.parse(b))[0];
      if (!deadline) throw new Error("결제 만료 시각을 확인하지 못했습니다.");
      await releaseQueueSessionOnce();
      clearStoredSeatRoomExpiresAt(parsedGameId);
      storePaymentDeadline(parsedGameId, deadline);
      setPaymentDeadline(deadline);
      setCheckoutActive(true);
      setQueueTokenState(null);
      setQueueReentryRequired(false);

      setSeats((prev) => {
        const holdBySeatId = new Map(heldSeatsForCheckout.map((seat) => [seat.seatId, seat]));
        return prev.map((seat) => holdBySeatId.get(seat.seatId) ?? seat);
      });
      setActiveHoldSeatId(heldSeatsForCheckout[0]?.seatId ?? null);
      setSelectedSeatIds([]);
      setTicketType(DEFAULT_TICKET_TYPE);
      setPromotionCode("");
      setDeliveryMethod(DEFAULT_DELIVERY_METHOD);
      setPaymentMethodType(DEFAULT_PAYMENT_METHOD_TYPE);
      setCheckoutStep("DISCOUNT");
      setHoldNotice(
        `선택 좌석 ${heldSeatsForCheckout.length}석을 선점했습니다. 권종/쿠폰/수령 방식을 확인한 뒤 결제를 진행해 주세요.`
      );
    } catch (err) {
      if (createdReservationIds.length > 0) {
        clearPendingCheckoutHoldReservationIds(parsedGameId);
        await Promise.allSettled(
          createdReservationIds.map((reservationId) => releaseHoldApi(reservationId))
        );
      }
      setHoldError(getHoldErrorMessage(err));
      if (isQueueReentryRequiredError(err)) {
        setQueueReentryRequired(true);
      }
      void loadSeats();
    } finally {
      setBatchHolding(false);
      void loadQueueStatus();
    }
  }, [
    batchHolding,
    cancellingHoldSeatId,
    issueQueueToken,
    releaseQueueSessionOnce,
    isGameCanceled,
    isSeatRoomAdmitted,
    loadQueueStatus,
    loadSeats,
    parsedGameId,
    paymentAction,
    setPaymentMethodType,
    queueReentrying,
    queueReentryRequired,
    seats,
    selectedSeatIds,
  ]);

  const handleBatchHold = useCallback(async () => {
    await enterCheckoutWithSelectedSeats();
  }, [enterCheckoutWithSelectedSeats]);

  const handleReleaseAllHolds = useCallback(async () => {
    const reservationIds = [...new Set([...myHeldSeats
      .map((seat) => seat.holdReservationId)
      .filter((reservationId): reservationId is number => reservationId !== null), ...readBookingWindowHolds(parsedGameId)])];
    if (
      (reservationIds.length === 0 && !checkoutActive) ||
      cancellingHoldSeatId !== null ||
      batchHolding ||
      paymentAction !== null
    ) {
      return;
    }

    setHoldError(null);
    setHoldNotice(null);
    setCancellingHoldSeatId(myHeldSeats[0]?.seatId ?? -1);
    try {
      const results = await Promise.allSettled(
        reservationIds.map(async (reservationId) => {
          try { await releaseHoldApi(reservationId); } catch (err) {
            if (!(err instanceof ApiError && err.status === 409)) throw err;
          }
        })
      );
      const failedCount = results.filter((result) => result.status === "rejected").length;
      if (failedCount > 0) {
        setHoldError("일부 선점 좌석을 해제하지 못했습니다. 좌석 상태를 다시 확인해 주세요.");
      } else {
        setHoldNotice("선점 좌석을 해제하고 좌석 선택 단계로 돌아왔습니다.");
      }
      setSelectedSeatIds([]);
      setActiveHoldSeatId(null);
      setCheckoutStep("DISCOUNT");
      if (failedCount === 0) {
        clearPaymentDeadline(parsedGameId);
        clearCheckoutDraft(parsedGameId);
        clearBookingWindowHolds(parsedGameId);
        setCheckoutActive(false);
        setPaymentDeadline(null);
        setSeats([]);
        await navigate({ search: "?reenter=1" }, { replace: true });
        return;
      }
      await loadSeats();
    } catch (err) {
      setHoldError(getReleaseErrorMessage(err));
    } finally {
      setCancellingHoldSeatId(null);
    }
  }, [
    batchHolding,
    cancellingHoldSeatId,
    loadSeats,
    myHeldSeats,
    navigate,
    paymentAction,
    checkoutActive,
    parsedGameId,
  ]);

  const handlePaymentEntry = useCallback(async () => {
    if (selectedSeatIds.length > 0) {
      await enterCheckoutWithSelectedSeats();
      return;
    }
    await enterCheckoutWithSeats(myHeldSeats);
  }, [
    enterCheckoutWithSeats,
    enterCheckoutWithSelectedSeats,
    myHeldSeats,
    selectedSeatIds.length,
  ]);

  const executePaymentRefund = useCallback(async () => {
    if (
      paymentAction !== null ||
      refundablePaymentRequests.length === 0
    ) {
      return;
    }
    setHoldError(null);
    setPaymentAction("REFUND");
    try {
      const result = await paymentBatchCancelApi({
        paymentRequestIds: refundablePaymentRequests.map(
          (entry) => entry.paymentRequestId
        ),
        reason: "사용자 환불 요청",
      });
      setHoldNotice(
        `환불 처리 완료 (${result.payments.length}석)`
      );
      await loadSeats();
    } catch (err) {
      setHoldError(getRefundErrorMessage(err));
    } finally {
      setPaymentAction(null);
    }
  }, [loadSeats, paymentAction, refundablePaymentRequests]);

  const openPaymentRefundConfirm = useCallback(() => {
    if (
      paymentAction !== null ||
      refundablePaymentRequests.length === 0
    ) {
      return;
    }
    setConfirmDialog({
      title: "결제 취소/환불 확인",
      description:
        "최근 결제 완료 좌석을 취소/환불 처리합니다. 경기 시작 직전에는 거절될 수 있습니다. 계속할까요?",
      confirmLabel: "취소/환불 진행",
    });
  }, [paymentAction, refundablePaymentRequests.length]);

  const closeConfirmDialog = useCallback(() => {
    setConfirmDialog(null);
  }, []);

  const handleConfirmDialog = useCallback(async () => {
    if (!confirmDialog) {
      return;
    }

    setConfirmDialog(null);
    await executePaymentRefund();
  }, [confirmDialog, executePaymentRefund]);

  const handleExitSeatRoom = useCallback(() => {
    clearStoredSeatRoomExpiresAt(parsedGameIdRef.current);
    releaseQueueSessionOnExit();

    if (window.opener && window.name.startsWith("ticket-war-seat")) {
      window.close();
      return;
    }

    void navigate("/sports", { replace: true });
  }, [navigate, releaseQueueSessionOnExit]);

  const handleReconnect = useCallback(() => {
    processedEventIdsRef.current.clear();
    processedEventQueueRef.current = [];
    seatLastEventMsRef.current.clear();
    setLastEvent("좌석 현황을 다시 확인하고 있습니다.");
    void loadSeats();
    void loadQueueStatus();
  }, [loadQueueStatus, loadSeats]);

  useEffect(() => {
    if (checkoutActive) { return; }
    if (seatRoomExpired || seatRoomReentryPending) {
      return;
    }

    void loadQueueStatus();
    void requestQueueToken().then((queue) => {
      if (queue.queuePosition === 0) {
        void loadSeats();
      }
    }).catch((err) => {
      setQueueStatusError(getHoldErrorMessage(err));
    });
  }, [
    loadQueueStatus,
    loadSeats,
    requestQueueToken,
    seatRoomExpired,
    seatRoomReentryPending,
    seatRoomReentryRevision,
    checkoutActive,
  ]);

  useEffect(() => {
    if (seatRoomExpired || seatRoomReentryPending || !isWaitingForSeatRoom || queueReentrying) {
      return;
    }

    const timer = window.setInterval(() => {
      void requestQueueToken().then((queue) => {
        if (queue.queuePosition === 0) {
          void loadSeats();
        }
      }).catch((err) => {
        setQueueStatusError(getHoldErrorMessage(err));
      });
      void loadQueueStatus();
    }, 5000);

    return () => {
      window.clearInterval(timer);
    };
  }, [
    isWaitingForSeatRoom,
    loadQueueStatus,
    loadSeats,
    queueReentrying,
    requestQueueToken,
    seatRoomExpired,
    seatRoomReentryPending,
  ]);

  useEffect(() => {
    processedEventIdsRef.current.clear();
    processedEventQueueRef.current = [];
    seatLastEventMsRef.current.clear();
    myHeldSeatIdsRef.current = new Set();
    setLastEvent("없음");
    setHoldError(null);
    setHoldNotice(null);
    setQueueStatusError(null);
    setQueueStatus(null);
    setQueueTokenState(null);
    setQueueReentryRequired(false);
    setQueueReentrying(false);
    setSeatRoomExpired(isStoredSeatRoomExpired(parsedGameId));
    setRefundDeadlineMinutes(null);
    setGameStatus("SCHEDULED");
    setGameStatusReason(null);
    setSeatFilters({
      section: "ALL",
      grade: "ALL",
      availableOnly: false,
      priceSort: "NONE",
      minPrice: "",
      maxPrice: "",
    });
    setDesiredAdjacentCount(2);
    const draft = readCheckoutDraft(parsedGameId);
    const deadline = readPaymentDeadline(parsedGameId);
    setPaymentDeadline(deadline);
    setCheckoutActive(deadline !== null);
    setDraftGameId(parsedGameId);
    setTicketType(draft?.ticketType ?? DEFAULT_TICKET_TYPE);
    setPromotionCode(draft?.promotionCode ?? "");
    setDeliveryMethod(draft?.deliveryMethod ?? DEFAULT_DELIVERY_METHOD);
    setPaymentMethodType(draft?.paymentMethodType ?? DEFAULT_PAYMENT_METHOD_TYPE);
    setSelectedSeatIds([]);
    setCheckoutStep(draft?.step ?? "DISCOUNT");
    setBatchHolding(false);
    setCancellingHoldSeatId(null);
    setActiveHoldSeatId(null);
    setRefundablePaymentRequests([]);
    setPaymentAction(null);
    setConfirmDialog(null);
    setCheckoutResultNotice(null);
  }, [parsedGameId]);

  useEffect(() => {
    if (!checkoutActive || !paymentDeadline || forceSeatRoomReentry || draftGameId !== parsedGameId) return;
    storeCheckoutDraft(parsedGameId, { deadline: paymentDeadline, ticketType, promotionCode,
      deliveryMethod, paymentMethodType, step: checkoutStep });
  }, [checkoutActive, paymentDeadline, forceSeatRoomReentry, draftGameId, parsedGameId,
    ticketType, promotionCode, deliveryMethod, paymentMethodType, checkoutStep]);

  useEffect(() => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      return;
    }

    const checkoutResult = consumeCheckoutResult(parsedGameId);
    if (!checkoutResult) {
      return;
    }

    setCheckoutResultNotice(checkoutResult);
    setHoldNotice(null);
    void loadSeats();
    void loadQueueStatus();
  }, [loadQueueStatus, loadSeats, parsedGameId]);

  const handleSeatEvent = useCallback(
    (event: SeatStatusEvent) => {
      if (event.gameId !== parsedGameId) {
        return;
      }
      if (!Number.isFinite(event.seatId) || event.seatId <= 0) {
        return;
      }

      const processedSet = processedEventIdsRef.current;
      if (processedSet.has(event.eventId)) {
        return;
      }

      processedSet.add(event.eventId);
      const queue = processedEventQueueRef.current;
      queue.push(event.eventId);
      if (queue.length > MAX_PROCESSED_EVENT_IDS) {
        const removed = queue.shift();
        if (removed) {
          processedSet.delete(removed);
        }
      }

      const eventMs = Number.isNaN(Date.parse(event.occurredAt)) ? 0 : Date.parse(event.occurredAt);
      const lastMs = seatLastEventMsRef.current.get(event.seatId) ?? -1;
      if (eventMs < lastMs) {
        return;
      }
      seatLastEventMsRef.current.set(event.seatId, eventMs);

      const isMySeatEvent = myHeldSeatIdsRef.current.has(event.seatId);

      setSeats((prev) =>
        prev.map((seat) => {
          if (seat.seatId !== event.seatId) {
            return seat;
          }
          const stillMyHold = isMySeatEvent && event.seatStatus === "HELD";
          return {
            ...seat,
            status: event.seatStatus,
            heldByMe: stillMyHold ? true : event.seatStatus === "HELD" ? seat.heldByMe : false,
            holdExpiresAt: stillMyHold ? (event.holdExpiresAt ?? seat.holdExpiresAt) : null,
            holdReservationId: stillMyHold ? seat.holdReservationId : null,
          };
        })
      );

      if (isMySeatEvent) {
        if (event.eventType === "SEAT_HELD") {
          setActiveHoldSeatId(event.seatId);
        }

        if (
          event.eventType === "SEAT_HOLD_EXPIRED" ||
          event.eventType === "SEAT_RELEASED" ||
          event.eventType === "RESERVATION_CONFIRMED" ||
          event.eventType === "PAYMENT_FAILED" ||
          event.seatStatus !== "HELD"
        ) {
          if (event.eventType === "SEAT_HOLD_EXPIRED") {
            setHoldNotice("좌석 선점이 만료되었습니다.");
          } else if (event.eventType === "SEAT_RELEASED") {
            setHoldNotice("좌석 선점이 해제되었습니다.");
          } else if (event.eventType === "RESERVATION_CONFIRMED") {
            setHoldNotice("예약이 확정되었습니다.");
          } else if (event.eventType === "PAYMENT_FAILED") {
            setHoldNotice("결제 실패로 좌석 선점이 해제되었습니다.");
          }
        }
      }

      setLastEvent(`${event.eventType} (${event.eventId.slice(0, 8)})`);
    },
    [parsedGameId]
  );

  useSeatEvents({
    gameId:
      Number.isFinite(parsedGameId) && parsedGameId > 0 && isSeatRoomAdmitted
        ? parsedGameId
        : null,
    onEvent: handleSeatEvent,
    onReconnect: handleReconnect,
  });

  const groupedSeats = useMemo(() => groupSeatsBySectionRow(filteredSeats), [filteredSeats]);
  const hasSeatActionBar =
    selectedSeatIds.length > 0 || refundablePaymentRequests.length > 0;

  if (checkoutActive && paymentRemainingSeconds === 0) {
    return <main className="app-shell grid place-items-center"><section className="soft-panel max-w-lg p-8 text-center">
      <h1 className="text-2xl font-black">결제 가능 시간이 만료되었습니다</h1>
      <p className="mt-3 text-sm leading-6 text-ink-700">기존 선점은 더 이상 사용할 수 없습니다. 좌석을 다시 선택하려면 대기열에 재입장해 주세요.</p>
      {holdError ? <p role="alert" className="mt-3 text-sm text-red-700">{holdError}</p> : null}
      <Button className="mt-6" onClick={() => void handleReleaseAllHolds()} disabled={cancellingHoldSeatId !== null}>좌석 다시 선택</Button>
    </section></main>;
  }
  if (seatRoomExpired && !checkoutActive) {
    return (
      <main className="app-shell grid min-h-[calc(100vh-4rem)] place-items-center">
        <section className="max-w-lg rounded-2xl border border-line-200 bg-white p-8 text-center shadow-sm">
          <h1 className="text-2xl font-black tracking-[-0.04em] text-ink-900">
            좌석 선택 시간이 만료되었습니다
          </h1>
          <p className="mt-3 text-sm leading-6 text-ink-700">
            좌석 선택 가능 시간 10분이 지나 좌석 선택 화면을 종료합니다. 다시 예매하려면
            경기 목록에서 새로 입장해 주세요.
          </p>
          <Button type="button" className="mt-6" onClick={handleExitSeatRoom}>
            나가기
          </Button>
        </section>
      </main>
    );
  }

  return (
    <main className={`seat-workspace ${hasSeatActionBar ? "pb-48 md:pb-36" : ""}`}>
      <NoticeBanner screen="SEAT" />
      <ContentGuidePanel screen="SEAT" />

      <header className="seat-session-header">
        <ol aria-label="예매 진행 단계" className="seat-progress">
          <li aria-current={myHeldSeats.length === 0 ? "step" : undefined}>01 좌석 선택</li>
          <li aria-current={myHeldSeats.length > 0 && checkoutStep === "DISCOUNT" ? "step" : undefined}>02 권종·할인</li>
          <li aria-current={myHeldSeats.length > 0 && checkoutStep !== "DISCOUNT" ? "step" : undefined}>03 수령·결제</li>
        </ol>
        <div className="seat-session-main">
        <div>
          <h1 className="text-3xl font-black tracking-[-0.04em]">{checkoutActive ? checkoutStep === "DISCOUNT" ? "권종과 할인 선택" : "수령과 결제 확인" : "좌석 선택"}</h1>
          <p className="mt-2 text-sm text-ink-600">{checkoutActive ? "선점한 좌석의 예매를 결제 시간 안에 완료해 주세요." : "구역을 고르고, 함께 응원할 자리를 선택하세요."}</p>
        </div>
        {checkoutActive ? <PaymentCountdown deadline={paymentDeadline} /> : isSeatRoomAdmitted ? (
          <div className="seat-clock">
            <div>
              <p className="text-xs font-semibold text-ink-600">좌석 선택 가능 시간</p>
              <p className="seat-clock-value">
              {displayedSeatRoomRemainingSeconds > 0
                ? formatDuration(displayedSeatRoomRemainingSeconds)
                : "10분"}
              </p>
            </div>
            <p className="max-w-32 text-xs leading-5 text-ink-600">좌석 선점 후<br />결제까지 8분</p>
          </div>
        ) : null}
        </div>
        {gameStatus !== "SCHEDULED" ? (
          <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800">
            경기 상태: {toGameStatusLabel(gameStatus)}
            {gameStatusReason ? ` · ${gameStatusReason}` : ""}
          </div>
        ) : null}
      </header>

      {isSeatRoomAdmitted && !isGameCanceled ? (
        <SeatActionSummaryPanel
          maxSelectableSeatCount={maxSelectableSeatCount}
          selectedSeatIds={selectedSeatIds}
          selectedSeatSummary={selectedSeatSummary}
          batchHolding={batchHolding}
          cancellingHoldSeatId={cancellingHoldSeatId}
          paymentAction={paymentAction}
          queueReentrying={queueReentrying}
          queueReentryRequired={queueReentryRequired}
          isSeatRoomAdmitted={isSeatRoomAdmitted}
          isGameCanceled={isGameCanceled}
          refundablePaymentRequests={refundablePaymentRequests}
          onBatchHold={() => void handleBatchHold()}
          onOpenPaymentRefundConfirm={openPaymentRefundConfirm}
        />
      ) : null}

      {!dedicatedWindow ? <nav aria-label="좌석 화면 이동" className="mb-5 flex flex-wrap gap-6 text-xs font-semibold text-ink-600">
        <Link to="/">
            홈으로
        </Link>
        <Link to="/tickets">
            내 티켓
        </Link>
        <Link to="/bookings">
            마이 예매
        </Link>
      </nav> : null}

      {error ? <p className="mb-2 text-sm text-red-600">{error}</p> : null}
      {batchHolding ? (
        <p className="mb-2 text-sm text-ink-700">선택 좌석을 선점하는 중입니다...</p>
      ) : null}
      {holdNotice ? <p className="mb-2 text-sm text-blue-700">{holdNotice}</p> : null}
      {holdError ? <p className="mb-4 text-sm text-red-600">{holdError}</p> : null}
      {captchaRequired ? (
        <Card title="입장 전 보안 확인">
          <p className="text-sm">인증을 완료하면 대기열 입장을 자동으로 다시 시도합니다.</p>
          <CaptchaChallenge value={captchaToken} onChange={setCaptchaToken} />
        </Card>
      ) : null}
      {checkoutResultNotice ? (
        <CheckoutResultPanel
          result={checkoutResultNotice}
          onDismiss={() => setCheckoutResultNotice(null)}
        />
      ) : null}

      {isGameCanceled ? (
        <Card title="경기 취소됨">
          <p className="text-sm text-ink-700">
            이 경기는 취소 처리되어 좌석 선택과 결제 진입이 중지되었습니다.
            {gameStatusReason ? ` 사유: ${gameStatusReason}` : ""}
          </p>
        </Card>
      ) : !isSeatRoomAdmitted && !checkoutActive ? (
        <section className="mx-auto max-w-2xl rounded-2xl border border-line-200 bg-white p-8 text-center shadow-sm">
          <h2 className="text-2xl font-black tracking-[-0.04em] text-ink-900">
            입장 순서를 기다리고 있습니다
          </h2>
          <p className="mt-3 text-sm leading-6 text-ink-700">
            예매 가능한 인원이 차면 좌석 선택 화면으로 자동 이동합니다. 이 화면을 닫거나 새로고침하지
            않아도 됩니다.
          </p>
          {queueStatus ? (
            <div className="mt-6 grid gap-3 rounded-xl border border-line-200 bg-surface-50 p-4 sm:grid-cols-2">
              <div>
                <p className="text-xs font-bold text-ink-600">현재 순번</p>
                <p className="mt-1 text-3xl font-black text-brand-700">
                  {Math.max(0, queueStatus.queuePosition)}
                </p>
              </div>
              <div>
                <p className="text-xs font-bold text-ink-600">예상 대기</p>
                <p className="mt-1 text-3xl font-black text-ink-900">
                  {formatDuration(queueStatus.estimatedWaitSeconds)}
                </p>
              </div>
            </div>
          ) : (
            <p className="mt-6 rounded-xl border border-line-200 bg-surface-50 px-4 py-3 text-sm text-ink-700">
              입장 상태를 확인하고 있습니다.
            </p>
          )}
          {queueStatusError ? <p className="mt-3 text-sm text-red-600">{queueStatusError}</p> : null}
          {queueReentrying || queueReentryRequired ? (
            <p className="mt-3 text-sm text-ink-700">입장 세션을 자동으로 갱신하고 있습니다.</p>
          ) : null}
        </section>
      ) : checkoutActive && myHeldSeats.length === 0 ? (
        <section className="checkout-step-panel"><h2 className="text-xl font-bold">선점한 좌석 확인 중</h2><p className="mt-3 text-sm text-ink-600">서버의 좌석 상태를 확인합니다. 결제 시간은 계속 유지됩니다.</p><Button className="mt-5" onClick={() => void loadSeats()}>다시 확인</Button><Button className="mt-5 ml-3" variant="ghost" onClick={() => void handleReleaseAllHolds()}>좌석 다시 선택</Button></section>
      ) : myHeldSeats.length > 0 ? (
        <SeatCheckoutReviewPanel
          gameId={parsedGameId}
          seats={myHeldSeats}
          step={checkoutStep}
          ticketType={ticketType}
          promotionCode={promotionCode}
          deliveryMethod={deliveryMethod}
          paymentAction={paymentAction}
          cancellingHoldSeatId={cancellingHoldSeatId}
          batchHolding={batchHolding}
          refundDeadlineMinutes={refundDeadlineMinutes}
          onTicketTypeChange={setTicketType}
          onPromotionCodeChange={setPromotionCode}
          onDeliveryMethodChange={setDeliveryMethod}
          onStepChange={setCheckoutStep}
          onReleaseAll={() => void handleReleaseAllHolds()}
          onPaymentEntry={() => void handlePaymentEntry()}
        />
      ) : (
        <section className="seat-workspace-grid">
          <SeatMapPanel
            allSeats={seats}
            groups={groupedSeats}
            filteredSeatCount={filteredSeats.length}
            selectedSection={seatFilters.section}
            maxHoldCount={MAX_HOLD_COUNT}
            myHeldSeatCount={myHeldSeats.length}
            selectedSeatIds={selectedSeatIds}
            selectedSeatIdSet={selectedSeatIdSet}
            activeHoldSeat={activeHoldSeat}
            batchHolding={batchHolding}
            cancellingHoldSeatId={cancellingHoldSeatId}
            paymentAction={paymentAction}
            isSeatRoomAdmitted={isSeatRoomAdmitted}
            isGameCanceled={isGameCanceled}
            onSectionSelect={(section) => updateSeatFilter("section", section)}
            onSeatClick={(seat) => void handleSeatClick(seat)}
          />
          <aside className="seat-region-sidebar">
            <SeatFilterPanel
              filters={seatFilters}
              sectionSummaries={sectionSummaries}
              onFilterChange={updateSeatFilter}
            />

            <AdjacentRecommendationsPanel
              maxHoldCount={MAX_HOLD_COUNT}
              maxSelectableSeatCount={maxSelectableSeatCount}
              selectedSection={seatFilters.section}
              desiredAdjacentCount={desiredAdjacentCount}
              selectedSeatSummary={selectedSeatSummary}
              recommendations={adjacentRecommendations}
              onDesiredAdjacentCountChange={setDesiredAdjacentCount}
              onSelectRecommendation={selectRecommendedSeats}
            />
          </aside>
        </section>
      )}

      {confirmDialog ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/45 px-4">
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="confirm-dialog-title"
            className="w-full max-w-md rounded-2xl border border-line-200 bg-white p-5 shadow-xl"
          >
            <h2 id="confirm-dialog-title" className="text-base font-bold text-ink-900">
              {confirmDialog.title}
            </h2>
            <p className="mt-2 text-sm text-ink-700">{confirmDialog.description}</p>
            <div className="mt-4 flex justify-end gap-2">
              <Button type="button" variant="ghost" onClick={closeConfirmDialog}>
                닫기
              </Button>
              <Button type="button" onClick={() => void handleConfirmDialog()}>
                {confirmDialog.confirmLabel}
              </Button>
            </div>
          </div>
        </div>
      ) : null}
    </main>
  );
}
