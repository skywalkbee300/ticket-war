import { useEffect, useState, type FormEvent } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "@/features/auth/model";
import { getApiErrorMessage } from "@/shared/api";
import { consumeAuthFailureReason } from "@/shared/auth/session";
import { Button, Card, FormField, Input } from "@/shared/ui";

interface LoginFormState {
  email: string;
  password: string;
}

export function LoginPage() {
  const { isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState<LoginFormState>({ email: "", password: "" });
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [sessionNotice, setSessionNotice] = useState<string | null>(null);

  useEffect(() => {
    const reason = consumeAuthFailureReason();
    if (reason === "SESSION_EXPIRED") {
      setSessionNotice("세션이 만료되었습니다. 다시 로그인해 주세요.");
    }
  }, []);

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const routeNotice = (location.state as { message?: string } | null)?.message ?? null;
  const notice = errorMessage ? null : routeNotice ?? sessionNotice;

  const onChange = (key: keyof LoginFormState, value: string) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const onSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setIsSubmitting(true);
    setErrorMessage(null);
    setSessionNotice(null);

    try {
      await login(form);
      navigate("/", { replace: true });
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "로그인 처리 중 오류가 발생했습니다."));
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="app-shell flex items-center justify-center">
      <Card
        className="w-full max-w-md"
        title="로그인"
        description="이메일과 비밀번호를 입력해 로그인하세요."
      >
        <form className="space-y-2" onSubmit={onSubmit}>
          <FormField label="이메일" htmlFor="email">
            <Input
              id="email"
              type="email"
              value={form.email}
              onChange={(event) => onChange("email", event.target.value)}
              autoComplete="email"
              placeholder="user1@test.com"
            />
          </FormField>

          <FormField label="비밀번호" htmlFor="password">
            <Input
              id="password"
              type="password"
              value={form.password}
              onChange={(event) => onChange("password", event.target.value)}
              autoComplete="current-password"
              placeholder="비밀번호를 입력하세요"
              hasError={Boolean(errorMessage)}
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
