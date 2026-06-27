import { act, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

describe("CaptchaChallenge", () => {
  afterEach(() => {
    vi.unstubAllEnvs();
    vi.resetModules();
    delete window.hcaptcha;
    delete window.grecaptcha;
    document.head.querySelectorAll("script[data-ticket-war-captcha]").forEach((script) => {
      script.remove();
    });
  });

  it("renders nothing when captcha is disabled", async () => {
    vi.stubEnv("VITE_CAPTCHA_ENABLED", "false");
    vi.stubEnv("VITE_CAPTCHA_SITE_KEY", "");
    const { CaptchaChallenge } = await import("./CaptchaChallenge");
    const onChange = vi.fn();

    const { container } = render(<CaptchaChallenge value="" onChange={onChange} />);

    expect(container.innerHTML).toBe("");
    expect(onChange).not.toHaveBeenCalled();
  });

  it("shows configuration warning when captcha is enabled without site key", async () => {
    vi.stubEnv("VITE_CAPTCHA_ENABLED", "true");
    vi.stubEnv("VITE_CAPTCHA_SITE_KEY", "");
    const { CaptchaChallenge } = await import("./CaptchaChallenge");

    render(<CaptchaChallenge value="" onChange={vi.fn()} />);

    expect(screen.getByText(/site key가 설정되지 않았습니다/)).toBeTruthy();
  });

  it("loads hCaptcha script and reports success/expired/error callbacks", async () => {
    vi.stubEnv("VITE_CAPTCHA_ENABLED", "true");
    vi.stubEnv("VITE_CAPTCHA_PROVIDER", "hcaptcha");
    vi.stubEnv("VITE_CAPTCHA_SITE_KEY", "site-key");
    const { CaptchaChallenge } = await import("./CaptchaChallenge");
    const onChange = vi.fn();
    let callbacks:
      | {
          callback: (token: string) => void;
          "expired-callback": () => void;
          "error-callback": () => void;
        }
      | null = null;

    window.hcaptcha = {
      render: vi.fn((_, options) => {
        callbacks = options;
        return "widget-id";
      }),
      reset: vi.fn(),
    };

    render(<CaptchaChallenge value="" onChange={onChange} />);

    const script = document.head.querySelector<HTMLScriptElement>(
      'script[data-ticket-war-captcha="hcaptcha"]'
    );
    expect(script).toBeTruthy();
    script?.dispatchEvent(new Event("load"));

    await waitFor(() => {
      expect(window.hcaptcha?.render).toHaveBeenCalled();
    });

    act(() => {
      callbacks?.callback("captcha-token");
    });
    expect(onChange).toHaveBeenCalledWith("captcha-token");
    expect(screen.getByText("hCaptcha 인증이 완료되었습니다.")).toBeTruthy();

    act(() => {
      callbacks?.["expired-callback"]();
    });
    expect(onChange).toHaveBeenCalledWith("");
    expect(screen.getByText("hCaptcha 인증이 만료되었습니다. 다시 인증해 주세요.")).toBeTruthy();

    act(() => {
      callbacks?.["error-callback"]();
    });
    expect(screen.getByText("hCaptcha 인증 중 오류가 발생했습니다.")).toBeTruthy();
  });

  it("uses existing reCAPTCHA script when it is already present", async () => {
    vi.stubEnv("VITE_CAPTCHA_ENABLED", "true");
    vi.stubEnv("VITE_CAPTCHA_PROVIDER", "recaptcha");
    vi.stubEnv("VITE_CAPTCHA_SITE_KEY", "site-key");
    const existingScript = document.createElement("script");
    existingScript.dataset.ticketWarCaptcha = "recaptcha";
    document.head.appendChild(existingScript);
    const { CaptchaChallenge } = await import("./CaptchaChallenge");

    window.grecaptcha = {
      render: vi.fn(() => "recaptcha-widget"),
      reset: vi.fn(),
    };

    render(<CaptchaChallenge value="" onChange={vi.fn()} />);
    existingScript.dispatchEvent(new Event("load"));

    await waitFor(() => {
      expect(window.grecaptcha?.render).toHaveBeenCalled();
    });
  });
});
