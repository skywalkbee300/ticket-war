import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  assignAdminGroupBookingRequestApi,
  blockAdminGroupBookingRequestApi,
  cancelAdminSpecialBookingApi,
  confirmAdminGroupBookingPaymentApi,
  createAdminSpecialBookingApi,
  expireAdminGroupBookingPaymentRequestsApi,
  extendAdminGroupBookingBlockApi,
  getAdminGroupBookingRequestsApi,
  getAdminSpecialBookingsApi,
  recommendAdminGroupBookingSeatsApi,
  releaseAdminGroupBookingBlockApi,
  rejectAdminGroupBookingRequestApi,
} from "@/features/sales-channel/api/sales-channel-api";
import { useAuth } from "@/features/auth/model";
import { hasAnyRole } from "@/features/auth/model/role-permissions";
import type {
  AdminGroupBookingRecommendationResponse,
  AdminSpecialBookingItem,
  GroupBookingRequestItem,
} from "@/features/sales-channel/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

function parsePositiveInt(value: string): number | null {
  const parsed = Number(value.trim());
  return Number.isInteger(parsed) && parsed > 0 ? parsed : null;
}

function parseOptionalPrice(value: string): number | null {
  const trimmed = value.trim();
  if (!trimmed) {
    return null;
  }
  const parsed = Number(trimmed);
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : null;
}

function parseSeatIds(value: string): number[] {
  return Array.from(
    new Set(
      value
        .split(/[\s,\n\r]+/)
        .map((token) => Number(token.trim()))
        .filter((seatId) => Number.isInteger(seatId) && seatId > 0)
    )
  );
}

