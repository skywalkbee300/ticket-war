import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router";
import {
  changeAdminUserRoleApi,
  getAdminUsersApi,
} from "@/features/account/api/account-api";
import type {
  AdminUserItem,
  UserStatus,
} from "@/features/account/model/types";
import type { AuthRole } from "@/features/auth/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";
import { AdminFeedback } from "./components/AdminFeedback";

const ROLE_OPTIONS: AuthRole[] = [
  "USER",
  "ADMIN",
  "SUPER_ADMIN",
  "OPS_ADMIN",
  "POLICY_ADMIN",
  "GAME_ADMIN",
  "SEAT_ADMIN",
  "PAYMENT_ADMIN",
  "BOX_OFFICE_ADMIN",
  "GATE_ADMIN",
  "AUDITOR",
];

const STATUS_OPTIONS: UserStatus[] = ["ACTIVE", "INACTIVE", "DELETED"];

const ROLE_LABEL: Record<AuthRole, string> = {
  USER: "일반 사용자",
  ADMIN: "관리자(레거시)",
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

function toRoleLabel(role: AuthRole): string {
  return ROLE_LABEL[role] ?? role;
}

export function AdminAccountPage() {
  const [keyword, setKeyword] = useState("");
  const [roleFilter, setRoleFilter] = useState<AuthRole | "">("");
  const [statusFilter, setStatusFilter] = useState<UserStatus | "">("");
  const [users, setUsers] = useState<AdminUserItem[]>([]);
  const [roleDrafts, setRoleDrafts] = useState<Record<number, AuthRole>>({});
  const [reasonDrafts, setReasonDrafts] = useState<Record<number, string>>({});
  const [loading, setLoading] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const response = await getAdminUsersApi({
        keyword: keyword.trim() || undefined,
        role: roleFilter || undefined,
        status: statusFilter || undefined,
      });
      setUsers(response.users);
      setRoleDrafts(
        Object.fromEntries(response.users.map((user) => [user.userId, user.role]))
      );
      setNotice(null);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "관리자 계정 목록 조회 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, [keyword, roleFilter, statusFilter]);

  useEffect(() => {
    void loadUsers();
    // 최초 진입 시 한 번 조회하고, 필터 변경은 검색 버튼으로 명시 실행합니다.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void loadUsers();
  }

  async function handleChangeRole(user: AdminUserItem) {
    const nextRole = roleDrafts[user.userId] ?? user.role;
    const reason = reasonDrafts[user.userId]?.trim() || null;
    setErrorMessage(null);
    setNotice(null);

    try {
      const updated = await changeAdminUserRoleApi(user.userId, { role: nextRole, reason });
      setUsers((current) =>
        current.map((item) => (item.userId === updated.userId ? updated : item))
      );
      setRoleDrafts((current) => ({ ...current, [updated.userId]: updated.role }));
      setReasonDrafts((current) => ({ ...current, [updated.userId]: "" }));
      setNotice(`${updated.email} 권한을 ${toRoleLabel(updated.role)}로 변경했습니다.`);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "관리자 권한 변경 중 오류가 발생했습니다."));
    }
  }

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">admin</p>
        <h1 className="section-title mt-3">계정/권한 관리</h1>
        <p className="section-desc">
          사용자 계정 상태를 확인하고 SUPER_ADMIN 권한으로 운영 역할을 부여하거나 회수합니다.
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/admin/audit-logs">
          <Button type="button" variant="ghost">
            감사로그 확인
          </Button>
        </Link>
      </div>

      <AdminFeedback errorMessage={errorMessage} notice={notice} className="mb-4" />

      <Card title="계정 검색" description="이메일, 표시 이름, 역할, 상태 기준으로 계정을 조회합니다.">
        <form className="grid gap-3 md:grid-cols-4" onSubmit={handleSearch}>
          <FormField label="키워드" htmlFor="accountKeyword">
            <Input
              id="accountKeyword"
              value={keyword}
              onChange={(event) => setKeyword(event.target.value)}
              placeholder="이메일 또는 표시 이름"
            />
          </FormField>
          <FormField label="역할" htmlFor="accountRole">
            <select
              id="accountRole"
              className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
              value={roleFilter}
              onChange={(event) => setRoleFilter(event.target.value as AuthRole | "")}
            >
              <option value="">전체 역할</option>
              {ROLE_OPTIONS.map((role) => (
                <option key={role} value={role}>
                  {toRoleLabel(role)}
                </option>
              ))}
            </select>
          </FormField>
          <FormField label="상태" htmlFor="accountStatus">
            <select
              id="accountStatus"
              className="h-11 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value as UserStatus | "")}
            >
              <option value="">전체 상태</option>
              {STATUS_OPTIONS.map((status) => (
                <option key={status} value={status}>
                  {status}
                </option>
              ))}
            </select>
          </FormField>
          <div className="flex items-start pt-7">
            <Button type="submit" disabled={loading}>
              {loading ? "조회 중..." : "검색"}
            </Button>
          </div>
        </form>
      </Card>

      <Card
        className="mt-4"
        title="계정 목록"
        description="권한 변경은 감사로그에 남으므로 변경 사유를 함께 입력하는 것을 권장합니다."
      >
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-line-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs uppercase tracking-wide text-ink-600">
              <tr>
                <th className="px-3 py-2">계정</th>
                <th className="px-3 py-2">상태</th>
                <th className="px-3 py-2">현재 권한</th>
                <th className="px-3 py-2">변경 권한</th>
                <th className="px-3 py-2">변경 사유</th>
                <th className="px-3 py-2">작업</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-line-100">
              {users.map((user) => (
                <tr key={user.userId} className="align-top">
                  <td className="px-3 py-3">
                    <p className="font-semibold text-ink-900">{user.email}</p>
                    <p className="text-xs text-ink-600">
                      ID {user.userId} · {user.displayName || "표시 이름 없음"}
                    </p>
                    <p className="text-xs text-ink-500">
                      연락처 {user.phoneNumberMasked || "-"} · 가입 {formatDateTime(user.createdAt)}
                    </p>
                  </td>
                  <td className="px-3 py-3">
                    <p className="font-medium text-ink-800">{user.status}</p>
                    {user.deactivatedAt ? (
                      <p className="text-xs text-ink-500">
                        비활성화 {formatDateTime(user.deactivatedAt)}
                      </p>
                    ) : null}
                  </td>
                  <td className="px-3 py-3">{toRoleLabel(user.role)}</td>
                  <td className="px-3 py-3">
                    <select
                      className="h-10 rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900"
                      value={roleDrafts[user.userId] ?? user.role}
                      onChange={(event) =>
                        setRoleDrafts((current) => ({
                          ...current,
                          [user.userId]: event.target.value as AuthRole,
                        }))
                      }
                    >
                      {ROLE_OPTIONS.map((role) => (
                        <option key={role} value={role}>
                          {toRoleLabel(role)}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td className="px-3 py-3">
                    <Input
                      value={reasonDrafts[user.userId] ?? ""}
                      onChange={(event) =>
                        setReasonDrafts((current) => ({
                          ...current,
                          [user.userId]: event.target.value,
                        }))
                      }
                      placeholder="예: 운영 담당자 권한 부여"
                    />
                  </td>
                  <td className="px-3 py-3">
                    <Button
                      type="button"
                      variant="ghost"
                      onClick={() => void handleChangeRole(user)}
                      disabled={(roleDrafts[user.userId] ?? user.role) === user.role}
                    >
                      권한 변경
                    </Button>
                  </td>
                </tr>
              ))}
              {users.length === 0 ? (
                <tr>
                  <td className="px-3 py-6 text-center text-sm text-ink-600" colSpan={6}>
                    조회된 계정이 없습니다.
                  </td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
      </Card>
    </main>
  );
}
