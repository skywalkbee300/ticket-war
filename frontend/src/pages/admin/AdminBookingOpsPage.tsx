import { Fragment, useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  applyAdminCsvApi,
  applyAdminApprovalApi,
  approveAdminApprovalApi,
  createAdminBookingContentApi,
  createAdminApprovalApi,
  createAdminBookingNoticeApi,
  downloadAdminCsvReportApi,
  getAdminApprovalsApi,
  getAdminBookingCalendarApi,
  getAdminBookingContentsApi,
  getAdminBookingNoticesApi,
  getAdminCsvJobsApi,
  previewAdminCsvApi,
  rejectAdminApprovalApi,
  updateAdminBookingContentApi,
  updateAdminBookingCalendarApi,
  updateAdminBookingNoticeApi,
} from "@/features/booking-ops/api/booking-ops-api";
import type {
  AdminApproval,
  AdminApprovalRequestType,
  AdminBookingCalendarItem,
  BookingOpsContent,
  BookingOpsContentType,
  AdminCsvJob,
  AdminCsvJobType,
  BookingNoticeTargetScreen,
  BookingOpsNotice,
} from "@/features/booking-ops/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";
import { AdminFeedback } from "./components/AdminFeedback";

const NOTICE_SCREENS: BookingNoticeTargetScreen[] = ["GLOBAL", "HOME", "SEAT", "PAYMENT", "TICKET"];
const CONTENT_TYPES: BookingOpsContentType[] = [
  "SEAT_SECTION_GUIDE",
  "SEAT_VIEW_IMAGE",
  "SEAT_TYPE_GUIDE",
  "NOTIFICATION_TEMPLATE",
];
const APPROVAL_TYPES: AdminApprovalRequestType[] = [
  "PRICING_CHANGE",
  "SEAT_STATUS_CHANGE",
  "BOOKING_POLICY_CHANGE",
  "MEMBERSHIP_POLICY_CHANGE",
];
const CSV_JOB_TYPES: AdminCsvJobType[] = ["GAMES", "SEATS", "PRICING", "MEMBERSHIP_TARGETS"];

interface NoticeFormState {
  noticeId: number | null;
  title: string;
  message: string;
  targetScreen: BookingNoticeTargetScreen;
  priority: string;
  startsAt: string;
  endsAt: string;
  active: boolean;
}

interface ContentFormState {
  contentId: number | null;
  contentType: BookingOpsContentType;
  contentKey: string;
  title: string;
  body: string;
  imageUrl: string;
  targetScreen: BookingNoticeTargetScreen;
  priority: string;
  active: boolean;
}

interface ApprovalFormState {
  requestType: AdminApprovalRequestType;
  targetId: string;
  summary: string;
  payload: string;
  reason: string;
}

interface CsvFormState {
  jobType: AdminCsvJobType;
  fileName: string;
  content: string;
}

const EMPTY_NOTICE_FORM: NoticeFormState = {
  noticeId: null,
  title: "",
  message: "",
  targetScreen: "GLOBAL",
  priority: "0",
  startsAt: "",
  endsAt: "",
  active: true,
};

const EMPTY_CONTENT_FORM: ContentFormState = {
  contentId: null,
  contentType: "SEAT_SECTION_GUIDE",
  contentKey: "seat-section-guide",
  title: "",
  body: "",
  imageUrl: "",
  targetScreen: "SEAT",
  priority: "0",
  active: true,
};

const EMPTY_APPROVAL_FORM: ApprovalFormState = {
  requestType: "PRICING_CHANGE",
  targetId: "",
  summary: "",
  payload: "{\n  \"change\": \"\"\n}",
  reason: "",
};

const EMPTY_CSV_FORM: CsvFormState = {
  jobType: "SEATS",
  fileName: "seats.csv",
  content: "section,row,seat\nA,1,1",
};

function toDateTimeLocal(value: string): string {
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return "";
  }
  const offset = parsed.getTimezoneOffset();
  const local = new Date(parsed.getTime() - offset * 60_000);
  return local.toISOString().slice(0, 16);
}

function toIsoDateTime(value: string): string {
  return new Date(value).toISOString();
}

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return parsed.toLocaleString();
}

function openStatusLabel(status: string): string {
  const labels: Record<string, string> = {
    SCHEDULED: "예정",
    OPEN: "진행 중",
    CLOSED: "마감",
    CANCELED: "취소",
    POSTPONED: "연기",
  };
  return labels[status] ?? status;
}

interface ApprovalDiffRow {
  field: string;
  before: string;
  after: string;
}

