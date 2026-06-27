import type { ChangeEvent } from "react";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import {
  getRefundablePaymentsApi,
  paymentBatchCancelApi,
  paymentBatchEntryApi,
  paymentCheckoutPrepareApi,
} from "@/features/payment/api/payment-api";
import { consumeCheckoutResult } from "@/features/payment/model/checkout-result-storage";
import { getRefundErrorMessage } from "@/features/payment/model/refund-error-message";
import {
  getQueueStatusApi,
  issueQueueTokenApi,
  releaseQueueSessionApi,
} from "@/features/queue/api/queue-api";
import { getSeatsApi, holdSeatBatchApi, releaseHoldApi } from "@/features/seat/api/seat-api";
import {
  filterAndSortSeats,
  findAdjacentSeatRecommendations,
  getSeatFilterOptions,
  getSelectedSeatSummary,
  groupSeatsBySectionRow,
} from "@/features/seat/model/seat-selection";
import type { SeatFilterState, SeatPriceSort } from "@/features/seat/model/seat-selection";
import { useSeatEvents } from "@/features/seat/model/use-seat-events";
import type { SeatItem, SeatStatusEvent } from "@/features/seat/model/types";
import { ApiError, getApiErrorMessage } from "@/shared/api";
import { Button, Card, Input } from "@/shared/ui";

const MAX_PROCESSED_EVENT_IDS = 500;
const MAX_HOLD_COUNT = 2;

const GAME_STATUS_LABEL: Record<string, string> = {
  SCHEDULED: "예정",
  POSTPONED: "연기",
  CANCELED: "취소",
};

const SEAT_STATUS_LABEL: Record<string, string> = {
  AVAILABLE: "선택 가능",
  HELD: "선점 중",
  BOOKED: "예매 완료",
};

type PaymentAction = "ENTRY" | "REFUND" | null;
type ConfirmDialogState = {
  title: string;
  description: string;
  confirmLabel: string;
};

type QueueTokenState = {
  value: string;
  expiresAt: string;
  queuePosition: number;
  estimatedWaitSeconds: number;
};

function toGameStatusLabel(status: string): string {
  return GAME_STATUS_LABEL[status] ?? status;
}

function toSeatStatusLabel(status: string): string {
  return SEAT_STATUS_LABEL[status] ?? status;
}

function seatColor(status: string, isMine: boolean): string {
  if (isMine) {
    return "bg-blue-300 text-blue-900";
  }

  switch (status) {
    case "HELD":
      return "bg-amber-200 text-amber-900";
    case "BOOKED":
      return "bg-red-300 text-red-900";
    default:
      return "bg-emerald-200 text-emerald-900";
  }
}

function formatCurrency(value: number): string {
  return `${value.toLocaleString()}원`;
}

function formatSeatLabel(seat: SeatItem): string {
  return `${seat.section}-${seat.rowLabel}-${seat.seatNumber}`;
}

function toRemainingSeconds(holdExpiresAt: string | null): number {
  if (!holdExpiresAt) {
    return 0;
  }
  const diffMs = new Date(holdExpiresAt).getTime() - Date.now();
  if (Number.isNaN(diffMs) || diffMs <= 0) {
    return 0;
  }
  return Math.ceil(diffMs / 1000);
}

function getHoldErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "QUEUE_CAPACITY_EXCEEDED":
        return "현재 접속자가 많아 좌석 선점 대기 중입니다. 잠시 후 다시 시도해 주세요.";
      case "QUEUE_TOKEN_INVALID":
      case "QUEUE_TOKEN_EXPIRED":
      case "QUEUE_TOKEN_REUSED":
        return "입장 토큰이 유효하지 않습니다. 다시 시도해 주세요.";
      case "QUEUE_REQUIRED":
      case "QUEUE_NOT_READY":
        return "아직 입장 순서가 아닙니다. 순번이 될 때까지 잠시 기다려 주세요.";
      case "RATE_LIMITED":
        return "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.";
      case "BOT_PATTERN_DETECTED":
        return "비정상 요청 패턴이 감지되어 요청이 차단되었습니다. 잠시 후 다시 시도해 주세요.";
      case "CAPTCHA_REQUIRED":
        return "CAPTCHA 검증이 필요합니다. CAPTCHA를 완료한 뒤 다시 시도해 주세요.";
      case "CAPTCHA_INVALID":
        return "CAPTCHA 검증에 실패했습니다. 다시 시도해 주세요.";
      case "CAPTCHA_VERIFY_FAILED":
        return "CAPTCHA 검증 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요.";
      case "RESERVATION_SEAT_ALREADY_HELD":
        return "이미 다른 사용자가 선점한 좌석입니다. 다른 좌석을 선택해 주세요.";
      case "RESERVATION_SEAT_ALREADY_BOOKED":
        return "이미 예약이 확정된 좌석입니다.";
      case "RESERVATION_HOLD_LIMIT_EXCEEDED":
        return "선점 가능한 좌석 수를 초과했습니다. 기존 Hold가 만료되면 다시 시도해 주세요.";
      case "RESERVATION_SEAT_NOT_HOLDABLE":
        return "현재 선점할 수 없는 좌석 상태입니다.";
      case "COMMON_UNAUTHORIZED":
        return "로그인이 필요합니다. 다시 로그인해 주세요.";
      default:
        return getApiErrorMessage(error, "좌석 Hold 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "좌석 Hold 처리 중 오류가 발생했습니다.");
}

function getReleaseErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "RESERVATION_NOT_OWNED":
        return "본인 예약만 해제할 수 있습니다.";
      case "RESERVATION_NOT_CANCELLABLE":
        return "현재 해제할 수 없는 예약 상태입니다.";
      case "RESERVATION_NOT_FOUND":
        return "해제할 예약을 찾을 수 없습니다.";
      case "COMMON_UNAUTHORIZED":
        return "로그인이 필요합니다. 다시 로그인해 주세요.";
      default:
        return getApiErrorMessage(error, "Hold 해제 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "Hold 해제 처리 중 오류가 발생했습니다.");
}

function getPaymentErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "QUEUE_CAPACITY_EXCEEDED":
        return "현재 결제 진입 대기 인원이 많습니다. 잠시 후 다시 시도해 주세요.";
      case "QUEUE_TOKEN_INVALID":
      case "QUEUE_TOKEN_EXPIRED":
      case "QUEUE_TOKEN_REUSED":
        return "결제 진입 토큰이 유효하지 않습니다. 다시 시도해 주세요.";
      case "QUEUE_REQUIRED":
      case "QUEUE_NOT_READY":
        return "아직 결제 진입 순서가 아닙니다. 순번이 될 때까지 잠시 기다려 주세요.";
      case "RATE_LIMITED":
        return "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.";
      case "BOT_PATTERN_DETECTED":
        return "비정상 요청 패턴이 감지되어 요청이 차단되었습니다. 잠시 후 다시 시도해 주세요.";
      case "CAPTCHA_REQUIRED":
        return "CAPTCHA 검증이 필요합니다. CAPTCHA를 완료한 뒤 다시 시도해 주세요.";
      case "CAPTCHA_INVALID":
        return "CAPTCHA 검증에 실패했습니다. 다시 시도해 주세요.";
      case "CAPTCHA_VERIFY_FAILED":
        return "CAPTCHA 검증 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요.";
      case "PAYMENT_REFUND_DEADLINE_PASSED":
        return "환불 가능 시간을 지나 취소할 수 없습니다.";
      case "PAYMENT_NOT_FOUND":
        return "결제 요청을 찾을 수 없습니다.";
      case "PAYMENT_NOT_OWNED":
        return "본인 결제 요청만 취소할 수 있습니다.";
      case "PAYMENT_ALREADY_FINALIZED":
        return "이미 종료된 결제라 추가 처리할 수 없습니다.";
      case "PAYMENT_INVALID_STATE":
        return "현재 결제 상태에서는 해당 요청을 처리할 수 없습니다.";
      default:
        return getApiErrorMessage(error, "결제 처리 중 오류가 발생했습니다.");
    }
  }
  return getApiErrorMessage(error, "결제 처리 중 오류가 발생했습니다.");
}

function isQueueReentryRequiredError(error: unknown): boolean {
  if (!(error instanceof ApiError)) {
    return false;
  }
  return (
    error.code === "QUEUE_TOKEN_INVALID" ||
    error.code === "QUEUE_TOKEN_EXPIRED" ||
    error.code === "QUEUE_TOKEN_REUSED"
  );
}

function formatDuration(seconds: number): string {
  const normalized = Math.max(0, Math.floor(seconds));
  const minutes = Math.floor(normalized / 60);
  const remainingSeconds = normalized % 60;
  if (minutes <= 0) {
    return `${remainingSeconds}초`;
  }
  return `${minutes}분 ${remainingSeconds.toString().padStart(2, "0")}초`;
}

