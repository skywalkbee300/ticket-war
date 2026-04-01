import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { ApiError } from "../../shared/api";
import { Button, Card, FormField, Input } from "../../shared/ui";
import { useAuth } from "../../features/auth/model";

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

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const notice = (location.state as { message?: string } | null)?.message;

  const onChange = (key: keyof LoginFormState, value: string) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const onSubmit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setIsSubmitting(true);
    setErrorMessage(null);

    try {
      await login(form);
      navigate("/", { replace: true });
    } catch (error) {
      if (error instanceof ApiError) {
        setErrorMessage(error.detail ?? error.message);
      } else {
        setErrorMessage("로그인 처리 중 오류가 발생했습니다.");
      }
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

          <FormField label="비밀번호" htmlFor="password" error={errorMessage}>
            <Input
              id="password"
              type="password"
              value={form.password}
              onChange={(event) => onChange("password", event.target.value)}
              autoComplete="current-password"
              placeholder="비밀번호를 입력하세요."
              hasError={Boolean(errorMessage)}
            />
          </FormField>

          {notice ? <p className="text-xs text-emerald-700">{notice}</p> : null}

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

