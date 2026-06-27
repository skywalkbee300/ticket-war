import { Button, Input } from "@/shared/ui";
import { formatDuration } from "../seat-display";

interface QueueStatus {
  activePermits: number;
  maxConcurrentPermits: number;
  availablePermits: number;
  queuePosition: number;
  estimatedWaitSeconds: number;
}

interface QueueTokenState {
  value: string;
  expiresAt: string;
  queuePosition: number;
  estimatedWaitSeconds: number;
}

interface QueueStatusPanelProps {
  queueStatus: QueueStatus | null;
  queueTokenState: QueueTokenState | null;
  queueTokenRemainingSeconds: number;
  isSeatRoomAdmitted: boolean;
  isWaitingForSeatRoom: boolean;
  queueStatusError: string | null;
  queueReentryRequired: boolean;
  queueReentrying: boolean;
  captchaToken: string;
  onCaptchaTokenChange: (value: string) => void;
  onQueueReentry: () => void;
  onRefreshStatus: () => void;
}

export function QueueStatusPanel({
  queueStatus,
  queueTokenState,
  queueTokenRemainingSeconds,
  isSeatRoomAdmitted,
  isWaitingForSeatRoom,
  queueStatusError,
  queueReentryRequired,
  queueReentrying,
  captchaToken,
  onCaptchaTokenChange,
  onQueueReentry,
  onRefreshStatus,
}: QueueStatusPanelProps) {
  return (
    <>
      <div className="mt-2 rounded-xl border border-line-200 bg-white/70 px-3 py-2">
        <div className="flex flex-col gap-1 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <p className="text-xs font-semibold uppercase tracking-[0.12em] text-ink-700">
              queue status
            </p>
            {queueStatus ? (
              <p className="mt-1 text-sm text-ink-800">
                순번 {queueStatus.queuePosition} · 예상 대기{" "}
                {formatDuration(queueStatus.estimatedWaitSeconds)} · 입장 여유{" "}
                {queueStatus.availablePermits}/{queueStatus.maxConcurrentPermits}
              </p>
            ) : (
              <p className="mt-1 text-sm text-ink-700">대기열 상태를 확인하는 중입니다.</p>
            )}
          </div>
          <span
            className={`w-fit rounded-full px-3 py-1 text-xs font-semibold ${
              isSeatRoomAdmitted
                ? "bg-emerald-100 text-emerald-800"
                : isWaitingForSeatRoom
                  ? "bg-amber-100 text-amber-800"
                  : "bg-slate-100 text-ink-700"
            }`}
          >
            {isSeatRoomAdmitted ? "좌석 선택 가능" : isWaitingForSeatRoom ? "대기 중" : "입장 세션 없음"}
          </span>
        </div>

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
          <Button type="button" variant="ghost" onClick={onQueueReentry} disabled={queueReentrying}>
            {queueReentrying ? "대기열 재진입 처리 중..." : "대기열 재진입"}
          </Button>
          <Button type="button" variant="ghost" onClick={onRefreshStatus}>
            대기열 상태 새로고침
          </Button>
        </div>
      </div>

      <div className="mt-2 max-w-lg">
        <label htmlFor="captcha-token" className="mb-1 block text-xs font-medium text-ink-700">
          CAPTCHA 토큰 (운영에서 CAPTCHA 활성화 시 필요)
        </label>
        <Input
          id="captcha-token"
          value={captchaToken}
          onChange={(event) => onCaptchaTokenChange(event.target.value)}
          placeholder="캡차 토큰을 입력하세요"
          autoComplete="off"
        />
      </div>
    </>
  );
}
