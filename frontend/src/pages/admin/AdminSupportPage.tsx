import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  getAdminNotificationEmailFailuresApi,
  getAdminNotificationSmsFailuresApi,
  retryAdminNotificationEmailApi,
  retryAdminNotificationSmsApi,
} from "@/features/notification/api/notification-api";
import type {
  AdminNotificationEmailFailureItem,
  AdminNotificationSmsFailureItem,
} from "@/features/notification/model/types";
import {
  answerAdminSupportInquiryApi,
  getAdminSupportInquiriesApi,
  updateAdminSupportInquiryStatusApi,
} from "@/features/support/api/support-api";
import type {
  SupportInquiryItem,
  SupportInquiryStatus,
  SupportInquiryType,
} from "@/features/support/model/types";
import { useAuth } from "@/features/auth/model";
import { hasAnyRole } from "@/features/auth/model/role-permissions";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";
import { AdminFeedback } from "./components/AdminFeedback";

const INQUIRY_TYPES: Array<"" | SupportInquiryType> = [
  "",
  "PAYMENT",
  "REFUND",
  "TICKET",
  "GAME_CHANGE",
  "ACCOUNT",
  "OTHER",
];

const INQUIRY_STATUSES: Array<"" | SupportInquiryStatus> = [
  "",
  "RECEIVED",
  "IN_PROGRESS",
  "ANSWERED",
  "CLOSED",
];

const TYPE_LABEL: Record<string, string> = {
  PAYMENT: "결제",
  REFUND: "환불",
  TICKET: "티켓",
  GAME_CHANGE: "경기 변경",
  ACCOUNT: "계정",
  OTHER: "기타",
};

const STATUS_LABEL: Record<string, string> = {
  RECEIVED: "접수",
  IN_PROGRESS: "처리 중",
  ANSWERED: "답변 완료",
  CLOSED: "종료",
};

interface FailureItemViewModel {
  notificationId: number;
  title: string;
  status: string;
  retryCount: number;
  failureMessage: string | null;
  nextAttemptAt: string | null;
}

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function typeLabel(value: string): string {
  return TYPE_LABEL[value] ?? value;
}

function statusLabel(value: string): string {
  return STATUS_LABEL[value] ?? value;
}

