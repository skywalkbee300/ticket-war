import { useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { signupApi } from "@/features/auth/api/auth-api";
import { useAuth } from "@/features/auth/model";
import { getApiErrorMessage, getApiFieldErrors } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

interface SignupFormState {
  email: string;
  password: string;
}

interface SignupFieldErrors {
  email?: string;
  password?: string;
}

export function SignupPage() {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState<SignupFormState>({ email: "", password: "" });
  const [fieldErrors, setFieldErrors] = useState<SignupFieldErrors>({});
  const [globalErrorMessage, setGlobalErrorMessage] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const onChange = (key: keyof SignupFormState, value: string) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const onSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setIsSubmitting(true);
    setFieldErrors({});
    setGlobalErrorMessage(null);

    try {
      await signupApi(form);
      navigate("/login", {
        replace: true,
        state: { message: "회원가입이 완료되었습니다. 로그인해 주세요." },
      });
    } catch (error) {
      const apiFieldErrors = getApiFieldErrors(error);
      if (apiFieldErrors.length > 0) {
        const nextFieldErrors: SignupFieldErrors = {};
        for (const item of apiFieldErrors) {
          if (item.field === "email" || item.field === "password") {
            nextFieldErrors[item.field] = item.message;
          }
        }
        setFieldErrors(nextFieldErrors);
        setGlobalErrorMessage(null);
      } else {
        setGlobalErrorMessage(getApiErrorMessage(error, "회원가입 처리 중 오류가 발생했습니다."));
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const passwordHelperText = fieldErrors.password ? undefined : "8자 이상 100자 이하, 영문/숫자/특수문자 사용";

  return (
    <main className="app-shell flex items-center justify-center">
      <Card
        className="w-full max-w-md"
        title="회원가입"
        description="회원가입 후 로그인하면 좌석 예매를 시작할 수 있습니다."
      >
        <form className="space-y-2" onSubmit={onSubmit}>
          <FormField label="이메일" htmlFor="email" error={fieldErrors.email}>
            <Input
              id="email"
              type="email"
              value={form.email}
              onChange={(event) => onChange("email", event.target.value)}
              autoComplete="email"
              placeholder="user1@test.com"
              hasError={Boolean(fieldErrors.email)}
            />
          </FormField>

          <FormField
            label="비밀번호"
            htmlFor="password"
            error={fieldErrors.password}
            helperText={passwordHelperText}
          >
            <Input
              id="password"
              type="password"
              value={form.password}
              onChange={(event) => onChange("password", event.target.value)}
              autoComplete="new-password"
              placeholder="Passw0rd!"
              hasError={Boolean(fieldErrors.password)}
            />
          </FormField>

          {globalErrorMessage ? <p className="text-xs text-red-600">{globalErrorMessage}</p> : null}

          <Button type="submit" className="mt-2 w-full" disabled={isSubmitting}>
            {isSubmitting ? "가입 중..." : "회원가입"}
          </Button>
        </form>

        <p className="mt-4 text-center text-sm text-ink-700">
          이미 계정이 있나요?{" "}
          <Link to="/login" className="font-medium text-brand-700 underline underline-offset-2">
            로그인
          </Link>
        </p>
      </Card>
    </main>
  );
}
