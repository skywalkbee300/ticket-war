import { useEffect, useMemo, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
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
  const [sessionNotice, setSessionNotice] = useState<string | null>(null);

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

  useEffect(() => {
    const reason = consumeAuthFailureReason();
    if (reason === "SESSION_EXPIRED") {
      setSessionNotice("세션이 만료되었습니다. 다시 로그인해 주세요.");
    }
  }, []);

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const hasFieldError = Boolean(errors.email || errors.password);
  const routeNotice = (location.state as { message?: string } | null)?.message ?? null;
  const notice = useMemo(() => {
    if (errorMessage || hasFieldError) {
      return null;
    }
    return routeNotice ?? sessionNotice;
  }, [errorMessage, hasFieldError, routeNotice, sessionNotice]);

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
      </Card>
    </main>
  );
}
