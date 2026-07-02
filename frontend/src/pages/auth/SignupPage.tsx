import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link, Navigate, useNavigate } from "react-router";
import { signupApi } from "@/features/auth/api/auth-api";
import { signupFormSchema, type SignupFormValues } from "@/features/auth/model/auth-form-schema";
import { useAuth } from "@/features/auth/model";
import { getApiErrorMessage, getApiFieldErrors } from "@/shared/api";
import { Button, Card, FormField, Input } from "@/shared/ui";

export function SignupPage() {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();

  const {
    register,
    setError,
    clearErrors,
    formState: { errors, isSubmitting },
    handleSubmit,
  } = useForm<SignupFormValues>({
    resolver: zodResolver(signupFormSchema),
    defaultValues: {
      email: "",
      password: "",
      termsAgreed: false,
      privacyPolicyAgreed: false,
      marketingAgreed: false,
    },
  });

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  const onValidSubmit = async (values: SignupFormValues) => {
    clearErrors("root.serverError");

    try {
      await signupApi(values);
      navigate("/login", {
        replace: true,
        state: { message: "회원가입이 완료되었습니다. 로그인해 주세요." },
      });
    } catch (error) {
      const apiFieldErrors = getApiFieldErrors(error);
      if (apiFieldErrors.length > 0) {
        for (const item of apiFieldErrors) {
          if (item.field === "email" || item.field === "password") {
            setError(item.field, { type: "server", message: item.message });
          }
        }
        return;
      }

      setError("root.serverError", {
        type: "server",
        message: getApiErrorMessage(error, "회원가입 처리 중 오류가 발생했습니다."),
      });
    }
  };

  const onInvalidSubmit = () => {
    clearErrors("root.serverError");
  };

  const passwordHelperText = errors.password ? undefined : "8자 이상 100자 이하, 영문/숫자/특수문자 사용";

  return (
    <main className="app-shell flex items-center justify-center">
      <Card
        className="w-full max-w-md"
        title="회원가입"
        description="회원가입 후 로그인하면 좌석 예매를 시작할 수 있습니다."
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

          <FormField
            label="비밀번호"
            htmlFor="password"
            error={errors.password?.message}
            helperText={passwordHelperText}
          >
            <Input
              id="password"
              type="password"
              autoComplete="new-password"
              placeholder="Passw0rd!"
              hasError={Boolean(errors.password)}
              {...register("password")}
            />
          </FormField>

          <div className="space-y-3 rounded-2xl border border-line-200 bg-slate-50 p-4 text-sm text-ink-800">
            <label className="flex items-start gap-2">
              <input type="checkbox" className="mt-1" {...register("termsAgreed")} />
              <span>
                <span className="font-semibold">서비스 이용약관 동의</span>
                <span className="ml-1 text-xs text-red-600">(필수)</span>
                <span className="block text-xs text-ink-600">
                  예매 서비스 이용 조건과 책임 범위에 동의합니다.
                </span>
              </span>
            </label>
            {errors.termsAgreed?.message ? (
              <p className="text-xs text-red-600">{errors.termsAgreed.message}</p>
            ) : null}

            <label className="flex items-start gap-2">
              <input type="checkbox" className="mt-1" {...register("privacyPolicyAgreed")} />
              <span>
                <span className="font-semibold">개인정보 처리방침 동의</span>
                <span className="ml-1 text-xs text-red-600">(필수)</span>
                <span className="block text-xs text-ink-600">
                  예매, 결제, 티켓 발권에 필요한 개인정보 처리 기준에 동의합니다.
                </span>
              </span>
            </label>
            {errors.privacyPolicyAgreed?.message ? (
              <p className="text-xs text-red-600">{errors.privacyPolicyAgreed.message}</p>
            ) : null}

            <label className="flex items-start gap-2">
              <input type="checkbox" className="mt-1" {...register("marketingAgreed")} />
              <span>
                <span className="font-semibold">마케팅 정보 수신 동의</span>
                <span className="ml-1 text-xs text-ink-500">(선택)</span>
                <span className="block text-xs text-ink-600">
                  혜택, 이벤트, 취소표 안내 등 선택 알림을 받을 수 있습니다.
                </span>
              </span>
            </label>
          </div>

          {errors.root?.serverError?.message ? (
            <p className="text-xs text-red-600">{errors.root.serverError.message}</p>
          ) : null}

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
