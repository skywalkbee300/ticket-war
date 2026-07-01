import { useMemo, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link, Navigate, useLocation, useNavigate } from "react-router";
import {
  confirmPasswordResetApi,
  requestPasswordResetApi,
} from "@/features/account/api/account-api";
import { loginFormSchema, type LoginFormValues } from "@/features/auth/model/auth-form-schema";
import { useAuth } from "@/features/auth/model";
import { getApiErrorMessage } from "@/shared/api";
import { consumeAuthFailureReason } from "@/shared/auth/session";
import { Button, Card, FormField, Input } from "@/shared/ui";

export function LoginPage() {
  const { isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [resetEmail, setResetEmail] = useState("");
  const [resetToken, setResetToken] = useState("");
  const [resetPassword, setResetPassword] = useState("");
  const [resetNotice, setResetNotice] = useState<string | null>(null);
  const [resetError, setResetError] = useState<string | null>(null);
  const [resetLoading, setResetLoading] = useState(false);
  const [sessionNotice, setSessionNotice] = useState<string | null>(() => {
    const reason = consumeAuthFailureReason();
    return reason === "SESSION_EXPIRED" ? "세션이 만료되었습니다. 다시 로그인해 주세요." : null;
  });

  const {
    register,
    clearErrors,
    formState: { errors, isSubmitting },
    handleSubmit,
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginFormSchema),
    defaultValues: {
      email: "",
      password: "",
    },
  });

  const hasFieldError = Boolean(errors.email || errors.password);
  const routeNotice = (location.state as { message?: string } | null)?.message ?? null;
  const notice = useMemo(() => {
    if (errorMessage || hasFieldError) {
      return null;
    }
    return routeNotice ?? sessionNotice;
  }, [errorMessage, hasFieldError, routeNotice, sessionNotice]);

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const onValidSubmit = async (values: LoginFormValues) => {
    setErrorMessage(null);
    setSessionNotice(null);
    clearErrors();

    try {
      await login(values);
      navigate("/", { replace: true });
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "로그인 처리 중 오류가 발생했습니다."));
    }
  };

  const onInvalidSubmit = () => {
    setErrorMessage(null);
  };

  async function handlePasswordResetRequest() {
    setResetLoading(true);
    setResetNotice(null);
    setResetError(null);
    try {
      await requestPasswordResetApi({ email: resetEmail.trim() });
      setResetNotice("재설정 요청을 접수했습니다. 안내받은 재설정 토큰을 입력해 주세요.");
    } catch (error) {
      setResetError(getApiErrorMessage(error, "비밀번호 재설정 요청 중 오류가 발생했습니다."));
    } finally {
      setResetLoading(false);
    }
  }

  async function handlePasswordResetConfirm() {
    setResetLoading(true);
    setResetNotice(null);
    setResetError(null);
    try {
      await confirmPasswordResetApi({
        resetToken: resetToken.trim(),
        newPassword: resetPassword,
      });
      setResetPassword("");
      setResetToken("");
      setResetNotice("비밀번호를 재설정했습니다. 새 비밀번호로 로그인해 주세요.");
    } catch (error) {
      setResetError(getApiErrorMessage(error, "비밀번호 재설정 확인 중 오류가 발생했습니다."));
    } finally {
      setResetLoading(false);
    }
  }

  return (
    <main className="app-shell flex items-center justify-center">
      <Card
        className="w-full max-w-md"
        title="로그인"
        description="이메일과 비밀번호를 입력해 로그인하세요."
      >
        <form className="space-y-2" onSubmit={handleSubmit(onValidSubmit, onInvalidSubmit)} noValidate>
          <FormField label="이메일" htmlFor="email" error={errors.email?.message}>
            <Input
              id="email"
              type="text"
              autoComplete="email"
              placeholder="user1@test.com"
              hasError={Boolean(errors.email)}
              {...register("email")}
            />
          </FormField>

          <FormField label="비밀번호" htmlFor="password" error={errors.password?.message}>
            <Input
              id="password"
              type="password"
              autoComplete="current-password"
              placeholder="비밀번호를 입력하세요"
              hasError={Boolean(errors.password) || Boolean(errorMessage)}
              {...register("password")}
            />
          </FormField>

          {notice ? <p className="text-xs text-emerald-700">{notice}</p> : null}
          {errorMessage ? <p className="text-xs text-red-600">{errorMessage}</p> : null}

          <Button type="submit" className="mt-2 w-full" disabled={isSubmitting}>
            {isSubmitting ? "로그인 중..." : "로그인"}
          </Button>
        </form>

        <p className="mt-4 text-center text-sm text-ink-700">
          계정이 없나요?{" "}
          <Link to="/signup" className="font-medium text-brand-700 underline underline-offset-2">
            회원가입
          </Link>
        </p>

        <div className="mt-6 rounded-2xl border border-line-200 bg-slate-50 p-4">
          <h2 className="text-sm font-semibold text-ink-900">비밀번호를 잊으셨나요?</h2>
          <p className="mt-1 text-xs text-ink-600">
            재설정을 요청하고, 별도 안내받은 토큰으로 새 비밀번호를 설정합니다.
          </p>
          <div className="mt-3 grid gap-2">
            <Input
              type="email"
              value={resetEmail}
              onChange={(event) => setResetEmail(event.target.value)}
              placeholder="가입 이메일"
              autoComplete="email"
            />
            <Button
              type="button"
              variant="ghost"
              disabled={resetLoading || !resetEmail.trim()}
              onClick={() => void handlePasswordResetRequest()}
            >
              재설정 요청
            </Button>
            <Input
              value={resetToken}
              onChange={(event) => setResetToken(event.target.value)}
              placeholder="재설정 토큰"
              autoComplete="one-time-code"
            />
            <Input
              type="password"
              value={resetPassword}
              onChange={(event) => setResetPassword(event.target.value)}
              placeholder="새 비밀번호"
              autoComplete="new-password"
            />
            <Button
              type="button"
              disabled={resetLoading || !resetToken.trim() || !resetPassword}
              onClick={() => void handlePasswordResetConfirm()}
            >
              비밀번호 재설정
            </Button>
          </div>
          {resetNotice ? <p className="mt-3 text-xs text-emerald-700">{resetNotice}</p> : null}
          {resetError ? <p className="mt-3 text-xs text-red-600">{resetError}</p> : null}
        </div>
      </Card>
    </main>
  );
}
