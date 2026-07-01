import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  createSupportInquiryApi,
  getMySupportInquiriesApi,
} from "@/features/support/api/support-api";
import type { SupportInquiryItem, SupportInquiryType } from "@/features/support/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

const INQUIRY_TYPES: Array<{ value: SupportInquiryType; label: string }> = [
  { value: "PAYMENT", label: "결제" },
  { value: "REFUND", label: "환불" },
  { value: "TICKET", label: "티켓" },
  { value: "GAME_CHANGE", label: "경기 변경" },
  { value: "ACCOUNT", label: "계정" },
  { value: "OTHER", label: "기타" },
];

const STATUS_LABEL: Record<string, string> = {
  RECEIVED: "접수",
  IN_PROGRESS: "처리 중",
  ANSWERED: "답변 완료",
  CLOSED: "종료",
};

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function getTypeLabel(type: string): string {
  return INQUIRY_TYPES.find((item) => item.value === type)?.label ?? type;
}

function getStatusLabel(status: string): string {
  return STATUS_LABEL[status] ?? status;
}

export function SupportPage() {
  const [inquiries, setInquiries] = useState<SupportInquiryItem[]>([]);
  const [type, setType] = useState<SupportInquiryType>("PAYMENT");
  const [subject, setSubject] = useState("");
  const [body, setBody] = useState("");
  const [bookingReference, setBookingReference] = useState("");
  const [ticketNumber, setTicketNumber] = useState("");
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadInquiries = useCallback(async () => {
    setLoading(true);
    try {
      const response = await getMySupportInquiriesApi();
      setInquiries(response.inquiries);
      setErrorMessage(null);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "문의 목록 조회 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadInquiries();
  }, [loadInquiries]);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const normalizedSubject = subject.trim();
    const normalizedBody = body.trim();

    if (!normalizedSubject || !normalizedBody) {
      setErrorMessage("문의 제목과 내용을 입력해 주세요.");
      return;
    }

    setSubmitting(true);
    setErrorMessage(null);
    setNotice(null);
    try {
      const created = await createSupportInquiryApi({
        type,
        subject: normalizedSubject,
        body: normalizedBody,
        bookingReference: bookingReference.trim() || null,
        ticketNumber: ticketNumber.trim() || null,
      });
      setInquiries((current) => [created, ...current]);
      setSubject("");
      setBody("");
      setBookingReference("");
      setTicketNumber("");
      setNotice("문의가 접수되었습니다. 답변이 등록되면 알림으로 안내됩니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "문의 등록 중 오류가 발생했습니다."));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">support</p>
        <h1 className="section-title mt-3">고객지원 문의</h1>
        <p className="section-desc">
          예매번호나 티켓번호를 함께 남기면 결제, 환불, 티켓 문제를 더 빠르게 확인할 수 있습니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">홈으로</Button>
        </Link>
        <Link to="/notifications">
          <Button type="button" variant="ghost">내 알림</Button>
        </Link>
        <Link to="/bookings">
          <Button type="button" variant="ghost">마이 예매</Button>
        </Link>
      </div>

      <section className="grid gap-4 lg:grid-cols-[minmax(0,0.9fr)_minmax(0,1.1fr)]">
        <Card title="문의 등록" description="답변이 등록되면 앱 알림과 설정된 채널로 안내됩니다.">
          <form className="space-y-3" onSubmit={handleSubmit}>
            <FormField label="문의 유형" htmlFor="inquiryType">
              <select
                id="inquiryType"
                className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                value={type}
                onChange={(event) => setType(event.target.value as SupportInquiryType)}
              >
                {INQUIRY_TYPES.map((item) => (
                  <option key={item.value} value={item.value}>{item.label}</option>
                ))}
              </select>
            </FormField>
            <FormField label="제목" htmlFor="inquirySubject">
              <Input
                id="inquirySubject"
                value={subject}
                onChange={(event) => setSubject(event.target.value)}
                placeholder="예: 결제는 됐는데 티켓이 보이지 않아요"
              />
            </FormField>
            <div className="grid gap-3 md:grid-cols-2">
              <FormField label="예매번호/결제번호" htmlFor="bookingReference">
                <Input
                  id="bookingReference"
                  value={bookingReference}
                  onChange={(event) => setBookingReference(event.target.value)}
                  placeholder="선택 입력"
                />
              </FormField>
              <FormField label="티켓번호" htmlFor="ticketNumber">
                <Input
                  id="ticketNumber"
                  value={ticketNumber}
                  onChange={(event) => setTicketNumber(event.target.value)}
                  placeholder="선택 입력"
                />
              </FormField>
            </div>
            <FormField label="문의 내용" htmlFor="inquiryBody">
              <textarea
                id="inquiryBody"
                className="min-h-36 w-full rounded-xl border border-line-200 bg-white px-3 py-2 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                value={body}
                onChange={(event) => setBody(event.target.value)}
                placeholder="상황을 최대한 구체적으로 적어 주세요."
              />
            </FormField>
            {errorMessage ? <p className="text-sm text-red-600">{errorMessage}</p> : null}
            {notice ? <p className="text-sm text-blue-700">{notice}</p> : null}
            <Button type="submit" disabled={submitting}>
              {submitting ? "접수 중..." : "문의 접수"}
            </Button>
          </form>
        </Card>

        <Card title="내 문의 내역" description="문의 상태와 관리자 답변을 확인합니다.">
          {loading ? <p className="text-sm text-ink-700">문의 내역을 불러오는 중입니다...</p> : null}
          {!loading && inquiries.length === 0 ? (
            <p className="text-sm text-ink-700">아직 등록한 문의가 없습니다.</p>
          ) : null}
          <ul className="space-y-3">
            {inquiries.map((inquiry) => (
              <li key={inquiry.inquiryId} className="rounded-2xl border border-line-200 bg-slate-50 p-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-ink-900">{inquiry.subject}</p>
                    <p className="mt-1 text-xs text-ink-500">
                      {getTypeLabel(inquiry.type)} · {formatDateTime(inquiry.createdAt)}
                    </p>
                  </div>
                  <span className="rounded-full border border-line-200 bg-white px-2 py-1 text-xs font-semibold text-brand-700">
                    {getStatusLabel(inquiry.status)}
                  </span>
                </div>
                <p className="mt-3 text-sm text-ink-700">{inquiry.body}</p>
                {inquiry.bookingReference || inquiry.ticketNumber ? (
                  <p className="mt-2 text-xs text-ink-500">
                    예매/결제: {inquiry.bookingReference ?? "-"} · 티켓: {inquiry.ticketNumber ?? "-"}
                  </p>
                ) : null}
                {inquiry.adminResponse ? (
                  <div className="mt-3 rounded-xl border border-blue-100 bg-blue-50 p-3 text-sm text-blue-800">
                    <p className="font-semibold">관리자 답변</p>
                    <p className="mt-1 whitespace-pre-wrap">{inquiry.adminResponse}</p>
                    <p className="mt-2 text-xs">답변 시각: {formatDateTime(inquiry.answeredAt)}</p>
                  </div>
                ) : null}
              </li>
            ))}
          </ul>
        </Card>
      </section>
    </main>
  );
}