export function SeatPage() {
  const { gameId } = useParams<{ gameId: string }>();
  const navigate = useNavigate();
  const parsedGameId = Number(gameId ?? "0");

  const [seats, setSeats] = useState<SeatItem[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [holdError, setHoldError] = useState<string | null>(null);
  const [holdNotice, setHoldNotice] = useState<string | null>(null);
  const [queueStatusError, setQueueStatusError] = useState<string | null>(null);
  const [refundDeadlineMinutes, setRefundDeadlineMinutes] = useState<number | null>(null);
  const [lastEvent, setLastEvent] = useState("없음");
  const [captchaToken, setCaptchaToken] = useState<string>(import.meta.env.VITE_CAPTCHA_TOKEN ?? "");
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
  const [gameStatus, setGameStatus] = useState<string>("SCHEDULED");
  const [gameStatusReason, setGameStatusReason] = useState<string | null>(null);
  const [seatFilters, setSeatFilters] = useState<SeatFilterState>({
    section: "ALL",
    grade: "ALL",
    availableOnly: false,
    priceSort: "NONE",
  });
  const [desiredAdjacentCount, setDesiredAdjacentCount] = useState(2);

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

  const myHeldSeatIdsRef = useRef<Set<number>>(new Set());
  const processedEventIdsRef = useRef<Set<string>>(new Set());
  const processedEventQueueRef = useRef<string[]>([]);
  const seatLastEventMsRef = useRef<Map<number, number>>(new Map());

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

      setSeats(seatResponse.seats);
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

  const normalizedCaptchaToken = useMemo(() => {
    const token = captchaToken.trim();
    return token.length > 0 ? token : undefined;
  }, [captchaToken]);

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

  const requestQueueToken = useCallback(
    async () => {
      if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
        throw new Error("유효하지 않은 경기 ID입니다.");
      }

      const queue = await issueQueueTokenApi(
        { gameId: parsedGameId },
        { captchaToken: normalizedCaptchaToken }
      );

      setQueueTokenState({
        value: queue.queueToken,
        expiresAt: queue.expiresAt,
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
    if (queueReentrying) {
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
  }, [issueQueueToken, loadQueueStatus, loadSeats, queueReentrying]);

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
  const isGameCanceled = gameStatus === "CANCELED";
  const maxSelectableSeatCount = Math.max(0, MAX_HOLD_COUNT - myHeldSeats.length);

  const seatFilterOptions = useMemo(() => getSeatFilterOptions(seats), [seats]);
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
    () =>
      findAdjacentSeatRecommendations(
        filteredSeats,
        maxSelectableSeatCount > 0 ? Math.min(desiredAdjacentCount, maxSelectableSeatCount) : 0,
        selectedSeatIdSet
      ),
    [desiredAdjacentCount, filteredSeats, maxSelectableSeatCount, selectedSeatIdSet]
  );
  const availableSeatCount = useMemo(
    () => filteredSeats.filter((seat) => seat.status === "AVAILABLE" && !seat.heldByMe).length,
    [filteredSeats]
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
    if (!queueTokenState) {
      return;
    }
    if (queueTokenRemainingSeconds > 0) {
      return;
    }

    setQueueTokenState(null);
    setQueueReentryRequired(true);
  }, [queueTokenRemainingSeconds, queueTokenState]);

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
        setHoldNotice(`좌석 ${targetSeat.seatId}번 Hold를 해제했습니다.`);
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
          setHoldError(`최대 ${MAX_HOLD_COUNT}개 좌석까지만 Hold 가능합니다.`);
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

  const handlePriceSortChange = useCallback((event: ChangeEvent<HTMLSelectElement>) => {
    updateSeatFilter("priceSort", event.target.value as SeatPriceSort);
  }, [updateSeatFilter]);

  const resetSeatFilters = useCallback(() => {
    setSeatFilters({
      section: "ALL",
      grade: "ALL",
      availableOnly: false,
      priceSort: "NONE",
    });
  }, []);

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

  const handleBatchHold = useCallback(async () => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      return;
    }
    if (
      selectedSeatIds.length === 0 ||
      batchHolding ||
      cancellingHoldSeatId !== null ||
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
      setHoldError("취소된 경기는 좌석을 Hold할 수 없습니다.");
      return;
    }

    setHoldError(null);
    setHoldNotice(null);
    setBatchHolding(true);

    try {
      const queueIssue = await issueQueueToken();
      if (queueIssue.queuePosition > 0) {
        throw new ApiError(429, "아직 입장 순서가 아닙니다.", { code: "QUEUE_NOT_READY" });
      }
      const response = await holdSeatBatchApi(
        { gameId: parsedGameId, seatIds: selectedSeatIds },
        { queueToken: queueIssue.queueToken }
      );

      setSeats((prev) => {
        const holdBySeatId = new Map(response.holds.map((hold) => [hold.seatId, hold]));
        return prev.map((item) => {
          const hold = holdBySeatId.get(item.seatId);
          if (!hold) {
            return item;
          }
          return {
            ...item,
            status: hold.seatStatus,
            heldByMe: true,
            holdReservationId: hold.reservationId,
            holdExpiresAt: hold.holdExpiresAt,
          };
        });
      });

      setActiveHoldSeatId(response.holds[0]?.seatId ?? null);
      setHoldNotice(
        `선택 좌석 ${response.holds.length}석 Hold 완료 (${Math.min(myHeldSeats.length + response.holds.length, MAX_HOLD_COUNT)}/${MAX_HOLD_COUNT})`
      );
      setSelectedSeatIds([]);
    } catch (err) {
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
    isSeatRoomAdmitted,
    isGameCanceled,
    loadSeats,
    loadQueueStatus,
    myHeldSeats.length,
    parsedGameId,
    paymentAction,
    queueReentryRequired,
    queueReentrying,
    selectedSeatIds,
  ]);

  const handleReleaseHold = useCallback(async () => {
    if (!activeHoldSeat) {
      return;
    }
    await releaseHoldBySeat(activeHoldSeat);
  }, [activeHoldSeat, releaseHoldBySeat]);

  const handlePaymentEntry = useCallback(async () => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      return;
    }

    if (
      myHeldSeats.length === 0 ||
      cancellingHoldSeatId !== null ||
      batchHolding ||
      selectedSeatIds.length > 0 ||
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
      const invalidHoldSeat = myHeldSeats.find((seat) => seat.holdReservationId === null);
      if (invalidHoldSeat) {
        throw new Error(`좌석 ${invalidHoldSeat.seatId}번의 Hold 정보가 없어 결제를 진행할 수 없습니다.`);
      }

      const response = await paymentBatchEntryApi({
        gameId: parsedGameId,
        items: myHeldSeats.map((seat) => ({
          seatId: seat.seatId,
          amount: seat.price,
          idempotencyKey: `checkout-${parsedGameId}-${seat.holdReservationId}-${seat.seatId}`,
        })),
      });
      const prepareResponse = await paymentCheckoutPrepareApi({
        gameId: parsedGameId,
        paymentRequestIds: response.payments.map((entry) => entry.paymentRequestId),
      });

      await releaseQueueSessionApi(parsedGameId).catch(() => undefined);
      setQueueTokenState(null);
      setQueueReentryRequired(false);

      if (/^https?:\/\//i.test(prepareResponse.checkoutUrl)) {
        window.location.assign(prepareResponse.checkoutUrl);
        return;
      }

      await navigate(prepareResponse.checkoutUrl);
    } catch (err) {
      setHoldError(getPaymentErrorMessage(err));
      if (isQueueReentryRequiredError(err)) {
        setQueueReentryRequired(true);
      }
      void loadSeats();
    } finally {
      setPaymentAction(null);
      void loadQueueStatus();
    }
  }, [
    batchHolding,
    cancellingHoldSeatId,
    loadSeats,
    loadQueueStatus,
    myHeldSeats,
    navigate,
    parsedGameId,
    paymentAction,
    queueReentrying,
    isGameCanceled,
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
        `환불 처리 완료 (${result.payments.length}석) · 좌석/내 Hold/결제요청 상태를 동기화했습니다.`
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

  const handleReconnect = useCallback(() => {
    void loadSeats();
  }, [loadSeats]);

  useEffect(() => {
    void loadQueueStatus();
    void requestQueueToken().then((queue) => {
      if (queue.queuePosition === 0) {
        void loadSeats();
      }
    }).catch((err) => {
      setQueueStatusError(getHoldErrorMessage(err));
    });
  }, [loadQueueStatus, loadSeats, requestQueueToken]);

  useEffect(() => {
    if (!isWaitingForSeatRoom || queueReentrying) {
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
  }, [isWaitingForSeatRoom, loadQueueStatus, loadSeats, queueReentrying, requestQueueToken]);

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
    setRefundDeadlineMinutes(null);
    setGameStatus("SCHEDULED");
    setGameStatusReason(null);
    setSeatFilters({
      section: "ALL",
      grade: "ALL",
      availableOnly: false,
      priceSort: "NONE",
    });
    setDesiredAdjacentCount(2);
    setSelectedSeatIds([]);
    setBatchHolding(false);
    setCancellingHoldSeatId(null);
    setActiveHoldSeatId(null);
    setRefundablePaymentRequests([]);
    setPaymentAction(null);
    setConfirmDialog(null);
  }, [parsedGameId]);

  useEffect(() => {
    if (!Number.isFinite(parsedGameId) || parsedGameId <= 0) {
      return;
    }

    const checkoutResult = consumeCheckoutResult(parsedGameId);
    if (!checkoutResult) {
      return;
    }

    const baseMessage =
      checkoutResult.checkoutResult === "SUCCESS"
        ? "결제 승인 처리 완료"
        : checkoutResult.checkoutResult === "FAIL"
        ? "결제 실패 처리 완료"
        : "결제 취소 처리 완료";

    const partialSuffix = checkoutResult.allApplied
      ? ""
      : ` (일부 미반영: ${checkoutResult.payments.length - checkoutResult.appliedCount}건)`;

    setHoldNotice(
      `${baseMessage} (${checkoutResult.appliedCount}/${checkoutResult.payments.length}건)${partialSuffix} · 좌석/결제 상태를 동기화했습니다.`
    );
    void loadSeats();
    void loadQueueStatus();
  }, [loadQueueStatus, loadSeats, parsedGameId]);

  const handleSeatEvent = useCallback(
    (event: SeatStatusEvent) => {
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
            setHoldNotice("Hold가 만료되었습니다.");
          } else if (event.eventType === "SEAT_RELEASED") {
            setHoldNotice("Hold가 해제되었습니다.");
          } else if (event.eventType === "RESERVATION_CONFIRMED") {
            setHoldNotice("예약이 확정되었습니다.");
          } else if (event.eventType === "PAYMENT_FAILED") {
            setHoldNotice("결제 실패로 Hold가 해제되었습니다.");
          }
        }
      }

      setLastEvent(`${event.eventType} (${event.eventId.slice(0, 8)})`);
    },
    []
  );

  const { connected } = useSeatEvents({
    gameId:
      Number.isFinite(parsedGameId) && parsedGameId > 0 && isSeatRoomAdmitted
        ? parsedGameId
        : null,
    onEvent: handleSeatEvent,
    onReconnect: handleReconnect,
  });

  const groupedSeats = useMemo(() => {
    if (seatFilters.priceSort === "NONE") {
      return groupSeatsBySectionRow(filteredSeats);
    }

    return [
      {
        key: seatFilters.priceSort === "LOW_FIRST" ? "낮은 가격순" : "높은 가격순",
        seats: filteredSeats,
      },
    ];
  }, [filteredSeats, seatFilters.priceSort]);

  return (
    <main className="app-shell">
      <header className="mb-6 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">seat realtime</p>
        <h1 className="section-title mt-3">경기 좌석 현황</h1>
        <p className="section-desc">경기 ID: {parsedGameId}</p>
        {gameStatus !== "SCHEDULED" ? (
          <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800">
            경기 상태: {toGameStatusLabel(gameStatus)}
            {gameStatusReason ? ` · ${gameStatusReason}` : ""}
          </div>
        ) : null}
        <p className="mt-2 text-sm text-ink-700">연결 상태: {connected ? "실시간 연결됨" : "연결 대기 중"}</p>
        <p className="mt-1 text-xs text-ink-600">최근 이벤트: {lastEvent}</p>
        <div className="mt-2 rounded-xl border border-line-200 bg-white/70 px-3 py-2">
          <p className="text-xs font-semibold uppercase tracking-[0.12em] text-ink-700">queue status</p>
          {queueStatus ? (
            <p className="mt-1 text-sm text-ink-800">
              순번 {queueStatus.queuePosition} · 예상 대기 {formatDuration(queueStatus.estimatedWaitSeconds)} ·
              입장 여유 {queueStatus.availablePermits}/{queueStatus.maxConcurrentPermits}
            </p>
          ) : (
            <p className="mt-1 text-sm text-ink-700">대기열 상태를 확인하는 중입니다.</p>
          )}
          {queueTokenState ? (
            <p className="mt-1 text-xs text-blue-700">
              {isSeatRoomAdmitted
                ? `좌석 선택방 입장 세션 만료까지 ${formatDuration(queueTokenRemainingSeconds)} 남았습니다.`
                : `대기열 세션 만료까지 ${formatDuration(queueTokenRemainingSeconds)} 남았습니다.`}
            </p>
          ) : (
            <p className="mt-1 text-xs text-ink-600">좌석 선택방 입장 세션이 없습니다. 필요 시 재진입을 눌러 발급하세요.</p>
          )}
          {queueStatusError ? <p className="mt-1 text-xs text-red-600">{queueStatusError}</p> : null}
          {queueReentryRequired ? (
            <p className="mt-1 text-xs text-amber-700">
              기존 좌석 선택방 세션이 만료되어 재진입이 필요합니다.
            </p>
          ) : null}
          {isWaitingForSeatRoom ? (
            <p className="mt-1 text-xs text-amber-700">
              현재 대기 중입니다. 순번이 되면 좌석 선택 화면이 활성화됩니다.
            </p>
          ) : null}
          <div className="mt-2 flex flex-wrap gap-2">
            <Button
              type="button"
              variant="ghost"
              onClick={() => void handleQueueReentry()}
              disabled={queueReentrying}
            >
              {queueReentrying ? "대기열 재진입 처리 중..." : "대기열 재진입"}
            </Button>
            <Button
              type="button"
              variant="ghost"
              onClick={() => void loadQueueStatus()}
            >
              대기열 상태 새로고침
            </Button>
          </div>
        </div>
        <p className="mt-1 text-xs text-ink-700">
          {refundDeadlineMinutes === null
            ? "취소/환불 정책: 서버 정책을 불러오는 중입니다."
            : `취소/환불 정책: 경기 시작 ${refundDeadlineMinutes}분 전까지 취소/환불 가능합니다.`}
        </p>
        <div className="mt-2 max-w-lg">
          <label htmlFor="captcha-token" className="mb-1 block text-xs font-medium text-ink-700">
            CAPTCHA 토큰 (운영에서 CAPTCHA 활성화 시 필요)
          </label>
          <Input
            id="captcha-token"
            value={captchaToken}
            onChange={(event) => setCaptchaToken(event.target.value)}
            placeholder="캡차 토큰을 입력하세요"
            autoComplete="off"
          />
        </div>

        <div className="mt-4 rounded-2xl border border-brand-100 bg-white/80 p-4">
          <div className="flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
            <div>
              <p className="text-sm font-semibold text-ink-900">
                선택 좌석 ({selectedSeatIds.length}/{maxSelectableSeatCount})
              </p>
              <p className="mt-1 text-xs text-ink-700">
                {selectedSeatSummary.seats.length > 0
                  ? selectedSeatSummary.seats.map(formatSeatLabel).join(", ")
                  : "좌석을 선택하면 이곳에 표시됩니다."}
              </p>
              <p className="mt-1 text-xs font-semibold text-brand-700">
                결제 예정 금액: {formatCurrency(selectedSeatSummary.totalPrice)}
              </p>
            </div>
            <Button
              type="button"
              onClick={() => void handleBatchHold()}
              disabled={
                selectedSeatIds.length === 0 ||
                batchHolding ||
                cancellingHoldSeatId !== null ||
                paymentAction !== null ||
                queueReentrying ||
                queueReentryRequired ||
                !isSeatRoomAdmitted ||
                isGameCanceled
              }
            >
              {batchHolding
                ? "선택 좌석 Hold 처리 중..."
                : `선택 좌석 Hold 확정 (${selectedSeatIds.length}석)`}
            </Button>
          </div>
        </div>

        {myHeldSeats.length > 0 ? (
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <p className="text-sm font-medium text-blue-900">
              내 Hold 좌석 ({myHeldSeats.length}/{MAX_HOLD_COUNT}):{" "}
              {myHeldSeats
                .map((seat) => `${seat.seatId}번 (${toRemainingSeconds(seat.holdExpiresAt)}초)`)
                .join(", ")}
            </p>
            <p className="text-xs text-ink-700">내 Hold 좌석을 다시 클릭하면 해당 Hold를 해제합니다.</p>

            <Button
              type="button"
              variant="ghost"
              onClick={() => void handleReleaseHold()}
              disabled={
                activeHoldSeat === null ||
                cancellingHoldSeatId !== null ||
                batchHolding ||
                paymentAction !== null
              }
            >
              {cancellingHoldSeatId !== null ? "해제 중..." : "선택 Hold 취소"}
            </Button>
            <Button
              type="button"
              onClick={() => void handlePaymentEntry()}
              disabled={
                paymentAction !== null ||
                cancellingHoldSeatId !== null ||
                batchHolding ||
                myHeldSeats.length === 0 ||
                selectedSeatIds.length > 0 ||
                isGameCanceled
              }
            >
              {paymentAction === "ENTRY"
                ? "결제창 이동 중..."
                : `결제창 이동 (${myHeldSeats.length}석)`}
            </Button>
          </div>
        ) : null}

        {refundablePaymentRequests.length > 0 ? (
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <p className="text-sm font-medium text-ink-900">
              최근 결제 완료 좌석 ({refundablePaymentRequests.length}석):{" "}
              {refundablePaymentRequests
                .map((entry) => `${entry.seatId}번`)
                .join(", ")}
            </p>
            <Button
              type="button"
              variant="ghost"
              onClick={openPaymentRefundConfirm}
              disabled={paymentAction !== null}
            >
              {paymentAction === "REFUND"
                ? "환불 처리 중..."
                : "최근 결제 취소/환불"}
            </Button>
            <p className="text-xs text-ink-700">
              환불 마감 시간이 지나면 취소가 거절될 수 있습니다.
            </p>
          </div>
        ) : null}

        {refundablePaymentRequests.length > 0 ? (
          <p className="mt-1 text-xs text-ink-600">
            환불 가능 요청 ID:{" "}
            {refundablePaymentRequests
              .map((entry) => `${entry.seatId}번(${entry.paymentRequestId.slice(0, 12)}...)`)
              .join(", ")}
          </p>
        ) : null}
      </header>

      <div className="mb-4 flex gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/tickets">
          <Button type="button" variant="ghost">
            내 티켓
          </Button>
        </Link>
        <Link to="/bookings">
          <Button type="button" variant="ghost">
            마이 예매
          </Button>
        </Link>
        <Button type="button" onClick={() => void loadSeats()}>
          좌석 새로고침
        </Button>
      </div>

      {error ? <p className="mb-2 text-sm text-red-600">{error}</p> : null}
      {batchHolding ? (
        <p className="mb-2 text-sm text-ink-700">선택 좌석 Batch Hold 처리 중입니다...</p>
      ) : null}
      {holdNotice ? <p className="mb-2 text-sm text-blue-700">{holdNotice}</p> : null}
      {holdError ? <p className="mb-4 text-sm text-red-600">{holdError}</p> : null}

      {isSeatRoomAdmitted && !isGameCanceled ? (
        <section className="mb-4 grid gap-4 xl:grid-cols-[1.2fr_0.8fr]">
          <Card
            title="좌석 필터"
            description="구역, 등급, 가격 기준으로 좌석을 빠르게 좁혀봅니다."
          >
            <div className="grid gap-3 md:grid-cols-4">
              <label className="text-sm font-medium text-ink-800">
                구역
                <select
                  className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={seatFilters.section}
                  onChange={(event) => updateSeatFilter("section", event.target.value)}
                >
                  <option value="ALL">전체 구역</option>
                  {seatFilterOptions.sections.map((section) => (
                    <option key={section} value={section}>
                      {section}
                    </option>
                  ))}
                </select>
              </label>

              <label className="text-sm font-medium text-ink-800">
                등급
                <select
                  className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={seatFilters.grade}
                  onChange={(event) => updateSeatFilter("grade", event.target.value)}
                >
                  <option value="ALL">전체 등급</option>
                  {seatFilterOptions.grades.map((grade) => (
                    <option key={grade} value={grade}>
                      {grade}
                    </option>
                  ))}
                </select>
              </label>

              <label className="text-sm font-medium text-ink-800">
                가격 정렬
                <select
                  className="mt-1 h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={seatFilters.priceSort}
                  onChange={handlePriceSortChange}
                >
                  <option value="NONE">좌석순</option>
                  <option value="LOW_FIRST">낮은 가격순</option>
                  <option value="HIGH_FIRST">높은 가격순</option>
                </select>
              </label>

              <div className="flex flex-col justify-end gap-2">
                <label className="flex items-center gap-2 text-sm font-medium text-ink-800">
                  <input
                    type="checkbox"
                    checked={seatFilters.availableOnly}
                    onChange={(event) => updateSeatFilter("availableOnly", event.target.checked)}
                  />
                  선택 가능 좌석만
                </label>
                <Button type="button" variant="ghost" onClick={resetSeatFilters}>
                  필터 초기화
                </Button>
              </div>
            </div>

            <div className="mt-4 flex flex-wrap gap-2 text-xs text-ink-700">
              <span>전체 {seats.length}석</span>
              <span>표시 {filteredSeats.length}석</span>
              <span>선택 가능 {availableSeatCount}석</span>
            </div>

            <div className="mt-4 flex flex-wrap gap-3 text-xs font-semibold">
              <span className="rounded-full bg-emerald-200 px-3 py-1 text-emerald-900">
                선택 가능
              </span>
              <span className="rounded-full bg-sky-600 px-3 py-1 text-white">
                내 선택
              </span>
              <span className="rounded-full bg-blue-300 px-3 py-1 text-blue-900">내 Hold</span>
              <span className="rounded-full bg-amber-200 px-3 py-1 text-amber-900">
                선점 중
              </span>
              <span className="rounded-full bg-red-300 px-3 py-1 text-red-900">예매 완료</span>
            </div>
          </Card>

          <Card
            title="연석 추천"
            description={`같은 구역/행에서 연속된 좌석을 최대 ${MAX_HOLD_COUNT}석까지 추천합니다.`}
          >
            <div className="flex flex-wrap items-center gap-2">
              <label className="text-sm font-medium text-ink-800">
                원하는 좌석 수
                <select
                  className="ml-2 h-10 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                  value={desiredAdjacentCount}
                  onChange={(event) => setDesiredAdjacentCount(Number(event.target.value))}
                  disabled={maxSelectableSeatCount === 0}
                >
                  {Array.from({ length: Math.max(1, maxSelectableSeatCount) }, (_, index) => index + 1).map(
                    (count) => (
                      <option key={count} value={count}>
                        {count}석
                      </option>
                    )
                  )}
                </select>
              </label>
              <span className="text-xs text-ink-600">
                남은 선택 가능 수: {maxSelectableSeatCount}석
              </span>
            </div>

            {maxSelectableSeatCount === 0 ? (
              <p className="mt-3 text-sm text-ink-700">
                이미 최대 {MAX_HOLD_COUNT}석을 Hold 중입니다. Hold를 해제하면 추천을 다시 볼 수 있습니다.
              </p>
            ) : adjacentRecommendations.length === 0 ? (
              <p className="mt-3 text-sm text-ink-700">조건에 맞는 연석 후보가 없습니다.</p>
            ) : (
              <ul className="mt-3 space-y-2">
                {adjacentRecommendations.map((recommendation) => (
                  <li
                    key={recommendation.key}
                    className="rounded-xl border border-line-200 bg-slate-50 p-3"
                  >
                    <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
                      <div>
                        <p className="text-sm font-semibold text-ink-900">
                          {recommendation.section}-{recommendation.rowLabel}행 ·{" "}
                          {recommendation.seats.map((seat) => `${seat.seatNumber}번`).join(", ")}
                        </p>
                        <p className="text-xs text-ink-700">
                          총 {formatCurrency(recommendation.totalPrice)}
                        </p>
                      </div>
                      <Button
                        type="button"
                        variant="ghost"
                        aria-label={`${recommendation.section}-${recommendation.rowLabel}행 ${recommendation.seats
                          .map((seat) => `${seat.seatNumber}번`)
                          .join(", ")} 추천 좌석 선택`}
                        onClick={() => selectRecommendedSeats(recommendation.seats)}
                      >
                        추천 좌석 선택
                      </Button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </Card>
        </section>
      ) : null}

      {isGameCanceled ? (
        <Card title="경기 취소됨">
          <p className="text-sm text-ink-700">
            이 경기는 취소 처리되어 좌석 선택과 결제 진입이 중지되었습니다.
            {gameStatusReason ? ` 사유: ${gameStatusReason}` : ""}
          </p>
        </Card>
      ) : !isSeatRoomAdmitted ? (
        <Card title="좌석 선택방 대기 중">
          <p className="text-sm text-ink-700">
            좌석 선택방 입장 가능 인원이 찰 때까지 대기 중입니다. 입장 순서가 되면 좌석 선택 화면이
            자동으로 활성화됩니다.
          </p>
          {queueStatus ? (
            <p className="mt-2 text-sm text-ink-800">
              현재 순번 {queueStatus.queuePosition} · 예상 대기 {formatDuration(queueStatus.estimatedWaitSeconds)}
            </p>
          ) : null}
        </Card>
      ) : (
        <section className="grid gap-4">
          {filteredSeats.length === 0 ? (
            <Card title="표시할 좌석이 없습니다">
              <p className="text-sm text-ink-700">
                현재 필터 조건에 맞는 좌석이 없습니다. 필터를 초기화하거나 다른 조건을 선택해 주세요.
              </p>
            </Card>
          ) : null}
          {groupedSeats.map((group) => (
            <Card key={group.key} title={group.key}>
              <div className="flex flex-wrap gap-2">
                {group.seats.map((seat) => {
                  const isMine = seat.heldByMe;
                  const isActiveSeat = activeHoldSeat?.seatId === seat.seatId;
                  const isSelected = selectedSeatIds.includes(seat.seatId);
                  const holdLimitReached =
                    myHeldSeats.length + selectedSeatIds.length >= MAX_HOLD_COUNT;

                  const canToggleMyHold =
                    isMine &&
                    seat.status === "HELD" &&
                    seat.holdReservationId !== null &&
                    !batchHolding &&
                    cancellingHoldSeatId === null &&
                    paymentAction === null &&
                    isSeatRoomAdmitted &&
                    !isGameCanceled;

                  const canHoldNewSeat =
                    !isMine &&
                    seat.status === "AVAILABLE" &&
                    (!holdLimitReached || isSelected) &&
                    !batchHolding &&
                    cancellingHoldSeatId === null &&
                    paymentAction === null &&
                    isSeatRoomAdmitted &&
                    !isGameCanceled;

                  const canSelect = canToggleMyHold || canHoldNewSeat;
                  const isDisabled = !canSelect;

                  const disabledReason =
                    batchHolding
                      ? "Batch Hold 처리 중"
                      : isGameCanceled
                        ? "취소된 경기"
                        : !isSeatRoomAdmitted
                          ? "좌석 선택방 입장 전"
                          : cancellingHoldSeatId !== null
                            ? "Hold 해제 처리 중"
                            : paymentAction !== null
                              ? "결제 처리 중"
                              : !isMine && seat.status === "AVAILABLE" && holdLimitReached
                                ? `최대 ${MAX_HOLD_COUNT}개 Hold까지 가능`
                                : isMine && seat.holdReservationId === null
                                  ? "해제 정보 없음"
                                  : seat.status !== "AVAILABLE" && !isMine
                                    ? "선택 불가 상태"
                                    : "";

                return (
                  <button
                    key={seat.seatId}
                    type="button"
                    className={`min-h-10 min-w-10 rounded-xl px-3 py-2 text-xs font-semibold transition-opacity ${
                      isSelected ? "bg-sky-600 text-white" : seatColor(seat.status, isMine)
                    } ${
                      isMine || isSelected || isActiveSeat
                        ? "ring-2 ring-blue-600 ring-offset-2 ring-offset-white"
                        : ""
                    } ${
                      isDisabled ? "cursor-not-allowed opacity-70" : "hover:opacity-90"
                    }`}
                    title={`status=${toSeatStatusLabel(seat.status)}, grade=${seat.grade}, price=${seat.price}${
                      disabledReason ? `, reason=${disabledReason}` : ""
                    }`}
                    onClick={() => void handleSeatClick(seat)}
                    disabled={isDisabled}
                  >
                    {seat.seatNumber}
                  </button>
                );
                })}
              </div>
            </Card>
          ))}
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