export function AdminSupportPage() {
  const { role } = useAuth();
  const [status, setStatus] = useState<"" | SupportInquiryStatus>("");
  const [type, setType] = useState<"" | SupportInquiryType>("");
  const [keyword, setKeyword] = useState("");
  const [inquiries, setInquiries] = useState<SupportInquiryItem[]>([]);
  const [emailFailures, setEmailFailures] = useState<AdminNotificationEmailFailureItem[]>([]);
  const [smsFailures, setSmsFailures] = useState<AdminNotificationSmsFailureItem[]>([]);
  const [answerByInquiryId, setAnswerByInquiryId] = useState<Record<number, string>>({});
  const [loading, setLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const canOperateSupport = hasAnyRole(role, ["OPS_ADMIN"]);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const [inquiryResponse, emailResponse, smsResponse] = await Promise.all([
        getAdminSupportInquiriesApi({ status, type, keyword, size: 50 }),
        getAdminNotificationEmailFailuresApi(20),
        getAdminNotificationSmsFailuresApi(20),
      ]);
      setInquiries(inquiryResponse.inquiries);
      setEmailFailures(emailResponse.notifications);
      setSmsFailures(smsResponse.notifications);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "고객지원 운영 현황 조회 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, [keyword, status, type]);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const handleSearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    void loadDashboard();
  };

  const handleAnswer = async (inquiry: SupportInquiryItem) => {
    const response = answerByInquiryId[inquiry.inquiryId]?.trim();
    if (!response) {
      setErrorMessage("답변 내용을 입력해 주세요.");
      return;
    }
    setErrorMessage(null);
    setNotice(null);
    try {
      const updated = await answerAdminSupportInquiryApi(inquiry.inquiryId, { response });
      setInquiries((current) =>
        current.map((item) => (item.inquiryId === updated.inquiryId ? updated : item))
      );
      setAnswerByInquiryId((current) => ({ ...current, [inquiry.inquiryId]: "" }));
      setNotice("문의 답변이 등록되었고 사용자 알림이 생성되었습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "문의 답변 등록 중 오류가 발생했습니다."));
    }
  };

  const handleStatusChange = async (
    inquiry: SupportInquiryItem,
    nextStatus: SupportInquiryStatus
  ) => {
    setErrorMessage(null);
    setNotice(null);
    try {
      const updated = await updateAdminSupportInquiryStatusApi(inquiry.inquiryId, {
        status: nextStatus,
        reason: `관리자 상태 변경: ${statusLabel(nextStatus)}`,
      });
      setInquiries((current) =>
        current.map((item) => (item.inquiryId === updated.inquiryId ? updated : item))
      );
      setNotice("문의 상태가 변경되었습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "문의 상태 변경 중 오류가 발생했습니다."));
    }
  };

  const handleRetryEmail = async (notificationId: number) => {
    setErrorMessage(null);
    setNotice(null);
    try {
      const response = await retryAdminNotificationEmailApi(notificationId);
      setNotice(response.retried ? "이메일 재발송을 요청했습니다." : "이메일 재발송 대상이 아닙니다.");
      await loadDashboard();
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "이메일 재발송 중 오류가 발생했습니다."));
    }
  };

  const handleRetrySms = async (notificationId: number) => {
    setErrorMessage(null);
    setNotice(null);
    try {
      const response = await retryAdminNotificationSmsApi(notificationId);
      setNotice(response.retried ? "SMS 재발송을 요청했습니다." : "SMS 재발송 대상이 아닙니다.");
      await loadDashboard();
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "SMS 재발송 중 오류가 발생했습니다."));
    }
  };

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          admin support
        </p>
        <h1 className="section-title mt-3">고객지원/알림 운영</h1>
        <p className="section-desc">
          문의 처리, 답변 알림, 이메일/SMS 실패 재발송을 한 화면에서 관리합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">운영 콘솔</Button>
        </Link>
        <Link to="/admin/audit-logs">
          <Button type="button" variant="ghost">운영 감사로그</Button>
        </Link>
        <Button type="button" variant="ghost" onClick={() => void loadDashboard()} disabled={loading}>
          {loading ? "새로고침 중..." : "새로고침"}
        </Button>
      </div>

      <AdminFeedback errorMessage={errorMessage} notice={notice} />

      <Card title="문의 조회 조건" description="문의 상태, 유형, 키워드로 고객 문의를 좁혀 봅니다." className="mt-4">
        <form className="grid gap-3 md:grid-cols-[180px_180px_1fr_auto]" onSubmit={handleSearch}>
          <FormField label="상태" htmlFor="supportStatus">
            <select
              id="supportStatus"
              className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
              value={status}
              onChange={(event) => setStatus(event.target.value as "" | SupportInquiryStatus)}
            >
              {INQUIRY_STATUSES.map((item) => (
                <option key={item || "ALL"} value={item}>{item ? statusLabel(item) : "전체"}</option>
              ))}
            </select>
          </FormField>
          <FormField label="유형" htmlFor="supportType">
            <select
              id="supportType"
              className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
              value={type}
              onChange={(event) => setType(event.target.value as "" | SupportInquiryType)}
            >
              {INQUIRY_TYPES.map((item) => (
                <option key={item || "ALL"} value={item}>{item ? typeLabel(item) : "전체"}</option>
              ))}
            </select>
          </FormField>
          <FormField label="키워드" htmlFor="supportKeyword">
            <Input
              id="supportKeyword"
              value={keyword}
              onChange={(event) => setKeyword(event.target.value)}
              placeholder="제목, 내용, 예매번호, 티켓번호"
            />
          </FormField>
          <div className="flex items-end">
            <Button type="submit" disabled={loading}>{loading ? "조회 중..." : "조회"}</Button>
          </div>
        </form>
      </Card>

      <section className="mt-4 grid gap-4 xl:grid-cols-[minmax(0,1.4fr)_minmax(0,0.9fr)]">
        <Card title="문의 처리 대시보드" description="답변 등록 시 사용자 알림이 자동 생성됩니다.">
          {!canOperateSupport ? (
            <p className="mb-3 rounded-xl border border-amber-100 bg-amber-50 px-3 py-2 text-sm text-amber-800">
              감사 권한 계정은 문의와 실패 알림을 조회만 할 수 있습니다.
            </p>
          ) : null}
          {inquiries.length === 0 ? <p className="text-sm text-ink-700">조회된 문의가 없습니다.</p> : null}
          <ul className="space-y-3">
            {inquiries.map((inquiry) => (
              <li key={inquiry.inquiryId} className="rounded-2xl border border-line-200 bg-slate-50 p-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-ink-900">#{inquiry.inquiryId} {inquiry.subject}</p>
                    <p className="mt-1 text-xs text-ink-500">
                      userId {inquiry.userId} · {typeLabel(inquiry.type)} · {formatDateTime(inquiry.createdAt)}
                    </p>
                  </div>
                  <span className="rounded-full border border-line-200 bg-white px-2 py-1 text-xs font-semibold text-brand-700">
                    {statusLabel(inquiry.status)}
                  </span>
                </div>
                <p className="mt-3 whitespace-pre-wrap text-sm text-ink-700">{inquiry.body}</p>
                <p className="mt-2 text-xs text-ink-500">
                  예매/결제: {inquiry.bookingReference ?? "-"} · 티켓: {inquiry.ticketNumber ?? "-"}
                </p>
                {inquiry.adminResponse ? (
                  <div className="mt-3 rounded-xl border border-blue-100 bg-blue-50 p-3 text-sm text-blue-800">
                    <p className="font-semibold">등록된 답변</p>
                    <p className="mt-1 whitespace-pre-wrap">{inquiry.adminResponse}</p>
                    <p className="mt-2 text-xs">{formatDateTime(inquiry.answeredAt)}</p>
                  </div>
                ) : null}
                {canOperateSupport ? (
                <div className="mt-3 grid gap-2 md:grid-cols-[1fr_auto]">
                  <textarea
                    className="min-h-24 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                    value={answerByInquiryId[inquiry.inquiryId] ?? ""}
                    onChange={(event) =>
                      setAnswerByInquiryId((current) => ({
                        ...current,
                        [inquiry.inquiryId]: event.target.value,
                      }))
                    }
                    placeholder="답변 내용을 입력하세요."
                  />
                  <div className="flex flex-col gap-2">
                    <Button type="button" onClick={() => void handleAnswer(inquiry)}>답변 등록</Button>
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={() => void handleStatusChange(inquiry, "IN_PROGRESS")}
                    >
                      처리 중
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={() => void handleStatusChange(inquiry, "CLOSED")}
                    >
                      종료
                    </Button>
                  </div>
                </div>
                ) : null}
              </li>
            ))}
          </ul>
        </Card>

        <div className="space-y-4">
          <FailureCard
            title="이메일 실패 알림"
            channel="email"
            items={emailFailures.map((item) => ({
              notificationId: item.notificationId,
              title: item.title,
              status: item.emailStatus,
              retryCount: item.emailRetryCount,
              failureMessage: item.emailFailureMessage,
              nextAttemptAt: item.emailNextAttemptAt,
            }))}
            onRetry={(notificationId) => void handleRetryEmail(notificationId)}
            canRetry={canOperateSupport}
          />
          <FailureCard
            title="SMS 실패 알림"
            channel="sms"
            items={smsFailures.map((item) => ({
              notificationId: item.notificationId,
              title: item.title,
              status: item.smsStatus,
              retryCount: item.smsRetryCount,
              failureMessage: item.smsFailureMessage,
              nextAttemptAt: item.smsNextAttemptAt,
            }))}
            onRetry={(notificationId) => void handleRetrySms(notificationId)}
            canRetry={canOperateSupport}
          />
        </div>
      </section>
    </main>
  );
}