function formatDate(value: string | null): string {
  if (!value) {
    return "-";
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString();
}

export function AdminSalesChannelPage() {
  const { role } = useAuth();
  const canManageGroupBookings = hasAnyRole(role, ["OPS_ADMIN", "PAYMENT_ADMIN"]);
  const [groupRequests, setGroupRequests] = useState<GroupBookingRequestItem[]>([]);
  const [specialBookings, setSpecialBookings] = useState<AdminSpecialBookingItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [assignRequestId, setAssignRequestId] = useState("");
  const [assignSeatIds, setAssignSeatIds] = useState("");
  const [assignPrice, setAssignPrice] = useState("");
  const [assignReason, setAssignReason] = useState("");

  const [recommendRequestId, setRecommendRequestId] = useState("");
  const [recommendations, setRecommendations] =
    useState<AdminGroupBookingRecommendationResponse | null>(null);

  const [blockRequestId, setBlockRequestId] = useState("");
  const [blockSeatIds, setBlockSeatIds] = useState("");
  const [blockPrice, setBlockPrice] = useState("");
  const [blockExpiresInMinutes, setBlockExpiresInMinutes] = useState("120");
  const [blockReason, setBlockReason] = useState("");

  const [blockActionRequestId, setBlockActionRequestId] = useState("");
  const [blockActionMinutes, setBlockActionMinutes] = useState("120");
  const [blockActionReason, setBlockActionReason] = useState("");

  const [rejectRequestId, setRejectRequestId] = useState("");
  const [rejectReason, setRejectReason] = useState("");

  const [boxGameId, setBoxGameId] = useState("");
  const [boxSeatId, setBoxSeatId] = useState("");
  const [boxUserId, setBoxUserId] = useState("");
  const [boxPrice, setBoxPrice] = useState("");
  const [boxReason, setBoxReason] = useState("");
  const [cancelReservationId, setCancelReservationId] = useState("");
  const [cancelReason, setCancelReason] = useState("");

  const loadPage = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [groupResponse, specialResponse] = await Promise.all([
        getAdminGroupBookingRequestsApi(),
        getAdminSpecialBookingsApi({ channel: "BOX_OFFICE" }),
      ]);
      setGroupRequests(groupResponse.requests);
      setSpecialBookings(specialResponse.bookings);
    } catch (loadError) {
      setError(getApiErrorMessage(loadError, "판매 채널 운영 정보를 불러오지 못했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadPage();
  }, [loadPage]);

  const handleAssign = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const requestId = parsePositiveInt(assignRequestId);
      const seatIds = parseSeatIds(assignSeatIds);
      const price = parseOptionalPrice(assignPrice);
      const reason = assignReason.trim();

      if (!requestId || seatIds.length === 0 || !reason) {
        setError("배정할 신청 ID, 좌석 ID, 사유를 입력해 주세요.");
        return;
      }

      try {
        await assignAdminGroupBookingRequestApi(requestId, { seatIds, price, reason });
        setMessage("단체 관람 좌석 배정과 발권이 완료되었습니다.");
        setError(null);
        await loadPage();
      } catch (assignError) {
        setError(getApiErrorMessage(assignError, "단체 관람 좌석 배정 중 오류가 발생했습니다."));
      }
    },
    [assignPrice, assignReason, assignRequestId, assignSeatIds, loadPage]
  );

  const handleRecommend = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const requestId = parsePositiveInt(recommendRequestId);
      if (!requestId) {
        setError("추천을 조회할 신청 ID를 입력해 주세요.");
        return;
      }

      try {
        const response = await recommendAdminGroupBookingSeatsApi(requestId);
        setRecommendations(response);
        setMessage("단체 좌석 추천안을 불러왔습니다.");
        setError(null);
      } catch (recommendError) {
        setError(getApiErrorMessage(recommendError, "단체 좌석 추천안을 불러오지 못했습니다."));
      }
    },
    [recommendRequestId]
  );

  const handleBlock = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const requestId = parsePositiveInt(blockRequestId);
      const seatIds = parseSeatIds(blockSeatIds);
      const price = parseOptionalPrice(blockPrice);
      const expiresInMinutes = parsePositiveInt(blockExpiresInMinutes);
      const reason = blockReason.trim();

      if (!requestId || seatIds.length === 0 || !reason) {
        setError("블록할 신청 ID, 좌석 ID, 사유를 입력해 주세요.");
        return;
      }

      try {
        await blockAdminGroupBookingRequestApi(requestId, {
          seatIds,
          price,
          expiresInMinutes,
          reason,
        });
        setMessage("단체 좌석을 임시 블록하고 결제 요청 상태로 전환했습니다.");
        setError(null);
        await loadPage();
      } catch (blockError) {
        setError(getApiErrorMessage(blockError, "단체 좌석 임시 블록 중 오류가 발생했습니다."));
      }
    },
    [blockExpiresInMinutes, blockPrice, blockReason, blockRequestId, blockSeatIds, loadPage]
  );

  const handleBlockAction = useCallback(
    async (action: "CONFIRM" | "RELEASE" | "EXTEND") => {
      const requestId = parsePositiveInt(blockActionRequestId);
      const reason = blockActionReason.trim();
      const expiresInMinutes = parsePositiveInt(blockActionMinutes);
      if (!requestId || !reason) {
        setError("처리할 신청 ID와 사유를 입력해 주세요.");
        return;
      }

      try {
        if (action === "CONFIRM") {
          await confirmAdminGroupBookingPaymentApi(requestId, { reason });
          setMessage("단체 결제 완료를 확인하고 티켓을 발권했습니다.");
        } else if (action === "RELEASE") {
          await releaseAdminGroupBookingBlockApi(requestId, { reason });
          setMessage("단체 좌석 블록을 해제했습니다.");
        } else {
          await extendAdminGroupBookingBlockApi(requestId, { expiresInMinutes, reason });
          setMessage("단체 좌석 블록 만료 시간을 연장했습니다.");
        }
        setError(null);
        await loadPage();
      } catch (actionError) {
        setError(getApiErrorMessage(actionError, "단체 블록 상태 처리 중 오류가 발생했습니다."));
      }
    },
    [blockActionMinutes, blockActionReason, blockActionRequestId, loadPage]
  );

  const handleExpirePaymentRequests = useCallback(async () => {
    try {
      const expiredCount = await expireAdminGroupBookingPaymentRequestsApi();
      setMessage(`만료된 단체 결제 요청 ${expiredCount}건을 정리했습니다.`);
      setError(null);
      await loadPage();
    } catch (expireError) {
      setError(getApiErrorMessage(expireError, "단체 결제 요청 만료 처리 중 오류가 발생했습니다."));
    }
  }, [loadPage]);

  const handleReject = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const requestId = parsePositiveInt(rejectRequestId);
      const reason = rejectReason.trim();
      if (!requestId || !reason) {
        setError("거절할 신청 ID와 사유를 입력해 주세요.");
        return;
      }

      try {
        await rejectAdminGroupBookingRequestApi(requestId, { reason });
        setMessage("단체 관람 신청을 거절 처리했습니다.");
        setError(null);
        await loadPage();
      } catch (rejectError) {
        setError(getApiErrorMessage(rejectError, "단체 관람 거절 처리 중 오류가 발생했습니다."));
      }
    },
    [loadPage, rejectReason, rejectRequestId]
  );

  const handleBoxOfficeIssue = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const gameId = parsePositiveInt(boxGameId);
      const seatId = parsePositiveInt(boxSeatId);
      const userId = parsePositiveInt(boxUserId);
      const price = parseOptionalPrice(boxPrice);
      const reason = boxReason.trim();

      if (!gameId || !seatId || !userId || !reason) {
        setError("현장 발권에 필요한 경기 ID, 좌석 ID, 사용자 ID, 사유를 입력해 주세요.");
        return;
      }

      try {
        await createAdminSpecialBookingApi({
          gameId,
          seatId,
          userId,
          channel: "BOX_OFFICE",
          price,
          reason,
        });
        setMessage("현장 발권이 완료되었습니다.");
        setError(null);
        await loadPage();
      } catch (issueError) {
        setError(getApiErrorMessage(issueError, "현장 발권 중 오류가 발생했습니다."));
      }
    },
    [boxGameId, boxPrice, boxReason, boxSeatId, boxUserId, loadPage]
  );

  const handleSpecialBookingCancel = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const reservationId = parsePositiveInt(cancelReservationId);
      const reason = cancelReason.trim();

      if (!reservationId || !reason) {
        setError("취소할 예약 ID와 사유를 입력해 주세요.");
        return;
      }

      try {
        await cancelAdminSpecialBookingApi(reservationId, { reason });
        setMessage("특수/현장 예매가 취소되었습니다. 재발권이 필요하면 새 현장 발권을 진행해 주세요.");
        setError(null);
        await loadPage();
      } catch (cancelError) {
        setError(getApiErrorMessage(cancelError, "특수/현장 예매 취소 중 오류가 발생했습니다."));
      }
    },
    [cancelReason, cancelReservationId, loadPage]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">admin</p>
        <h1 className="section-title mt-3">판매 채널 운영 콘솔</h1>
        <p className="section-desc">
          단체 관람 신청을 검토하고, 현장 예매/매표소 발권을 운영합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">
            운영 수동조치
          </Button>
        </Link>
        <Link to="/admin/audit-logs">
          <Button type="button" variant="ghost">
            감사로그
          </Button>
        </Link>
      </div>

      {message ? <p className="mb-3 text-sm text-green-700">{message}</p> : null}
      {error ? <p className="mb-3 text-sm text-red-600">{error}</p> : null}

      <section className="grid gap-4">
        <Card title="단체 관람 신청 목록" description="검토 대기 신청을 확인하고 좌석 배정으로 발권합니다.">
          {loading ? <p className="text-sm text-ink-600">불러오는 중...</p> : null}
          <ul className="grid gap-3 md:grid-cols-2">
            {groupRequests.map((request) => (
              <li key={request.requestId} className="rounded-xl border border-line-200 p-3">
                <p className="font-semibold text-ink-900">
                  #{request.requestId} · {request.status} · {request.requestedSeatCount}석
                </p>
                <p className="mt-1 text-sm text-ink-700">
                  userId {request.userId} · {request.homeTeam} vs {request.awayTeam}
                </p>
                <p className="text-xs text-ink-500">
                  {request.stadiumName} · {formatDate(request.startsAt)}
                </p>
                <p className="mt-2 text-xs text-ink-600">
                  희망: {request.preferredSection ?? "-"} / {request.preferredGrade ?? "-"} / 예산{" "}
                  {request.budgetPerSeat?.toLocaleString() ?? "-"}원
                </p>
                {request.assignedReservationIds.length > 0 ? (
                  <p className="mt-2 text-xs text-green-700">
                    배정 예약: {request.assignedReservationIds.join(", ")}
                  </p>
                ) : null}
                {request.expiresAt ? (
                  <p className="mt-1 text-xs text-amber-700">
                    결제/블록 만료: {formatDate(request.expiresAt)}
                  </p>
                ) : null}
              </li>
            ))}
          </ul>
        </Card>

        {canManageGroupBookings ? (
          <div className="grid gap-4">
            <Card
              title="단체 좌석 추천/임시 블록"
              description="요청 조건에 맞는 후보 좌석을 추천받고, 승인 전 좌석을 임시 확보합니다."
            >
              <form className="grid gap-3 md:grid-cols-[220px_auto]" onSubmit={handleRecommend}>
                <FormField label="추천 조회 신청 ID" htmlFor="recommendRequestId">
                  <Input
                    id="recommendRequestId"
                    type="number"
                    min={1}
                    value={recommendRequestId}
                    onChange={(event) => setRecommendRequestId(event.target.value)}
                  />
                </FormField>
                <div className="flex items-end">
                  <Button type="submit">추천안 조회</Button>
                </div>
              </form>

              {recommendations ? (
                <div className="mt-4 grid gap-3">
                  <p className="text-sm font-semibold text-ink-900">
                    신청 #{recommendations.requestId} 추천안 ({recommendations.requestedSeatCount}석)
                  </p>
                  {recommendations.options.length === 0 ? (
                    <p className="text-sm text-ink-600">조건에 맞는 추천 좌석이 없습니다.</p>
                  ) : null}
                  <div className="grid gap-3 lg:grid-cols-3">
                    {recommendations.options.map((option) => (
                      <div key={option.optionId} className="rounded-xl border border-line-200 p-3">
                        <p className="font-semibold text-ink-900">
                          {option.summary} {option.split ? "(분할)" : "(연속)"}
                        </p>
                        <p className="mt-1 text-xs text-ink-600">
                          총 {option.totalPrice.toLocaleString()}원 · 좌석{" "}
                          {option.seats.map((seat) => seat.seatId).join(", ")}
                        </p>
                        <p className="mt-1 text-xs text-ink-600">
                          {option.seats
                            .map(
                              (seat) =>
                                `${seat.section} ${seat.rowLabel}열 ${seat.seatNumber}번 ${seat.grade}`
                            )
                            .join(" / ")}
                        </p>
                        <Button
                          type="button"
                          className="mt-3"
                          variant="ghost"
                          onClick={() => {
                            setBlockRequestId(String(recommendations.requestId));
                            setBlockSeatIds(option.seats.map((seat) => seat.seatId).join("\n"));
                          }}
                        >
                          이 추천안으로 블록 준비
                        </Button>
                      </div>
                    ))}
                  </div>
                </div>
              ) : null}

              <form className="mt-5 grid gap-3 md:grid-cols-2" onSubmit={handleBlock}>
                <FormField label="블록 신청 ID" htmlFor="blockRequestId">
                  <Input
                    id="blockRequestId"
                    type="number"
                    min={1}
                    value={blockRequestId}
                    onChange={(event) => setBlockRequestId(event.target.value)}
                  />
                </FormField>
                <FormField label="블록 만료(분)" htmlFor="blockExpiresInMinutes">
                  <Input
                    id="blockExpiresInMinutes"
                    type="number"
                    min={1}
                    value={blockExpiresInMinutes}
                    onChange={(event) => setBlockExpiresInMinutes(event.target.value)}
                  />
                </FormField>
                <FormField label="좌석 ID 목록" htmlFor="blockSeatIds">
                  <textarea
                    id="blockSeatIds"
                    className="min-h-24 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                    value={blockSeatIds}
                    onChange={(event) => setBlockSeatIds(event.target.value)}
                    placeholder={"101\n102\n103"}
                  />
                </FormField>
                <div className="grid gap-3">
                  <FormField label="좌석당 가격" htmlFor="blockPrice">
                    <Input
                      id="blockPrice"
                      type="number"
                      min={0}
                      value={blockPrice}
                      onChange={(event) => setBlockPrice(event.target.value)}
                      placeholder="비우면 좌석 가격"
                    />
                  </FormField>
                  <FormField label="블록 사유" htmlFor="blockReason">
                    <Input
                      id="blockReason"
                      value={blockReason}
                      onChange={(event) => setBlockReason(event.target.value)}
                    />
                  </FormField>
                  <Button type="submit">단체 좌석 임시 블록</Button>
                </div>
              </form>
            </Card>

            <Card
              title="단체 결제 요청 처리"
              description="임시 블록된 단체 신청을 결제 완료, 연장, 해제로 처리합니다."
            >
              <div className="grid gap-3 md:grid-cols-3">
                <FormField label="신청 ID" htmlFor="blockActionRequestId">
                  <Input
                    id="blockActionRequestId"
                    type="number"
                    min={1}
                    value={blockActionRequestId}
                    onChange={(event) => setBlockActionRequestId(event.target.value)}
                  />
                </FormField>
                <FormField label="연장 시간(분)" htmlFor="blockActionMinutes">
                  <Input
                    id="blockActionMinutes"
                    type="number"
                    min={1}
                    value={blockActionMinutes}
                    onChange={(event) => setBlockActionMinutes(event.target.value)}
                  />
                </FormField>
                <FormField label="처리 사유" htmlFor="blockActionReason">
                  <Input
                    id="blockActionReason"
                    value={blockActionReason}
                    onChange={(event) => setBlockActionReason(event.target.value)}
                  />
                </FormField>
              </div>
              <div className="mt-3 flex flex-wrap gap-2">
                <Button type="button" onClick={() => void handleBlockAction("CONFIRM")}>
                  결제 완료/티켓 발권
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  onClick={() => void handleBlockAction("EXTEND")}
                >
                  블록 연장
                </Button>
                <Button
                  type="button"
                  className="bg-red-600 hover:bg-red-700"
                  onClick={() => void handleBlockAction("RELEASE")}
                >
                  블록 해제
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  onClick={() => void handleExpirePaymentRequests()}
                >
                  만료 결제 요청 정리
                </Button>
              </div>
            </Card>

            <div className="grid gap-4 lg:grid-cols-2">
              <Card
                title="단체 좌석 즉시 배정"
                description="기존 방식입니다. 좌석을 즉시 배정하고 발권합니다."
              >
                <form className="space-y-3" onSubmit={handleAssign}>
                  <FormField label="신청 ID" htmlFor="assignRequestId">
                    <Input
                      id="assignRequestId"
                      type="number"
                      min={1}
                      value={assignRequestId}
                      onChange={(event) => setAssignRequestId(event.target.value)}
                    />
                  </FormField>
                  <FormField label="좌석 ID 목록" htmlFor="assignSeatIds">
                    <textarea
                      id="assignSeatIds"
                      className="min-h-24 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                      value={assignSeatIds}
                      onChange={(event) => setAssignSeatIds(event.target.value)}
                      placeholder={"101\n102\n103"}
                    />
                  </FormField>
                  <div className="grid gap-3 md:grid-cols-2">
                    <FormField label="좌석당 가격" htmlFor="assignPrice">
                      <Input
                        id="assignPrice"
                        type="number"
                        min={0}
                        value={assignPrice}
                        onChange={(event) => setAssignPrice(event.target.value)}
                        placeholder="비우면 좌석 가격"
                      />
                    </FormField>
                    <FormField label="배정 사유" htmlFor="assignReason">
                      <Input
                        id="assignReason"
                        value={assignReason}
                        onChange={(event) => setAssignReason(event.target.value)}
                      />
                    </FormField>
                  </div>
                  <Button type="submit">단체 좌석 즉시 배정/발권</Button>
                </form>
              </Card>

              <Card title="단체 신청 거절" description="좌석 부족, 정책 불일치 등 운영 사유를 기록합니다.">
                <form className="space-y-3" onSubmit={handleReject}>
                  <FormField label="신청 ID" htmlFor="rejectRequestId">
                    <Input
                      id="rejectRequestId"
                      type="number"
                      min={1}
                      value={rejectRequestId}
                      onChange={(event) => setRejectRequestId(event.target.value)}
                    />
                  </FormField>
                  <FormField label="거절 사유" htmlFor="rejectReason">
                    <Input
                      id="rejectReason"
                      value={rejectReason}
                      onChange={(event) => setRejectReason(event.target.value)}
                    />
                  </FormField>
                  <Button type="submit" className="bg-red-600 hover:bg-red-700">
                    신청 거절
                  </Button>
                </form>
              </Card>
            </div>
          </div>
        ) : (
          <Card
            title="단체 관람 관리 권한 안내"
            description="단체 좌석 배정/거절은 운영 또는 결제 관리자 권한이 필요합니다."
          >
            <p className="text-sm text-ink-600">
              매표소 담당자는 현장 발권과 현장/특수 예매 취소만 처리할 수 있습니다.
            </p>
          </Card>
        )}

        <Card
          title="현장 예매/매표소 발권"
          description="BOX_OFFICE 채널로 좌석을 즉시 발권합니다."
        >
          <form className="grid gap-3 md:grid-cols-3" onSubmit={handleBoxOfficeIssue}>
            <FormField label="경기 ID" htmlFor="boxGameId">
              <Input
                id="boxGameId"
                type="number"
                min={1}
                value={boxGameId}
                onChange={(event) => setBoxGameId(event.target.value)}
              />
            </FormField>
            <FormField label="좌석 ID" htmlFor="boxSeatId">
              <Input
                id="boxSeatId"
                type="number"
                min={1}
                value={boxSeatId}
                onChange={(event) => setBoxSeatId(event.target.value)}
              />
            </FormField>
            <FormField label="사용자 ID" htmlFor="boxUserId">
              <Input
                id="boxUserId"
                type="number"
                min={1}
                value={boxUserId}
                onChange={(event) => setBoxUserId(event.target.value)}
              />
            </FormField>
            <FormField label="가격" htmlFor="boxPrice">
              <Input
                id="boxPrice"
                type="number"
                min={0}
                value={boxPrice}
                onChange={(event) => setBoxPrice(event.target.value)}
                placeholder="비우면 좌석 가격"
              />
            </FormField>
            <FormField label="발권 사유" htmlFor="boxReason">
              <Input
                id="boxReason"
                value={boxReason}
                onChange={(event) => setBoxReason(event.target.value)}
              />
            </FormField>
            <div className="flex items-end">
              <Button type="submit">현장 발권</Button>
            </div>
          </form>

          <div className="mt-4">
            <p className="mb-2 text-sm font-semibold text-ink-900">최근 현장 발권</p>
            <ul className="space-y-2">
              {specialBookings.slice(0, 5).map((booking) => (
                <li
                  key={booking.reservationId}
                  className="rounded-lg border border-line-200 bg-slate-50 p-3 text-sm text-ink-700"
                >
                  #{booking.reservationId} · game {booking.gameId} · seat {booking.seatId} · user{" "}
                  {booking.userId} · {booking.reservationStatus}
                </li>
              ))}
            </ul>
          </div>
        </Card>

        <Card
          title="현장/특수 예매 취소"
          description="예약 ID 기준으로 발권된 특수 예매를 취소합니다. 재발권은 취소 후 새 발권으로 처리합니다."
        >
          <form
            className="grid gap-3 md:grid-cols-[220px_1fr_auto]"
            onSubmit={handleSpecialBookingCancel}
          >
            <FormField label="예약 ID" htmlFor="cancelReservationId">
              <Input
                id="cancelReservationId"
                type="number"
                min={1}
                value={cancelReservationId}
                onChange={(event) => setCancelReservationId(event.target.value)}
              />
            </FormField>
            <FormField label="취소 사유" htmlFor="cancelReason">
              <Input
                id="cancelReason"
                value={cancelReason}
                onChange={(event) => setCancelReason(event.target.value)}
              />
            </FormField>
            <div className="flex items-end">
              <Button type="submit" className="bg-red-600 hover:bg-red-700">
                현장/특수 예매 취소
              </Button>
            </div>
          </form>
        </Card>
      </section>
    </main>
  );
}