function getApprovalDiffRows(payload: string): ApprovalDiffRow[] {
  try {
    const parsed = JSON.parse(payload) as Record<string, unknown>;
    const before = pickRecord(parsed.before, parsed.from, parsed.previous);
    const after = pickRecord(parsed.after, parsed.to, parsed.next);
    if (!before || !after) {
      return [];
    }
    const fields = Array.from(new Set([...Object.keys(before), ...Object.keys(after)])).sort();
    return fields
      .filter((field) => JSON.stringify(before[field]) !== JSON.stringify(after[field]))
      .map((field) => ({
        field,
        before: formatPayloadValue(before[field]),
        after: formatPayloadValue(after[field]),
      }));
  } catch {
    return [];
  }
}

function formatApprovalPayload(payload: string): string {
  try {
    return JSON.stringify(JSON.parse(payload), null, 2);
  } catch {
    return payload;
  }
}

function pickRecord(...values: unknown[]): Record<string, unknown> | null {
  const match = values.find(
    (value): value is Record<string, unknown> =>
      typeof value === "object" && value !== null && !Array.isArray(value)
  );
  return match ?? null;
}

function formatPayloadValue(value: unknown): string {
  if (value === null || value === undefined || value === "") {
    return "-";
  }
  return typeof value === "object" ? JSON.stringify(value) : String(value);
}

function toNoticeForm(notice: BookingOpsNotice): NoticeFormState {
  return {
    noticeId: notice.noticeId,
    title: notice.title,
    message: notice.message,
    targetScreen: notice.targetScreen as BookingNoticeTargetScreen,
    priority: String(notice.priority),
    startsAt: toDateTimeLocal(notice.startsAt),
    endsAt: toDateTimeLocal(notice.endsAt),
    active: notice.active,
  };
}

function toContentForm(content: BookingOpsContent): ContentFormState {
  return {
    contentId: content.contentId,
    contentType: content.contentType as BookingOpsContentType,
    contentKey: content.contentKey,
    title: content.title,
    body: content.body,
    imageUrl: content.imageUrl ?? "",
    targetScreen: content.targetScreen as BookingNoticeTargetScreen,
    priority: String(content.priority),
    active: content.active,
  };
}

