import { formatKoreaDateTime } from "@/shared/lib/korea-date";
import { useEffect, useState, type ReactNode } from "react";
import { Link } from "react-router";
import {
  changePasswordApi,
  deactivateAccountApi,
  getAgreementStatusApi,
  getMyAccountApi,
  logoutAllSessionsApi,
  updateAgreementApi,
  updateMyAccountApi,
} from "@/features/account/api/account-api";
import type { AgreementDocument, MyAccount } from "@/features/account/model/types";
import { useAuth } from "@/features/auth/model";
import { getMyMembershipsApi } from "@/features/membership/api/membership-api";
import type { MembershipSubscription } from "@/features/membership/model/types";
import { getUnreadNotificationCountApi } from "@/features/notification/api/notification-api";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Input } from "@/shared/ui";

const AGREEMENT_LABEL: Record<string, string> = {
  TERMS_OF_SERVICE: "서비스 이용약관",
  PRIVACY_POLICY: "개인정보 처리방침",
  MARKETING_NOTICE: "마케팅 정보 수신",
};

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return formatKoreaDateTime(parsed);
}

function membershipSummary(memberships: MembershipSubscription[]): string {
  if (memberships.length === 0) {
    return "활성 멤버십 없음";
  }
  const scoped = memberships.filter(membership => membership.teamCode);
  return scoped.length > 0 ? scoped.map(membership => membership.planName).join(", ") : "활성 멤버십 없음";
}

