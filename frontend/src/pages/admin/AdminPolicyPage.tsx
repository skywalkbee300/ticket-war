import { useCallback, useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import {
  getAdminStadiumPolicyApi,
  upsertAdminStadiumPolicyApi,
} from "@/features/admin-policy/api/admin-policy-api";
import type { AdminStadiumPolicy } from "@/features/admin-policy/model/types";
import { getGamesApi } from "@/features/seat/api/seat-api";
import { ApiError, getApiErrorMessage, getApiFieldErrors } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

interface PolicyFormState {
  maxTicketsPerUserPerGame: string;
  openMinutesBeforeGame: string;
  closeMinutesBeforeGame: string;
  cancellationDeadlineMinutesBeforeGame: string;
}

const EMPTY_FORM: PolicyFormState = {
  maxTicketsPerUserPerGame: "",
  openMinutesBeforeGame: "",
  closeMinutesBeforeGame: "",
  cancellationDeadlineMinutesBeforeGame: "",
};

function toFormState(policy: AdminStadiumPolicy): PolicyFormState {
  return {
    maxTicketsPerUserPerGame: String(policy.maxTicketsPerUserPerGame),
    openMinutesBeforeGame: String(policy.openMinutesBeforeGame),
    closeMinutesBeforeGame: String(policy.closeMinutesBeforeGame),
    cancellationDeadlineMinutesBeforeGame: String(policy.cancellationDeadlineMinutesBeforeGame),
  };
}

function formatUpdatedAt(updatedAt: string | null): string {
  if (!updatedAt) {
    return "-";
  }
  const parsed = new Date(updatedAt);
  if (Number.isNaN(parsed.getTime())) {
    return updatedAt;
  }
  return parsed.toLocaleString();
}

function getAdminPolicyErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiError) {
    switch (error.code) {
      case "COMMON_FORBIDDEN":
        return "관리자 권한이 필요합니다.";
      case "COMMON_NOT_FOUND":
        return "등록된 경기장 정보를 찾을 수 없습니다.";
      default:
        return getApiErrorMessage(error, fallback);
    }
  }
  return getApiErrorMessage(error, fallback);
}

function toPositiveInteger(value: string): number | null {
  const parsed = Number(value);
  if (!Number.isInteger(parsed) || parsed <= 0) {
    return null;
  }
  return parsed;
}

function toNonNegativeInteger(value: string): number | null {
  const parsed = Number(value);
  if (!Number.isInteger(parsed) || parsed < 0) {
    return null;
  }
  return parsed;
}