function FailureCard({
  title,
  channel,
  items,
  onRetry,
  canRetry,
}: {
  title: string;
  channel: string;
  items: FailureItemViewModel[];
  onRetry: (notificationId: number) => void;
  canRetry: boolean;
}) {
  return (
    <Card title={title} description="실패/재시도 대기 알림을 확인하고 수동 재발송합니다.">
      {items.length === 0 ? <p className="text-sm text-ink-700">실패한 {channel} 알림이 없습니다.</p> : null}
      <ul className="space-y-2">
        {items.map((item) => (
          <li key={`${channel}-${item.notificationId}`} className="rounded-xl border border-line-200 bg-slate-50 p-3 text-sm">
            <p className="font-semibold text-ink-900">#{item.notificationId} {item.title}</p>
            <p className="mt-1 text-ink-600">
              상태 {item.status} · 재시도 {item.retryCount}회 · 다음 시도 {formatDateTime(item.nextAttemptAt)}
            </p>
            {item.failureMessage ? <p className="mt-1 text-red-600">{item.failureMessage}</p> : null}
            {canRetry ? (
            <Button type="button" variant="ghost" className="mt-2" onClick={() => onRetry(item.notificationId)}>
              수동 재발송
            </Button>
            ) : null}
          </li>
        ))}
      </ul>
    </Card>
  );
}
