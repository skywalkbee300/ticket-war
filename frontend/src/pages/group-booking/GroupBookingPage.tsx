import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  createGroupBookingRequestApi,
  getMyGroupBookingRequestsApi,
} from "@/features/sales-channel/api/sales-channel-api";
import type { GroupBookingRequestItem } from "@/features/sales-channel/model/types";
import { getGamesApi } from "@/features/seat/api/seat-api";
import type { GameSummary } from "@/features/seat/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

const STATUS_LABEL: Record<string, string> = {
  REQUESTED: "검토 대기",
  ASSIGNED: "좌석 배정",
  CONFIRMED: "발권 완료",
  REJECTED: "거절",
  CANCELED: "신청 취소",
  EXPIRED: "만료",
};

function toStatusLabel(status: string): string {
  return STATUS_LABEL[status] ?? status;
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

function toOptionalNumber(value: string): number | null {
  const trimmed = value.trim();
  if (!trimmed) {
    return null;
  }
  const parsed = Number(trimmed);
  return Number.isFinite(parsed) ? parsed : null;
}

export function GroupBookingPage() {
  const [games, setGames] = useState<GameSummary[]>([]);
  const [requests, setRequests] = useState<GroupBookingRequestItem[]>([]);
  const [gameId, setGameId] = useState("");
  const [requestedSeatCount, setRequestedSeatCount] = useState("10");
  const [preferredSection, setPreferredSection] = useState("");
  const [preferredGrade, setPreferredGrade] = useState("");
  const [budgetPerSeat, setBudgetPerSeat] = useState("");
  const [contactName, setContactName] = useState("");
  const [contactPhone, setContactPhone] = useState("");
  const [memo, setMemo] = useState("");
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const selectedGame = useMemo(
    () => games.find((game) => String(game.gameId) === gameId) ?? null,
    [gameId, games]
  );

  const loadPage = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [gameResponse, requestResponse] = await Promise.all([
        getGamesApi(),
        getMyGroupBookingRequestsApi(),
      ]);
      setGames(gameResponse.games);
      setRequests(requestResponse.requests);
      setGameId((current) => current || String(gameResponse.games[0]?.gameId ?? ""));
    } catch (loadError) {
      setError(getApiErrorMessage(loadError, "단체 관람 정보를 불러오지 못했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadPage();
  }, [loadPage]);

  const handleSubmit = useCallback(
    async (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      const parsedGameId = toOptionalNumber(gameId);
      const parsedSeatCount = toOptionalNumber(requestedSeatCount);
      const parsedBudget = toOptionalNumber(budgetPerSeat);
      const normalizedContactName = contactName.trim();
      const normalizedContactPhone = contactPhone.trim();

      if (!parsedGameId) {
        setError("신청할 경기를 선택해 주세요.");
        return;
      }
      if (!parsedSeatCount || parsedSeatCount < 2) {
        setError("단체 관람 좌석 수는 2석 이상이어야 합니다.");
        return;
      }
      if (!normalizedContactName || !normalizedContactPhone) {
        setError("담당자 이름과 연락처를 입력해 주세요.");
        return;
      }

      setSubmitting(true);
      setError(null);
      setMessage(null);

      try {
        await createGroupBookingRequestApi({
          gameId: parsedGameId,
          requestedSeatCount: parsedSeatCount,
          preferredSection: preferredSection.trim() || null,
          preferredGrade: preferredGrade || null,
          budgetPerSeat: parsedBudget,
          contactName: normalizedContactName,
          contactPhone: normalizedContactPhone,
          memo: memo.trim() || null,
        });
        setMessage("단체 관람 신청이 접수되었습니다. 운영자가 좌석 배정 후 안내합니다.");
        setMemo("");
        await loadPage();
      } catch (submitError) {
        setError(getApiErrorMessage(submitError, "단체 관람 신청 중 오류가 발생했습니다."));
      } finally {
        setSubmitting(false);
      }
    },
    [
      budgetPerSeat,
      contactName,
      contactPhone,
      gameId,
      loadPage,
      memo,
      preferredGrade,
      preferredSection,
      requestedSeatCount,
    ]
  );

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          group booking
        </p>
        <h1 className="section-title mt-3">단체 관람 신청</h1>
        <p className="section-desc">
          단체 관람은 운영자가 신청 내용을 확인한 뒤 좌석을 배정하고 발권합니다.
        </p>
      </header>

      <div className="mb-4">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
      </div>

      <section className="grid gap-4 lg:grid-cols-[1.1fr_0.9fr]">
        <Card title="신청 정보" description="희망 구역과 예산은 운영자 배정 참고용입니다.">
          <form className="space-y-4" onSubmit={handleSubmit}>
            <FormField label="경기" htmlFor="groupBookingGame">
              <select
                id="groupBookingGame"
                className="w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                value={gameId}
                onChange={(event) => setGameId(event.target.value)}
              >
                {games.map((game) => (
                  <option key={game.gameId} value={game.gameId}>
                    {game.homeTeam} vs {game.awayTeam} · {formatDate(game.startsAt)}
                  </option>
                ))}
              </select>
            </FormField>

            {selectedGame ? (
              <p className="rounded-xl bg-slate-50 p-3 text-sm text-ink-700">
                {selectedGame.stadiumName} · {selectedGame.homeTeam} vs {selectedGame.awayTeam}
              </p>
            ) : null}

            <div className="grid gap-3 md:grid-cols-2">
              <FormField label="신청 좌석 수" htmlFor="requestedSeatCount">
                <Input
                  id="requestedSeatCount"
                  type="number"
                  min={2}
                  value={requestedSeatCount}
                  onChange={(event) => setRequestedSeatCount(event.target.value)}
                />
              </FormField>
              <FormField label="1석당 희망 예산" htmlFor="budgetPerSeat">
                <Input
                  id="budgetPerSeat"
                  type="number"
                  min={0}
                  value={budgetPerSeat}
                  onChange={(event) => setBudgetPerSeat(event.target.value)}
                  placeholder="선택 입력"
                />
              </FormField>
            </div>

            <div className="grid gap-3 md:grid-cols-2">
              <FormField label="희망 구역" htmlFor="preferredSection">
                <Input
                  id="preferredSection"
                  value={preferredSection}
                  onChange={(event) => setPreferredSection(event.target.value)}
                  placeholder="예: 1루, 중앙 테이블"
                />
              </FormField>
              <FormField label="희망 등급" htmlFor="preferredGrade">
                <select
                  id="preferredGrade"
                  className="w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                  value={preferredGrade}
                  onChange={(event) => setPreferredGrade(event.target.value)}
                >
                  <option value="">선택 안 함</option>
                  {["VIP", "R", "S", "A", "B"].map((grade) => (
                    <option key={grade} value={grade}>
                      {grade}
                    </option>
                  ))}
                </select>
              </FormField>
            </div>

            <div className="grid gap-3 md:grid-cols-2">
              <FormField label="담당자 이름" htmlFor="contactName">
                <Input
                  id="contactName"
                  value={contactName}
                  onChange={(event) => setContactName(event.target.value)}
                />
              </FormField>
              <FormField label="담당자 연락처" htmlFor="contactPhone">
                <Input
                  id="contactPhone"
                  value={contactPhone}
                  onChange={(event) => setContactPhone(event.target.value)}
                />
              </FormField>
            </div>

            <FormField label="요청 메모" htmlFor="groupBookingMemo">
              <textarea
                id="groupBookingMemo"
                className="min-h-24 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                value={memo}
                onChange={(event) => setMemo(event.target.value)}
                placeholder="예: 같은 열 선호, 통로 가까운 좌석 선호"
              />
            </FormField>

            {error ? <p className="text-sm text-red-600">{error}</p> : null}
            {message ? <p className="text-sm text-green-700">{message}</p> : null}

            <Button type="submit" disabled={submitting || loading}>
              {submitting ? "신청 중..." : "단체 관람 신청"}
            </Button>
          </form>
        </Card>

        <Card title="내 단체 관람 신청" description="신청 검토와 좌석 배정 상태를 확인합니다.">
          {loading ? <p className="text-sm text-ink-600">불러오는 중...</p> : null}
          {!loading && requests.length === 0 ? (
            <p className="text-sm text-ink-600">아직 단체 관람 신청이 없습니다.</p>
          ) : null}
          <ul className="space-y-3">
            {requests.map((request) => (
              <li key={request.requestId} className="rounded-xl border border-line-200 p-3">
                <div className="flex items-center justify-between gap-3">
                  <p className="font-semibold text-ink-900">
                    #{request.requestId} · {toStatusLabel(request.status)}
                  </p>
                  <span className="rounded-full bg-slate-100 px-2 py-1 text-xs text-ink-700">
                    {request.requestedSeatCount}석
                  </span>
                </div>
                <p className="mt-1 text-sm text-ink-700">
                  {request.homeTeam} vs {request.awayTeam}
                </p>
                <p className="text-xs text-ink-500">
                  {request.stadiumName} · {formatDate(request.startsAt)}
                </p>
                {request.assignedReservationIds.length > 0 ? (
                  <p className="mt-2 text-xs text-green-700">
                    배정 예약 ID: {request.assignedReservationIds.join(", ")}
                  </p>
                ) : null}
                {request.rejectionReason ? (
                  <p className="mt-2 text-xs text-red-600">거절 사유: {request.rejectionReason}</p>
                ) : null}
              </li>
            ))}
          </ul>
        </Card>
      </section>
    </main>
  );
}