export function AdminBookingOpsPage() {
  const [calendar, setCalendar] = useState<AdminBookingCalendarItem[]>([]);
  const [notices, setNotices] = useState<BookingOpsNotice[]>([]);
  const [contents, setContents] = useState<BookingOpsContent[]>([]);
  const [approvals, setApprovals] = useState<AdminApproval[]>([]);
  const [csvJobs, setCsvJobs] = useState<AdminCsvJob[]>([]);
  const [noticeForm, setNoticeForm] = useState<NoticeFormState>(EMPTY_NOTICE_FORM);
  const [contentForm, setContentForm] = useState<ContentFormState>(EMPTY_CONTENT_FORM);
  const [approvalForm, setApprovalForm] = useState<ApprovalFormState>(EMPTY_APPROVAL_FORM);
  const [csvForm, setCsvForm] = useState<CsvFormState>(EMPTY_CSV_FORM);
  const [selectedGameId, setSelectedGameId] = useState("");
  const [scheduleStartsAt, setScheduleStartsAt] = useState("");
  const [scheduleReason, setScheduleReason] = useState("");
  const [decisionReason, setDecisionReason] = useState("");
  const [loading, setLoading] = useState(true);
  const [notice, setNotice] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const selectedGame = useMemo(
    () => calendar.find((game) => String(game.gameId) === selectedGameId) ?? null,
    [calendar, selectedGameId]
  );

  const sync = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const [calendarResponse, noticeResponse, approvalResponse, csvResponse] = await Promise.all([
        getAdminBookingCalendarApi(),
        getAdminBookingNoticesApi(),
        getAdminApprovalsApi(),
        getAdminCsvJobsApi(),
      ]);
      const contentResponse = await getAdminBookingContentsApi();
      setCalendar(calendarResponse.games);
      setNotices(noticeResponse.notices);
      setContents(contentResponse.contents);
      setApprovals(approvalResponse.approvals);
      setCsvJobs(csvResponse.jobs);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "예매 운영 정보를 조회하는 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void sync();
  }, [sync]);

  useEffect(() => {
    if (!selectedGame) {
      return;
    }
    setScheduleStartsAt(toDateTimeLocal(selectedGame.gameStartsAt));
  }, [selectedGame]);

  async function handleScheduleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedGame || !scheduleStartsAt) {
      setErrorMessage("일정을 변경할 경기를 선택하고 시작 시각을 입력해 주세요.");
      return;
    }
    setErrorMessage(null);
    setNotice(null);
    try {
      const updated = await updateAdminBookingCalendarApi(selectedGame.gameId, {
        startsAt: toIsoDateTime(scheduleStartsAt),
        reason: scheduleReason.trim() || null,
      });
      setCalendar((current) =>
        current.map((item) => (item.gameId === updated.gameId ? updated : item))
      );
      setNotice(`예매 오픈 일정을 갱신했습니다. (${updated.homeTeam} vs ${updated.awayTeam})`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "예매 오픈 일정 변경 중 오류가 발생했습니다."));
    }
  }

  async function handleNoticeSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage(null);
    setNotice(null);
    try {
      const payload = {
        title: noticeForm.title.trim(),
        message: noticeForm.message.trim(),
        targetScreen: noticeForm.targetScreen,
        priority: Number(noticeForm.priority) || 0,
        startsAt: toIsoDateTime(noticeForm.startsAt),
        endsAt: toIsoDateTime(noticeForm.endsAt),
        active: noticeForm.active,
      };
      const saved =
        noticeForm.noticeId === null
          ? await createAdminBookingNoticeApi(payload)
          : await updateAdminBookingNoticeApi(noticeForm.noticeId, payload);
      setNotices((current) => [
        saved,
        ...current.filter((item) => item.noticeId !== saved.noticeId),
      ]);
      setNotice(`공지/배너를 저장했습니다. (${saved.title})`);
      setNoticeForm(EMPTY_NOTICE_FORM);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "공지/배너 저장 중 오류가 발생했습니다."));
    }
  }

  async function handleContentSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage(null);
    setNotice(null);
    try {
      const payload = {
        contentType: contentForm.contentType,
        contentKey: contentForm.contentKey.trim(),
        title: contentForm.title.trim(),
        body: contentForm.body.trim(),
        imageUrl: contentForm.imageUrl.trim() || null,
        targetScreen: contentForm.targetScreen,
        priority: Number(contentForm.priority) || 0,
        active: contentForm.active,
      };
      const saved =
        contentForm.contentId === null
          ? await createAdminBookingContentApi(payload)
          : await updateAdminBookingContentApi(contentForm.contentId, payload);
      setContents((current) => [
        saved,
        ...current.filter((item) => item.contentId !== saved.contentId),
      ]);
      setContentForm(EMPTY_CONTENT_FORM);
      setNotice(`운영 콘텐츠를 저장했습니다. (${saved.title})`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "운영 콘텐츠 저장 중 오류가 발생했습니다."));
    }
  }

  async function handleApprovalSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage(null);
    setNotice(null);
    try {
      const created = await createAdminApprovalApi({
        requestType: approvalForm.requestType,
        targetId: approvalForm.targetId.trim(),
        summary: approvalForm.summary.trim(),
        payload: approvalForm.payload.trim(),
        reason: approvalForm.reason.trim() || null,
      });
      setApprovals((current) => [created, ...current]);
      setApprovalForm(EMPTY_APPROVAL_FORM);
      setNotice(`승인 요청을 생성했습니다. (#${created.approvalId})`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "승인 요청 생성 중 오류가 발생했습니다."));
    }
  }

  async function handleApprovalAction(
    approvalId: number,
    action: "APPROVE" | "REJECT" | "APPLY"
  ) {
    setErrorMessage(null);
    setNotice(null);
    try {
      const updated =
        action === "APPROVE"
          ? await approveAdminApprovalApi(approvalId, { reason: decisionReason.trim() || null })
          : action === "REJECT"
            ? await rejectAdminApprovalApi(approvalId, { reason: decisionReason.trim() || null })
            : await applyAdminApprovalApi(approvalId);
      setApprovals((current) =>
        current.map((approval) => (approval.approvalId === updated.approvalId ? updated : approval))
      );
      setNotice(`승인 요청 상태를 ${updated.status}로 변경했습니다.`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "승인 요청 처리 중 오류가 발생했습니다."));
    }
  }

  async function handleCsvSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setErrorMessage(null);
    setNotice(null);
    try {
      const job = await previewAdminCsvApi({
        jobType: csvForm.jobType,
        fileName: csvForm.fileName.trim(),
        content: csvForm.content,
      });
      setCsvJobs((current) => [job, ...current]);
      setNotice(`CSV validation preview를 생성했습니다. (${job.status})`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "CSV preview 생성 중 오류가 발생했습니다."));
    }
  }

  async function handleCsvApply(job: AdminCsvJob) {
    setErrorMessage(null);
    setNotice(null);
    try {
      const applied = await applyAdminCsvApi(job.jobId);
      setCsvJobs((current) =>
        current.map((item) => (item.jobId === applied.jobId ? applied : item))
      );
      setNotice(`CSV apply를 완료했습니다. (${applied.status}, ${applied.appliedRows}행 반영)`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "CSV apply 중 오류가 발생했습니다."));
    }
  }

  async function handleCsvDownload(job: AdminCsvJob) {
    setErrorMessage(null);
    try {
      const blob = await downloadAdminCsvReportApi(job.jobId);
      const objectUrl = window.URL.createObjectURL(blob);
      const anchor = document.createElement("a");
      anchor.href = objectUrl;
      anchor.download = `${job.fileName.replace(/\.[^.]+$/, "")}-report.csv`;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      window.URL.revokeObjectURL(objectUrl);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "CSV 리포트 다운로드 중 오류가 발생했습니다."));
    }
  }

  return (
    <main className="app-shell">
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
            booking ops governance
          </p>
          <h1 className="section-title mt-2">예매 운영/관리자 거버넌스</h1>
          <p className="section-desc">
            예매 오픈 일정, 공지/배너, 승인 워크플로우, CSV 대량 작업을 한 화면에서 관리합니다.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button type="button" variant="ghost" disabled={loading} onClick={() => void sync()}>
            새로고침
          </Button>
          <Link to="/">
            <Button type="button" variant="ghost">
              홈으로
            </Button>
          </Link>
        </div>
      </div>

      <AdminFeedback errorMessage={errorMessage} notice={notice} className="mb-4" />

      <section className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_420px]">
        <div className="space-y-4">
          <Card title="예매 오픈 캘린더" description="일반/선예매 오픈 시각과 현재 상태를 확인합니다.">
            <div className="max-h-[420px] overflow-auto">
              <table className="w-full min-w-[760px] text-left text-xs">
                <thead className="text-ink-500">
                  <tr>
                    <th className="px-2 py-2">경기</th>
                    <th className="px-2 py-2">상태</th>
                    <th className="px-2 py-2">선선예매</th>
                    <th className="px-2 py-2">선예매</th>
                    <th className="px-2 py-2">일반예매</th>
                    <th className="px-2 py-2">마감</th>
                    <th className="px-2 py-2">수정</th>
                  </tr>
                </thead>
                <tbody>
                  {calendar.map((game) => (
                    <tr key={game.gameId} className="border-t border-line-200">
                      <td className="px-2 py-2">
                        <p className="font-semibold text-ink-900">
                          #{game.gameId} {game.homeTeam} vs {game.awayTeam}
                        </p>
                        <p className="text-ink-500">{game.stadiumName}</p>
                      </td>
                      <td className="px-2 py-2">{openStatusLabel(game.openStatus)}</td>
                      <td className="px-2 py-2">{formatDateTime(game.earlyPresaleOpenAt)}</td>
                      <td className="px-2 py-2">{formatDateTime(game.presaleOpenAt)}</td>
                      <td className="px-2 py-2">{formatDateTime(game.generalOpenAt)}</td>
                      <td className="px-2 py-2">{formatDateTime(game.closeAt)}</td>
                      <td className="px-2 py-2">
                        <Button
                          type="button"
                          variant="ghost"
                          onClick={() => setSelectedGameId(String(game.gameId))}
                        >
                          선택
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>

          <Card title="공지/배너/긴급 안내" description="사용자 화면에 노출되는 운영 공지를 관리합니다.">
            <div className="grid gap-3 md:grid-cols-2">
              {notices.map((item) => (
                <article key={item.noticeId} className="rounded-xl border border-line-200 p-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="font-semibold text-ink-900">{item.title}</p>
                      <p className="text-xs text-ink-500">
                        {item.targetScreen} · 우선순위 {item.priority} ·{" "}
                        {item.active ? "활성" : "비활성"}
                      </p>
                    </div>
                    <Button type="button" variant="ghost" onClick={() => setNoticeForm(toNoticeForm(item))}>
                      수정
                    </Button>
                  </div>
                  <p className="mt-2 whitespace-pre-line text-sm text-ink-700">{item.message}</p>
                  <p className="mt-2 text-xs text-ink-500">
                    {formatDateTime(item.startsAt)} ~ {formatDateTime(item.endsAt)}
                  </p>
                </article>
              ))}
            </div>
          </Card>

          <Card title="운영 콘텐츠 CMS" description="좌석 구역 설명, 시야 이미지 URL, 알림 템플릿 문구를 관리합니다.">
            <div className="grid gap-3 md:grid-cols-2">
              {contents.map((item) => (
                <article key={item.contentId} className="rounded-xl border border-line-200 p-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="font-semibold text-ink-900">{item.title}</p>
                      <p className="text-xs text-ink-500">
                        {item.contentType} · {item.targetScreen} · key {item.contentKey}
                      </p>
                    </div>
                    <Button type="button" variant="ghost" onClick={() => setContentForm(toContentForm(item))}>
                      수정
                    </Button>
                  </div>
                  {item.imageUrl ? (
                    <img
                      src={item.imageUrl}
                      alt=""
                      className="mt-2 h-24 w-full rounded-lg object-cover"
                    />
                  ) : null}
                  <p className="mt-2 whitespace-pre-line text-sm text-ink-700">{item.body}</p>
                  <p className="mt-2 text-xs text-ink-500">
                    우선순위 {item.priority} · {item.active ? "활성" : "비활성"} ·{" "}
                    {formatDateTime(item.updatedAt)}
                  </p>
                </article>
              ))}
            </div>
          </Card>

          <Card title="승인 요청 목록" description="정책/좌석/가격 변경의 승인 상태를 관리합니다.">
            <div className="space-y-3">
              <FormField label="승인/반려 사유" htmlFor="decisionReason">
                <Input
                  id="decisionReason"
                  value={decisionReason}
                  onChange={(event) => setDecisionReason(event.target.value)}
                  placeholder="예: 운영 정책 검토 완료"
                />
              </FormField>
              <div className="max-h-[420px] overflow-auto">
                <table className="w-full min-w-[760px] text-left text-xs">
                  <thead className="text-ink-500">
                    <tr>
                      <th className="px-2 py-2">요청</th>
                      <th className="px-2 py-2">상태</th>
                      <th className="px-2 py-2">대상</th>
                      <th className="px-2 py-2">생성</th>
                      <th className="px-2 py-2">처리</th>
                    </tr>
                  </thead>
                  <tbody>
                    {approvals.map((approval) => {
                      const diffRows = getApprovalDiffRows(approval.payload);

                      return (
                        <Fragment key={approval.approvalId}>
                          <tr className="border-t border-line-200">
                            <td className="px-2 py-2">
                              <p className="font-semibold text-ink-900">{approval.summary}</p>
                              <p className="text-ink-500">{approval.requestType}</p>
                            </td>
                            <td className="px-2 py-2">{approval.status}</td>
                            <td className="px-2 py-2">{approval.targetId}</td>
                            <td className="px-2 py-2">{formatDateTime(approval.createdAt)}</td>
                            <td className="px-2 py-2">
                              <div className="flex flex-wrap gap-1">
                                <Button
                                  type="button"
                                  variant="ghost"
                                  disabled={approval.status !== "REQUESTED"}
                                  onClick={() =>
                                    void handleApprovalAction(approval.approvalId, "APPROVE")
                                  }
                                >
                                  승인
                                </Button>
                                <Button
                                  type="button"
                                  variant="ghost"
                                  disabled={approval.status !== "REQUESTED"}
                                  onClick={() =>
                                    void handleApprovalAction(approval.approvalId, "REJECT")
                                  }
                                >
                                  반려
                                </Button>
                                <Button
                                  type="button"
                                  variant="ghost"
                                  disabled={approval.status !== "APPROVED"}
                                  onClick={() =>
                                    void handleApprovalAction(approval.approvalId, "APPLY")
                                  }
                                >
                                  적용
                                </Button>
                              </div>
                            </td>
                          </tr>
                          <tr className="border-t border-line-100 bg-slate-50/70">
                            <td colSpan={5} className="px-2 py-2">
                              <details>
                                <summary className="cursor-pointer font-semibold text-ink-800">
                                  변경 diff / payload 보기
                                </summary>
                                {diffRows.length > 0 ? (
                                  <table className="mt-2 w-full text-left text-xs">
                                    <thead className="text-ink-500">
                                      <tr>
                                        <th className="px-2 py-1">필드</th>
                                        <th className="px-2 py-1">변경 전</th>
                                        <th className="px-2 py-1">변경 후</th>
                                      </tr>
                                    </thead>
                                    <tbody>
                                      {diffRows.map((row) => (
                                        <tr key={row.field} className="border-t border-line-200">
                                          <td className="px-2 py-1 font-semibold text-ink-900">
                                            {row.field}
                                          </td>
                                          <td className="px-2 py-1 text-red-700">{row.before}</td>
                                          <td className="px-2 py-1 text-emerald-700">
                                            {row.after}
                                          </td>
                                        </tr>
                                      ))}
                                    </tbody>
                                  </table>
                                ) : (
                                  <pre className="mt-2 max-h-44 overflow-auto rounded-lg bg-white p-2 font-mono text-xs text-ink-700">
                                    {formatApprovalPayload(approval.payload)}
                                  </pre>
                                )}
                              </details>
                            </td>
                          </tr>
                        </Fragment>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            </div>
          </Card>

          <Card title="CSV 업로드 작업 이력" description="대량 업로드 preview 결과와 실패 row를 확인합니다.">
            <div className="space-y-3">
              {csvJobs.map((job) => (
                <article key={job.jobId} className="rounded-xl border border-line-200 p-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <p className="font-semibold text-ink-900">
                        #{job.jobId} {job.fileName}
                      </p>
                      <p className="text-xs text-ink-500">
                        {job.jobType} · {job.status} · 총 {job.totalRows} / 성공 {job.validRows} /
                        실패 {job.invalidRows}
                      </p>
                      <p className="mt-1 text-xs text-ink-500">
                        반영 {job.appliedRows}행
                        {job.appliedAt ? ` · 반영 시각 ${formatDateTime(job.appliedAt)}` : ""}
                      </p>
                    </div>
                    <button
                      type="button"
                      className="text-sm font-semibold text-brand-700"
                      onClick={() => void handleCsvDownload(job)}
                    >
                      CSV 리포트 다운로드
                    </button>
                    <button
                      type="button"
                      className="text-sm font-semibold text-brand-700"
                      disabled={job.status === "APPLIED" || job.status === "PARTIALLY_APPLIED"}
                      onClick={() => void handleCsvApply(job)}
                    >
                      CSV apply
                    </button>
                  </div>
                  {job.failureReport ? (
                    <pre className="mt-2 overflow-auto rounded-lg bg-red-50 p-2 text-xs text-red-700">
                      {job.failureReport}
                    </pre>
                  ) : null}
                  {job.previewRows.length > 0 ? (
                    <div className="mt-3 overflow-auto rounded-xl border border-line-200 bg-white">
                      <table className="w-full min-w-[520px] text-left text-xs">
                        <thead className="text-ink-500">
                          <tr>
                            <th className="px-2 py-2">row</th>
                            <th className="px-2 py-2">values</th>
                            <th className="px-2 py-2">검증</th>
                            <th className="px-2 py-2">오류</th>
                          </tr>
                        </thead>
                        <tbody>
                          {job.previewRows.slice(0, 8).map((row) => (
                            <tr key={row.rowNumber} className="border-t border-line-200">
                              <td className="px-2 py-2">{row.rowNumber}</td>
                              <td className="px-2 py-2 font-mono">{row.values.join(" | ")}</td>
                              <td className="px-2 py-2">
                                {row.valid ? (
                                  <span className="text-emerald-700">VALID</span>
                                ) : (
                                  <span className="text-red-700">INVALID</span>
                                )}
                              </td>
                              <td className="px-2 py-2">{row.error ?? "-"}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : null}
                  {job.applyReport ? (
                    <pre className="mt-2 overflow-auto rounded-lg bg-emerald-50 p-2 text-xs text-emerald-700">
                      {job.applyReport}
                    </pre>
                  ) : null}
                </article>
              ))}
            </div>
          </Card>
        </div>

        <aside className="space-y-4">
          <Card title="오픈/마감 일정 변경" description="경기 시작 시각 변경으로 오픈/마감 시간을 재계산합니다.">
            <form className="space-y-3" onSubmit={(event) => void handleScheduleSubmit(event)}>
              <FormField label="경기" htmlFor="scheduleGame">
                <select
                  id="scheduleGame"
                  className="w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                  value={selectedGameId}
                  onChange={(event) => setSelectedGameId(event.target.value)}
                >
                  <option value="">경기 선택</option>
                  {calendar.map((game) => (
                    <option key={game.gameId} value={game.gameId}>
                      #{game.gameId} {game.homeTeam} vs {game.awayTeam}
                    </option>
                  ))}
                </select>
              </FormField>
              <FormField label="경기 시작 시각" htmlFor="scheduleStartsAt">
                <Input
                  id="scheduleStartsAt"
                  type="datetime-local"
                  value={scheduleStartsAt}
                  onChange={(event) => setScheduleStartsAt(event.target.value)}
                />
              </FormField>
              <FormField label="변경 사유" htmlFor="scheduleReason">
                <Input
                  id="scheduleReason"
                  value={scheduleReason}
                  onChange={(event) => setScheduleReason(event.target.value)}
                  placeholder="예: 우천 지연"
                />
              </FormField>
              <Button type="submit">일정 변경</Button>
            </form>
          </Card>

          <Card title="공지/배너 저장" description="대상 화면과 노출 기간을 지정합니다.">
            <form className="space-y-3" onSubmit={(event) => void handleNoticeSubmit(event)}>
              <FormField label="제목" htmlFor="noticeTitle">
                <Input
                  id="noticeTitle"
                  value={noticeForm.title}
                  onChange={(event) => setNoticeForm({ ...noticeForm, title: event.target.value })}
                />
              </FormField>
              <FormField label="내용" htmlFor="noticeMessage">
                <textarea
                  id="noticeMessage"
                  className="min-h-24 w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                  value={noticeForm.message}
                  onChange={(event) =>
                    setNoticeForm({ ...noticeForm, message: event.target.value })
                  }
                />
              </FormField>
              <div className="grid gap-3 md:grid-cols-2">
                <FormField label="대상 화면" htmlFor="noticeScreen">
                  <select
                    id="noticeScreen"
                    className="w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                    value={noticeForm.targetScreen}
                    onChange={(event) =>
                      setNoticeForm({
                        ...noticeForm,
                        targetScreen: event.target.value as BookingNoticeTargetScreen,
                      })
                    }
                  >
                    {NOTICE_SCREENS.map((screen) => (
                      <option key={screen} value={screen}>
                        {screen}
                      </option>
                    ))}
                  </select>
                </FormField>
                <FormField label="우선순위" htmlFor="noticePriority">
                  <Input
                    id="noticePriority"
                    type="number"
                    value={noticeForm.priority}
                    onChange={(event) =>
                      setNoticeForm({ ...noticeForm, priority: event.target.value })
                    }
                  />
                </FormField>
              </div>
              <div className="grid gap-3 md:grid-cols-2">
                <FormField label="노출 시작" htmlFor="noticeStartsAt">
                  <Input
                    id="noticeStartsAt"
                    type="datetime-local"
                    value={noticeForm.startsAt}
                    onChange={(event) =>
                      setNoticeForm({ ...noticeForm, startsAt: event.target.value })
                    }
                  />
                </FormField>
                <FormField label="노출 종료" htmlFor="noticeEndsAt">
                  <Input
                    id="noticeEndsAt"
                    type="datetime-local"
                    value={noticeForm.endsAt}
                    onChange={(event) =>
                      setNoticeForm({ ...noticeForm, endsAt: event.target.value })
                    }
                  />
                </FormField>
              </div>
              <label className="flex items-center gap-2 text-sm text-ink-700">
                <input
                  type="checkbox"
                  checked={noticeForm.active}
                  onChange={(event) =>
                    setNoticeForm({ ...noticeForm, active: event.target.checked })
                  }
                />
                활성 공지
              </label>
              <div className="flex gap-2">
                <Button type="submit">{noticeForm.noticeId ? "공지 수정" : "공지 생성"}</Button>
                {noticeForm.noticeId ? (
                  <Button type="button" variant="ghost" onClick={() => setNoticeForm(EMPTY_NOTICE_FORM)}>
                    새 공지
                  </Button>
                ) : null}
              </div>
            </form>
          </Card>

          <Card title="운영 콘텐츠 저장" description="좌석/알림/화면 안내 콘텐츠를 등록합니다.">
            <form className="space-y-3" onSubmit={(event) => void handleContentSubmit(event)}>
              <FormField label="콘텐츠 유형" htmlFor="contentType">
                <select
                  id="contentType"
                  className="w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                  value={contentForm.contentType}
                  onChange={(event) =>
                    setContentForm({
                      ...contentForm,
                      contentType: event.target.value as BookingOpsContentType,
                    })
                  }
                >
                  {CONTENT_TYPES.map((type) => (
                    <option key={type} value={type}>
                      {type}
                    </option>
                  ))}
                </select>
              </FormField>
              <FormField label="콘텐츠 key" htmlFor="contentKey">
                <Input
                  id="contentKey"
                  value={contentForm.contentKey}
                  onChange={(event) =>
                    setContentForm({ ...contentForm, contentKey: event.target.value })
                  }
                />
              </FormField>
              <FormField label="제목" htmlFor="contentTitle">
                <Input
                  id="contentTitle"
                  value={contentForm.title}
                  onChange={(event) =>
                    setContentForm({ ...contentForm, title: event.target.value })
                  }
                />
              </FormField>
              <FormField label="내용" htmlFor="contentBody">
                <textarea
                  id="contentBody"
                  className="min-h-24 w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                  value={contentForm.body}
                  onChange={(event) =>
                    setContentForm({ ...contentForm, body: event.target.value })
                  }
                />
              </FormField>
              <FormField label="이미지 URL" htmlFor="contentImageUrl">
                <Input
                  id="contentImageUrl"
                  value={contentForm.imageUrl}
                  onChange={(event) =>
                    setContentForm({ ...contentForm, imageUrl: event.target.value })
                  }
                  placeholder="https://..."
                />
              </FormField>
              <div className="grid gap-3 md:grid-cols-2">
                <FormField label="대상 화면" htmlFor="contentScreen">
                  <select
                    id="contentScreen"
                    className="w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                    value={contentForm.targetScreen}
                    onChange={(event) =>
                      setContentForm({
                        ...contentForm,
                        targetScreen: event.target.value as BookingNoticeTargetScreen,
                      })
                    }
                  >
                    {NOTICE_SCREENS.map((screen) => (
                      <option key={screen} value={screen}>
                        {screen}
                      </option>
                    ))}
                  </select>
                </FormField>
                <FormField label="우선순위" htmlFor="contentPriority">
                  <Input
                    id="contentPriority"
                    type="number"
                    value={contentForm.priority}
                    onChange={(event) =>
                      setContentForm({ ...contentForm, priority: event.target.value })
                    }
                  />
                </FormField>
              </div>
              <label className="flex items-center gap-2 text-sm text-ink-700">
                <input
                  type="checkbox"
                  checked={contentForm.active}
                  onChange={(event) =>
                    setContentForm({ ...contentForm, active: event.target.checked })
                  }
                />
                활성 콘텐츠
              </label>
              <div className="flex gap-2">
                <Button type="submit">
                  {contentForm.contentId ? "콘텐츠 수정" : "콘텐츠 생성"}
                </Button>
                {contentForm.contentId ? (
                  <Button type="button" variant="ghost" onClick={() => setContentForm(EMPTY_CONTENT_FORM)}>
                    새 콘텐츠
                  </Button>
                ) : null}
              </div>
            </form>
          </Card>

          <Card title="승인 요청 생성" description="가격/좌석/정책 변경을 승인 흐름으로 올립니다.">
            <form className="space-y-3" onSubmit={(event) => void handleApprovalSubmit(event)}>
              <FormField label="요청 유형" htmlFor="approvalType">
                <select
                  id="approvalType"
                  className="w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                  value={approvalForm.requestType}
                  onChange={(event) =>
                    setApprovalForm({
                      ...approvalForm,
                      requestType: event.target.value as AdminApprovalRequestType,
                    })
                  }
                >
                  {APPROVAL_TYPES.map((type) => (
                    <option key={type} value={type}>
                      {type}
                    </option>
                  ))}
                </select>
              </FormField>
              <FormField label="대상 ID" htmlFor="approvalTarget">
                <Input
                  id="approvalTarget"
                  value={approvalForm.targetId}
                  onChange={(event) =>
                    setApprovalForm({ ...approvalForm, targetId: event.target.value })
                  }
                  placeholder="예: policy-10"
                />
              </FormField>
              <FormField label="요약" htmlFor="approvalSummary">
                <Input
                  id="approvalSummary"
                  value={approvalForm.summary}
                  onChange={(event) =>
                    setApprovalForm({ ...approvalForm, summary: event.target.value })
                  }
                />
              </FormField>
              <FormField label="Payload" htmlFor="approvalPayload">
                <textarea
                  id="approvalPayload"
                  className="min-h-28 w-full rounded-xl border border-line-200 px-3 py-2 font-mono text-xs"
                  value={approvalForm.payload}
                  onChange={(event) =>
                    setApprovalForm({ ...approvalForm, payload: event.target.value })
                  }
                />
              </FormField>
              <FormField label="요청 사유" htmlFor="approvalReason">
                <Input
                  id="approvalReason"
                  value={approvalForm.reason}
                  onChange={(event) =>
                    setApprovalForm({ ...approvalForm, reason: event.target.value })
                  }
                />
              </FormField>
              <Button type="submit">승인 요청 생성</Button>
            </form>
          </Card>

          <Card title="CSV validation preview" description="실제 반영 전 CSV 형식과 실패 row를 확인합니다.">
            <form className="space-y-3" onSubmit={(event) => void handleCsvSubmit(event)}>
              <FormField label="작업 유형" htmlFor="csvType">
                <select
                  id="csvType"
                  className="w-full rounded-xl border border-line-200 px-3 py-2 text-sm"
                  value={csvForm.jobType}
                  onChange={(event) =>
                    setCsvForm({ ...csvForm, jobType: event.target.value as AdminCsvJobType })
                  }
                >
                  {CSV_JOB_TYPES.map((type) => (
                    <option key={type} value={type}>
                      {type}
                    </option>
                  ))}
                </select>
              </FormField>
              <FormField label="파일명" htmlFor="csvFileName">
                <Input
                  id="csvFileName"
                  value={csvForm.fileName}
                  onChange={(event) => setCsvForm({ ...csvForm, fileName: event.target.value })}
                />
              </FormField>
              <FormField label="CSV 내용" htmlFor="csvContent">
                <textarea
                  id="csvContent"
                  className="min-h-36 w-full rounded-xl border border-line-200 px-3 py-2 font-mono text-xs"
                  value={csvForm.content}
                  onChange={(event) => setCsvForm({ ...csvForm, content: event.target.value })}
                />
              </FormField>
              <Button type="submit">Preview 생성</Button>
            </form>
          </Card>
        </aside>
      </section>
    </main>
  );
}
