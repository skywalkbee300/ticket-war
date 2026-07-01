import { z } from "zod";

export const loginFormSchema = z.object({
  email: z
    .string()
    .trim()
    .min(1, "이메일을 입력해 주세요.")
    .email("올바른 이메일 형식을 입력해 주세요."),
  password: z.string().min(1, "비밀번호를 입력해 주세요."),
});

export const signupFormSchema = z.object({
  email: z
    .string()
    .trim()
    .min(1, "이메일을 입력해 주세요.")
    .email("올바른 이메일 형식을 입력해 주세요."),
  password: z
    .string()
    .min(8, "비밀번호는 8자 이상 100자 이하이어야 합니다.")
    .max(100, "비밀번호는 8자 이상 100자 이하이어야 합니다."),
  termsAgreed: z.boolean().refine((value) => value, {
    message: "서비스 이용약관에 동의해 주세요.",
  }),
  privacyPolicyAgreed: z.boolean().refine((value) => value, {
    message: "개인정보 처리방침에 동의해 주세요.",
  }),
  marketingAgreed: z.boolean(),
});

export type LoginFormValues = z.infer<typeof loginFormSchema>;
export type SignupFormValues = z.infer<typeof signupFormSchema>;