export function AdminPolicyPage() {
  const [stadiumName, setStadiumName] = useState("");
  const [stadiumOptions, setStadiumOptions] = useState<string[]>([]);
  const [selectedPolicy, setSelectedPolicy] = useState<AdminStadiumPolicy | null>(null);
  const [form, setForm] = useState<PolicyFormState>(EMPTY_FORM);
  const [formErrors, setFormErrors] = useState<Record<string, string>>({});
  const [lookupLoading, setLookupLoading] = useState(false);
  const [saveLoading, setSaveLoading] = useState(false);
  const [lookupError, setLookupError] = useState<string | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const canLookup = stadiumName.trim().length > 0 && !lookupLoading;
  const canSave = selectedPolicy !== null && !saveLoading && !lookupLoading;

  const clearMessages = useCallback(() => {
    setLookupError(null);
    setSaveError(null);
    setNotice(null);
  }, []);

  useEffect(() => {
    let mounted = true;

    void (async () => {
      try {
        const response = await getGamesApi();
        if (!mounted) {
          return;
        }

        const uniqueStadiums = Array.from(
          new Set(response.games.map((game) => game.stadiumName.trim()).filter(Boolean))
        ).sort((a, b) => a.localeCompare(b, "ko-KR"));
        setStadiumOptions(uniqueStadiums);

        if (uniqueStadiums.length > 0) {
          setStadiumName((prev) => (prev ? prev : uniqueStadiums[0]));
        }
      } catch {
        if (mounted) {
          setStadiumOptions([]);
        }
      }
    })();

    return () => {
      mounted = false;
    };
  }, []);

  const handleLookup = useCallback(async () => {
    const trimmed = stadiumName.trim();
    if (!trimmed) {
      setLookupError("경기장 이름을 입력해 주세요.");
      return;
    }

    clearMessages();
    setFormErrors({});
    setLookupLoading(true);

    try {
      const response = await getAdminStadiumPolicyApi(trimmed);
      setSelectedPolicy(response);
      setForm(toFormState(response));
      setNotice(
        `${response.stadiumName} 정책을 조회했습니다. (소스: ${response.policySource})`
      );
    } catch (error) {
      setSelectedPolicy(null);
      setForm(EMPTY_FORM);
      setLookupError(
        getAdminPolicyErrorMessage(error, "정책 조회 중 오류가 발생했습니다.")
      );
    } finally {
      setLookupLoading(false);
    }
  }, [clearMessages, stadiumName]);

  const handleLookupSubmit = useCallback(
    (event: FormEvent<HTMLFormElement>) => {
      event.preventDefault();
      void handleLookup();
    },
    [handleLookup]
  );

  const handleFormChange = useCallback(
    (field: keyof PolicyFormState, value: string) => {
      setForm((prev) => ({
        ...prev,
        [field]: value,
      }));
      setFormErrors((prev) => {
        if (!prev[field]) {
          return prev;
        }
        const next = { ...prev };
        delete next[field];
        return next;
      });
      setSaveError(null);
      setNotice(null);
    },
    []
  );

  const handleSave = useCallback(async () => {
    const trimmed = stadiumName.trim();
    if (!trimmed) {
      setSaveError("경기장 이름을 입력해 주세요.");
      return;
    }

    const nextMaxTickets = toPositiveInteger(form.maxTicketsPerUserPerGame);
    const nextOpenMinutes = toPositiveInteger(form.openMinutesBeforeGame);
    const nextCloseMinutes = toNonNegativeInteger(form.closeMinutesBeforeGame);
    const nextCancellationMinutes = toNonNegativeInteger(
      form.cancellationDeadlineMinutesBeforeGame
    );

    const nextErrors: Record<string, string> = {};
    if (nextMaxTickets === null) {
      nextErrors.maxTicketsPerUserPerGame = "최대 예매 수는 1 이상의 정수여야 합니다.";
    }
    if (nextOpenMinutes === null) {
      nextErrors.openMinutesBeforeGame = "예매 오픈 시점은 1 이상의 정수여야 합니다.";
    }
    if (nextCloseMinutes === null) {
      nextErrors.closeMinutesBeforeGame = "예매 마감 시점은 0 이상의 정수여야 합니다.";
    }
    if (nextCancellationMinutes === null) {
      nextErrors.cancellationDeadlineMinutesBeforeGame =
        "취소 마감 시점은 0 이상의 정수여야 합니다.";
    }

    if (
      nextOpenMinutes !== null &&
      nextCloseMinutes !== null &&
      nextOpenMinutes <= nextCloseMinutes
    ) {
      nextErrors.openMinutesBeforeGame = "오픈 시점은 마감 시점보다 커야 합니다.";
      nextErrors.closeMinutesBeforeGame = "마감 시점은 오픈 시점보다 작아야 합니다.";
    }

    setFormErrors(nextErrors);
    if (Object.keys(nextErrors).length > 0) {
      return;
    }

    clearMessages();
    setSaveLoading(true);

    try {
      const response = await upsertAdminStadiumPolicyApi({
        stadiumName: trimmed,
        maxTicketsPerUserPerGame: nextMaxTickets!,
        openMinutesBeforeGame: nextOpenMinutes!,
        closeMinutesBeforeGame: nextCloseMinutes!,
        cancellationDeadlineMinutesBeforeGame: nextCancellationMinutes!,
      });
      setSelectedPolicy(response);
      setForm(toFormState(response));
      setFormErrors({});
      setNotice(
        `${response.stadiumName} 정책을 저장했습니다. (마지막 수정: ${formatUpdatedAt(
          response.updatedAt
        )})`
      );
    } catch (error) {
      const fieldErrors = getApiFieldErrors(error);
      if (fieldErrors.length > 0) {
        const mappedErrors = fieldErrors.reduce<Record<string, string>>((acc, item) => {
          acc[item.field] = item.message;
          return acc;
        }, {});
        setFormErrors((prev) => ({
          ...prev,
          ...mappedErrors,
        }));
      }
      setSaveError(
        getAdminPolicyErrorMessage(error, "정책 저장 중 오류가 발생했습니다.")
      );
    } finally {
      setSaveLoading(false);
    }
  }, [clearMessages, form, stadiumName]);

  const policyMeta = useMemo(() => {
    if (!selectedPolicy) {
      return null;
    }
    return [
      { label: "정책 소스", value: selectedPolicy.policySource },
      {
        label: "마지막 수정자",
        value: selectedPolicy.updatedBy === null ? "-" : String(selectedPolicy.updatedBy),
      },
      { label: "마지막 수정 시각", value: formatUpdatedAt(selectedPolicy.updatedAt) },
    ];
  }, [selectedPolicy]);

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          admin
        </p>
        <h1 className="section-title mt-3">경기장 예매 정책 관리</h1>
        <p className="section-desc">
          경기장별 예매 정책을 조회/수정합니다. 관리자 권한이 없는 경우 저장이 거절됩니다.
        </p>
      </header>

      <div className="mb-4 flex gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/admin/ops">
          <Button type="button" variant="ghost">
            운영 수동조치 콘솔
          </Button>
        </Link>
        <Link to="/admin/games">
          <Button type="button" variant="ghost">
            경기/좌석 운영 관리
          </Button>
        </Link>
        <Link to="/admin/tickets/check-in">
          <Button type="button" variant="ghost">
            티켓 검표 콘솔
          </Button>
        </Link>
      </div>

      <section className="grid gap-4 lg:grid-cols-[minmax(0,420px)_1fr]">
        <Card
          title="경기장 조회"
          description="경기장 이름을 입력하고 현재 정책을 불러오세요."
        >
          <form className="space-y-3" onSubmit={handleLookupSubmit}>
            <FormField
              label="경기장 이름"
              htmlFor="stadiumName"
              error={lookupError}
              helperText="예: 잠실 야구장"
            >
              <Input
                id="stadiumName"
                list="stadium-options"
                value={stadiumName}
                onChange={(event) => {
                  setStadiumName(event.target.value);
                  setLookupError(null);
                  setSaveError(null);
                }}
                placeholder="경기장 이름 입력"
              />
            </FormField>

            <datalist id="stadium-options">
              {stadiumOptions.map((name) => (
                <option key={name} value={name} />
              ))}
            </datalist>

            <div className="flex flex-wrap gap-2">
              <Button type="submit" disabled={!canLookup}>
                {lookupLoading ? "조회 중..." : "정책 조회"}
              </Button>
              <Button
                type="button"
                variant="ghost"
                onClick={() => {
                  setSelectedPolicy(null);
                  setForm(EMPTY_FORM);
                  setFormErrors({});
                  clearMessages();
                }}
              >
                조회 결과 초기화
              </Button>
            </div>
          </form>

          {stadiumOptions.length > 0 ? (
            <div className="mt-4">
              <p className="mb-2 text-xs font-medium text-ink-700">빠른 선택</p>
              <div className="flex flex-wrap gap-2">
                {stadiumOptions.map((name) => (
                  <button
                    key={name}
                    type="button"
                    className="rounded-lg border border-line-200 bg-white px-2 py-1 text-xs text-ink-700 hover:bg-slate-100"
                    onClick={() => setStadiumName(name)}
                  >
                    {name}
                  </button>
                ))}
              </div>
            </div>
          ) : null}
        </Card>

        <Card
          title="정책 편집"
          description="조회한 경기장 정책을 수정하고 저장합니다."
        >
          {!selectedPolicy ? (
            <p className="text-sm text-ink-700">
              좌측에서 경기장을 조회하면 정책 편집 폼이 활성화됩니다.
            </p>
          ) : (
            <div className="space-y-4">
              <div className="grid gap-3 sm:grid-cols-2">
                <FormField
                  label="1인 최대 예매 수"
                  htmlFor="maxTicketsPerUserPerGame"
                  error={formErrors.maxTicketsPerUserPerGame}
                >
                  <Input
                    id="maxTicketsPerUserPerGame"
                    type="number"
                    min={1}
                    value={form.maxTicketsPerUserPerGame}
                    onChange={(event) =>
                      handleFormChange("maxTicketsPerUserPerGame", event.target.value)
                    }
                    hasError={Boolean(formErrors.maxTicketsPerUserPerGame)}
                  />
                </FormField>

                <FormField
                  label="예매 오픈 시점(분)"
                  htmlFor="openMinutesBeforeGame"
                  error={formErrors.openMinutesBeforeGame}
                >
                  <Input
                    id="openMinutesBeforeGame"
                    type="number"
                    min={1}
                    value={form.openMinutesBeforeGame}
                    onChange={(event) =>
                      handleFormChange("openMinutesBeforeGame", event.target.value)
                    }
                    hasError={Boolean(formErrors.openMinutesBeforeGame)}
                  />
                </FormField>

                <FormField
                  label="예매 마감 시점(분)"
                  htmlFor="closeMinutesBeforeGame"
                  error={formErrors.closeMinutesBeforeGame}
                >
                  <Input
                    id="closeMinutesBeforeGame"
                    type="number"
                    min={0}
                    value={form.closeMinutesBeforeGame}
                    onChange={(event) =>
                      handleFormChange("closeMinutesBeforeGame", event.target.value)
                    }
                    hasError={Boolean(formErrors.closeMinutesBeforeGame)}
                  />
                </FormField>

                <FormField
                  label="취소 마감 시점(분)"
                  htmlFor="cancellationDeadlineMinutesBeforeGame"
                  error={formErrors.cancellationDeadlineMinutesBeforeGame}
                >
                  <Input
                    id="cancellationDeadlineMinutesBeforeGame"
                    type="number"
                    min={0}
                    value={form.cancellationDeadlineMinutesBeforeGame}
                    onChange={(event) =>
                      handleFormChange(
                        "cancellationDeadlineMinutesBeforeGame",
                        event.target.value
                      )
                    }
                    hasError={Boolean(formErrors.cancellationDeadlineMinutesBeforeGame)}
                  />
                </FormField>
              </div>

              <Button type="button" onClick={() => void handleSave()} disabled={!canSave}>
                {saveLoading ? "저장 중..." : "정책 저장"}
              </Button>

              {policyMeta ? (
                <ul className="rounded-xl border border-line-200 bg-slate-50 p-3 text-sm text-ink-700">
                  {policyMeta.map((meta) => (
                    <li key={meta.label} className="py-0.5">
                      <span className="font-medium text-ink-900">{meta.label}:</span> {meta.value}
                    </li>
                  ))}
                </ul>
              ) : null}
            </div>
          )}

          {saveError ? <p className="mt-3 text-sm text-red-600">{saveError}</p> : null}
          {notice ? <p className="mt-3 text-sm text-blue-700">{notice}</p> : null}
        </Card>
      </section>
    </main>
  );
}
