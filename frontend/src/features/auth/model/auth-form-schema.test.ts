import { describe, expect, it } from "vitest";
import { loginFormSchema, signupFormSchema } from "./auth-form-schema";

describe("auth form schema", () => {
  it("accepts valid login input", () => {
    const parsed = loginFormSchema.parse({
      email: " user@test.com ",
      password: "Passw0rd!",
    });

    expect(parsed.email).toBe("user@test.com");
    expect(parsed.password).toBe("Passw0rd!");
  });

  it("rejects invalid login email", () => {
    const result = loginFormSchema.safeParse({
      email: "invalid-email",
      password: "Passw0rd!",
    });

    expect(result.success).toBe(false);
  });

  it("rejects signup password shorter than 8", () => {
    const result = signupFormSchema.safeParse({
      email: "user@test.com",
      password: "short",
      termsAgreed: true,
      privacyPolicyAgreed: true,
      marketingAgreed: false,
    });

    expect(result.success).toBe(false);
  });

  it("accepts valid signup input", () => {
    const result = signupFormSchema.safeParse({
      email: "user@test.com",
      password: "Passw0rd!123",
      termsAgreed: true,
      privacyPolicyAgreed: true,
      marketingAgreed: false,
    });

    expect(result.success).toBe(true);
  });

  it("rejects signup without required agreements", () => {
    const result = signupFormSchema.safeParse({
      email: "user@test.com",
      password: "Passw0rd!123",
      termsAgreed: true,
      privacyPolicyAgreed: false,
      marketingAgreed: false,
    });

    expect(result.success).toBe(false);
  });
});