export function MyPage() {
  const { logout } = useAuth();
  const [account, setAccount] = useState<MyAccount | null>(null);
  const [draft, setDraft] = useState({ displayName: "", phoneNumber: "" });
  const [memberships, setMemberships] = useState<MembershipSubscription[]>([]);
  const [agreements, setAgreements] = useState<AgreementDocument[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [passwordForm, setPasswordForm] = useState({ currentPassword: "", newPassword: "" });
  const [deactivateReason, setDeactivateReason] = useState("");
  const [loading, setLoading] = useState(true);
  const [message, setMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      setLoading(true);
      try {
        const [accountResponse, membershipResponse, unreadResponse, agreementResponse] =
          await Promise.all([
            getMyAccountApi(),
            getMyMembershipsApi(),
            getUnreadNotificationCountApi(),
            getAgreementStatusApi(),
          ]);
        if (!mounted) {
          return;
        }
        setAccount(accountResponse);
        setDraft({
          displayName: accountResponse.displayName ?? "",
          phoneNumber: accountResponse.phoneNumber ?? "",
        });
        setMemberships(membershipResponse.memberships);
        setUnreadCount(unreadResponse.unreadCount);
        setAgreements(agreementResponse.agreements);
        setErrorMessage(null);
      } catch (error) {
        if (!mounted) {
          return;
        }
        setErrorMessage(getApiErrorMessage(error, "마이페이지 정보를 불러오지 못했습니다."));
      } finally {
        if (mounted) {
          setLoading(false);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, []);

  async function handleSaveProfile() {
    setMessage(null);
    setErrorMessage(null);
    try {
      const response = await updateMyAccountApi({
        displayName: draft.displayName.trim() || null,
        phoneNumber: draft.phoneNumber.trim() || null,
      });
      setAccount(response);
      setMessage("계정 정보를 저장했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "계정 정보 저장 중 오류가 발생했습니다."));
    }
  }

  async function handleChangePassword() {
    setMessage(null);
    setErrorMessage(null);
    try {
      await changePasswordApi(passwordForm);
      setPasswordForm({ currentPassword: "", newPassword: "" });
      setMessage("비밀번호를 변경했습니다. 다른 기기의 로그인 세션은 만료됩니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "비밀번호 변경 중 오류가 발생했습니다."));
    }
  }

  async function handleAgreementChange(agreement: AgreementDocument, agreed: boolean) {
    setMessage(null);
    setErrorMessage(null);
    try {
      const response = await updateAgreementApi({
        documentType: agreement.documentType,
        agreed,
      });
      setAgreements(response.agreements);
      setMessage("동의 상태를 저장했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "동의 상태 저장 중 오류가 발생했습니다."));
    }
  }

  async function handleLogoutAllSessions() {
    setMessage(null);
    setErrorMessage(null);
    try {
      await logoutAllSessionsApi();
      await clearLocalSessionAfterServerInvalidation();
      setMessage("모든 기기의 로그인 세션을 만료했습니다. 현재 기기는 다시 로그인해 주세요.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "모든 세션 로그아웃 처리 중 오류가 발생했습니다."));
    }
  }

  async function handleDeactivate(maskPersonalData: boolean) {
    setMessage(null);
    setErrorMessage(null);
    const confirmed = window.confirm(
      maskPersonalData
        ? "탈퇴 및 개인정보 마스킹을 진행할까요? 처리 후 현재 계정으로 다시 로그인할 수 없습니다."
        : "계정을 비활성화할까요? 처리 후 현재 계정으로 다시 로그인할 수 없습니다."
    );
    if (!confirmed) {
      return;
    }
    try {
      await deactivateAccountApi({
        reason: deactivateReason.trim() || "USER_REQUEST",
        maskPersonalData,
      });
      await clearLocalSessionAfterServerInvalidation();
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "계정 비활성화 처리 중 오류가 발생했습니다."));
    }
  }

  async function clearLocalSessionAfterServerInvalidation() {
    try {
      await logout();
    } catch {
      // 서버 세션은 이미 만료/삭제되었을 수 있으므로 로컬 세션 정리만 보장합니다.
    }
  }

  return (
    <main className="app-shell">
      <header className="service-hero mx-auto mb-8 max-w-3xl">
        <h1 className="section-title">마이페이지</h1>
        <p className="section-desc">
          내 예매와 티켓을 확인하고 계정을 관리하세요.
        </p>
      </header>

      {message ? (
        <p className="mb-4 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-sm text-green-700">
          {message}
        </p>
      ) : null}
      {errorMessage ? (
        <p className="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          {errorMessage}
        </p>
      ) : null}

      <section className="mx-auto max-w-3xl space-y-6">
        <div className="rounded-2xl border border-line-200 bg-white px-6 py-7 sm:px-8">
          {loading ? <p className="text-sm text-ink-600">계정 정보를 불러오는 중입니다...</p> : (
            <>
              <h2 className="text-xl font-bold text-ink-900">{account?.displayName || "내 계정"}</h2>
              <p className="mt-2 break-all text-sm text-ink-600">{account?.email ?? "-"}</p>
              <Link to="/memberships" className="mt-5 inline-flex items-center gap-3 text-sm text-ink-700">
                {membershipSummary(memberships)} <span aria-hidden="true">→</span>
              </Link>
            </>
          )}
        </div>
        <nav aria-label="내 이용 내역" className="overflow-hidden rounded-2xl border border-line-200 bg-white">
          {[
            ["/bookings", "내 예매"],
            ["/tickets", "내 티켓"],
            ["/coupons", "내 쿠폰"],
            ["/transactions", "거래내역/영수증"],
            ["/memberships", "멤버십 센터"],
            ["/notifications", `내 알림${unreadCount > 0 ? ` (${unreadCount})` : ""}`],
          ].map(([to, label]) => (
            <Link key={to} to={to} className="flex min-h-14 items-center justify-between gap-4 border-b border-line-200 px-6 py-4 text-sm font-semibold text-ink-900 transition-colors last:border-b-0 hover:bg-surface-50 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-brand-700 sm:px-8">
              {label}<span aria-hidden="true" className="text-ink-500">→</span>
            </Link>
          ))}
        </nav>
      </section>

      <section aria-label="계정 설정" className="mx-auto mt-10 max-w-3xl space-y-3">
        <h2 className="mb-4 text-lg font-bold text-ink-900">계정 설정</h2>
        <AccountSetting title="개인정보 수정">
          <div className="grid gap-3">
            <label className="text-sm font-medium text-ink-800">
              표시 이름
              <Input
                className="mt-1"
                value={draft.displayName}
                onChange={(event) =>
                  setDraft((current) => ({ ...current, displayName: event.target.value }))
                }
                placeholder="예: 잠실 1루 팬"
              />
            </label>
            <label className="text-sm font-medium text-ink-800">
              연락처
              <Input
                className="mt-1"
                value={draft.phoneNumber}
                onChange={(event) =>
                  setDraft((current) => ({ ...current, phoneNumber: event.target.value }))
                }
                placeholder="예: 010-0000-0000"
              />
            </label>
            <Button type="button" onClick={() => void handleSaveProfile()}>
              계정 정보 저장
            </Button>
          </div>
        </AccountSetting>

        <AccountSetting title="비밀번호 및 로그인 관리">
          <div className="grid gap-3">
            <label className="text-sm font-medium text-ink-800">
              현재 비밀번호
              <Input
                className="mt-1"
                type="password"
                value={passwordForm.currentPassword}
                onChange={(event) =>
                  setPasswordForm((current) => ({
                    ...current,
                    currentPassword: event.target.value,
                  }))
                }
              />
            </label>
            <label className="text-sm font-medium text-ink-800">
              새 비밀번호
              <Input
                className="mt-1"
                type="password"
                value={passwordForm.newPassword}
                onChange={(event) =>
                  setPasswordForm((current) => ({ ...current, newPassword: event.target.value }))
                }
              />
            </label>
            <div className="flex flex-wrap gap-2">
              <Button type="button" onClick={() => void handleChangePassword()}>
                비밀번호 변경
              </Button>
              <Button type="button" variant="ghost" onClick={() => void handleLogoutAllSessions()}>
                모든 세션 로그아웃
              </Button>
            </div>
          </div>
        </AccountSetting>

        <AccountSetting title="약관 및 수신 동의">
          <div className="space-y-3">
            {agreements.map((agreement) => (
              <label
                key={`${agreement.documentType}-${agreement.version}`}
                className="flex items-start gap-3 rounded-2xl border border-line-200 bg-white/80 p-4 text-sm text-ink-800"
              >
                <input
                  className="mt-1 h-4 w-4 accent-brand-700"
                  type="checkbox"
                  checked={agreement.agreed}
                  disabled={agreement.required}
                  onChange={(event) => void handleAgreementChange(agreement, event.target.checked)}
                />
                <span>
                  <span className="font-semibold text-ink-900">
                    {AGREEMENT_LABEL[agreement.documentType] ?? agreement.title}
                  </span>
                  <span className="ml-2 text-xs text-ink-500">
                    {agreement.required ? "필수 동의" : "선택 동의"} · {agreement.version}
                  </span>
                  <span className="ml-2 rounded-full bg-surface-100 px-2 py-0.5 text-xs font-black text-ink-700">
                    {agreement.agreed ? "동의함" : "동의 안 함"}
                  </span>
                  <span className="mt-1 block text-xs text-ink-600">
                    {agreement.summary ?? "상세 약관은 운영 정책 문서를 확인해 주세요."}
                  </span>
                  {!agreement.required ? (
                    <span className="mt-1 block text-xs font-bold text-brand-700">
                      선택 동의는 언제든 켜거나 끌 수 있습니다.
                    </span>
                  ) : null}
                  <span className="mt-1 block text-xs text-ink-500">
                    동의 시각: {formatDateTime(agreement.agreedAt)}
                  </span>
                </span>
              </label>
            ))}
            {agreements.length === 0 ? (
              <p className="text-sm text-ink-600">등록된 약관 문서가 없습니다.</p>
            ) : null}
          </div>
        </AccountSetting>

        <AccountSetting title="계정 비활성화 및 탈퇴">
          <div className="space-y-3">
            <label className="text-sm font-medium text-ink-800">
              사유
              <Input
                className="mt-1"
                value={deactivateReason}
                onChange={(event) => setDeactivateReason(event.target.value)}
                placeholder="예: 사용자 요청"
              />
            </label>
            <p className="text-xs text-ink-600">
              비활성화는 계정 접근을 막고, 탈퇴 마스킹은 이메일/연락처/표시 이름을 제거합니다.
              예매/결제/티켓 데이터는 운영 보존 기준에 따라 유지됩니다.
            </p>
            <div className="flex flex-wrap gap-2">
              <Button type="button" variant="ghost" onClick={() => void handleDeactivate(false)}>
                계정 비활성화
              </Button>
              <Button
                type="button"
                variant="danger"
                onClick={() => void handleDeactivate(true)}
              >
                탈퇴 및 개인정보 마스킹
              </Button>
            </div>
          </div>
        </AccountSetting>
      </section>
    </main>
  );
}

function AccountSetting({ title, children }: { title: string; children: ReactNode }) {
  return (
    <details className="group rounded-2xl border border-line-200 bg-white">
      <summary className="flex min-h-16 cursor-pointer list-none items-center justify-between gap-4 rounded-2xl px-6 py-5 text-sm font-semibold text-ink-900 focus-visible:outline-2 focus-visible:outline-brand-700 sm:px-8 [&::-webkit-details-marker]:hidden">
        {title}<span aria-hidden="true" className="text-ink-500 transition-transform group-open:rotate-180">⌄</span>
      </summary>
      <div className="border-t border-line-200 px-6 py-6 sm:px-8">{children}</div>
    </details>
  );
}
