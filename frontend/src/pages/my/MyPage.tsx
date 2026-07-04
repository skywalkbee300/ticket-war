import { useEffect, useState } from "react";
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
import { Button, Card, Input } from "@/shared/ui";

const ROLE_LABEL: Record<string, string> = {
  USER: "일반 사용자",
  ADMIN: "관리자",
  SUPER_ADMIN: "슈퍼 관리자",
  OPS_ADMIN: "운영 관리자",
  POLICY_ADMIN: "정책 관리자",
  GAME_ADMIN: "경기 관리자",
  SEAT_ADMIN: "좌석 관리자",
  PAYMENT_ADMIN: "결제 관리자",
  BOX_OFFICE_ADMIN: "매표소 관리자",
  GATE_ADMIN: "검표 관리자",
  AUDITOR: "감사 담당자",
};

const AGREEMENT_LABEL: Record<string, string> = {
  TERMS_OF_SERVICE: "서비스 이용약관",
  PRIVACY_POLICY: "개인정보 처리방침",
  MARKETING_NOTICE: "마케팅 정보 수신",
};

const USER_STATUS_LABEL: Record<string, string> = {
  ACTIVE: "정상 이용 중",
  INACTIVE: "비활성화됨",
  DELETED: "탈퇴 처리됨",
};

const MEMBERSHIP_STATUS_LABEL: Record<string, string> = {
  ACTIVE: "이용 중",
  EXPIRED: "만료됨",
  CANCELED: "해지됨",
};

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

function toRoleLabel(role: string | null): string {
  if (!role) {
    return "확인 필요";
  }
  return ROLE_LABEL[role] ?? role;
}

function toUserStatusLabel(status: string | null | undefined): string {
  if (!status) {
    return "확인 필요";
  }
  return USER_STATUS_LABEL[status] ?? status;
}

function toMembershipStatusLabel(status: string): string {
  return MEMBERSHIP_STATUS_LABEL[status] ?? status;
}

function membershipSummary(memberships: MembershipSubscription[]): string {
  if (memberships.length === 0) {
    return "활성 멤버십 없음";
  }
  return memberships.map((membership) => membership.planName).join(", ");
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
      <header className="service-hero mb-8">
        <p className="eyebrow">my page</p>
        <h1 className="section-title mt-3">마이페이지</h1>
        <p className="section-desc">
          예매에 필요한 계정 정보, 보안 설정, 알림 동의, 멤버십 상태를 한 곳에서 관리합니다.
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

      <section className="grid gap-4 lg:grid-cols-[1fr_1fr]">
        <Card title="계정 요약" description="서버에 저장된 현재 계정 정보입니다.">
          {loading ? <p className="text-sm text-ink-700">계정 정보를 불러오는 중입니다...</p> : null}
          <dl className="grid gap-3 text-sm text-ink-700 sm:grid-cols-2">
            <div>
              <dt className="font-semibold text-ink-900">사용자 ID</dt>
              <dd>{account?.userId ?? "-"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">이메일</dt>
              <dd>{account?.email ?? "-"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">권한</dt>
              <dd>{toRoleLabel(account?.role ?? null)}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">계정 상태</dt>
              <dd>{toUserStatusLabel(account?.status)}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">표시 이름</dt>
              <dd>{account?.displayName || "아직 등록하지 않음"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">연락처</dt>
              <dd>{account?.phoneNumber || "아직 등록하지 않음"}</dd>
            </div>
            <div>
              <dt className="font-semibold text-ink-900">멤버십</dt>
              <dd>{membershipSummary(memberships)}</dd>
            </div>
          </dl>
          {memberships.length > 0 ? (
            <ul className="mt-4 space-y-2 text-xs text-ink-700">
              {memberships.map((membership) => (
                <li key={`${membership.planCode}-${membership.endsAt}`}>
                  {membership.planName} · {toMembershipStatusLabel(membership.status)} · 만료{" "}
                  {formatDateTime(membership.endsAt)}
                </li>
              ))}
            </ul>
          ) : null}
        </Card>

        <Card title="빠른 이동" description="예매 후 확인해야 할 사용자 기능을 모았습니다.">
          <div className="grid gap-2 sm:grid-cols-2">
            <Link to="/bookings">
              <Button type="button" variant="ghost" className="w-full">
                내 예매
              </Button>
            </Link>
            <Link to="/tickets">
              <Button type="button" variant="ghost" className="w-full">
                내 티켓
              </Button>
            </Link>
            <Link to="/transactions">
              <Button type="button" variant="ghost" className="w-full">
                거래내역/영수증
              </Button>
            </Link>
            <Link to="/memberships">
              <Button type="button" variant="ghost" className="w-full">
                멤버십 센터
              </Button>
            </Link>
            <Link to="/notifications">
              <Button type="button" variant="ghost" className="w-full">
                내 알림 {unreadCount > 0 ? `(${unreadCount})` : ""}
              </Button>
            </Link>
            <Link to="/sports">
              <Button type="button" variant="ghost" className="w-full">
                경기 탐색
              </Button>
            </Link>
          </div>
        </Card>
      </section>

      <section className="mt-4 grid gap-4 lg:grid-cols-[1fr_1fr]">
        <Card title="개인정보 수정" description="표시 이름과 연락처를 서버 계정 정보로 관리합니다.">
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
        </Card>

        <Card title="비밀번호/세션" description="비밀번호를 변경하거나 다른 기기 세션을 만료합니다.">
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
        </Card>
      </section>

      <section className="mt-4 grid gap-4 lg:grid-cols-[1fr_1fr]">
        <Card title="약관/개인정보 동의" description="필수/선택 동의 상태와 버전을 확인합니다.">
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
        </Card>

        <Card title="계정 비활성화/탈퇴" description="탈퇴 시 개인정보 마스킹 정책을 적용할 수 있습니다.">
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
        </Card>
      </section>
    </main>
  );
}
