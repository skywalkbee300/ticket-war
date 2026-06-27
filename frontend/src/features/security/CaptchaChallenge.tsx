import { useEffect, useMemo, useRef, useState } from "react";

declare global {
  interface Window {
    hcaptcha?: {
      render: (
        container: HTMLElement,
        options: {
          sitekey: string;
          callback: (token: string) => void;
          "expired-callback": () => void;
          "error-callback": () => void;
        }
      ) => string | number;
      reset: (widgetId?: string | number) => void;
    };
    grecaptcha?: {
      render: (
        container: HTMLElement,
        options: {
          sitekey: string;
          callback: (token: string) => void;
          "expired-callback": () => void;
          "error-callback": () => void;
        }
      ) => string | number;
      reset: (widgetId?: string | number) => void;
    };
  }
}

type CaptchaProvider = "hcaptcha" | "recaptcha";

interface CaptchaChallengeProps {
  value: string;
  onChange: (value: string) => void;
}

const provider = (import.meta.env.VITE_CAPTCHA_PROVIDER ?? "hcaptcha") as CaptchaProvider;
const siteKey = import.meta.env.VITE_CAPTCHA_SITE_KEY ?? "";
const captchaEnabled = import.meta.env.VITE_CAPTCHA_ENABLED === "true";

function getScriptUrl(captchaProvider: CaptchaProvider): string {
  return captchaProvider === "recaptcha"
    ? "https://www.google.com/recaptcha/api.js?render=explicit"
    : "https://js.hcaptcha.com/1/api.js?render=explicit";
}

function getGlobalRenderer(captchaProvider: CaptchaProvider) {
  return captchaProvider === "recaptcha" ? window.grecaptcha : window.hcaptcha;
}

export function CaptchaChallenge({ onChange }: CaptchaChallengeProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const widgetIdRef = useRef<string | number | null>(null);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const hasSiteKey = captchaEnabled && siteKey.trim().length > 0;
  const providerLabel = useMemo(() => (provider === "recaptcha" ? "reCAPTCHA" : "hCaptcha"), []);

  useEffect(() => {
    if (!hasSiteKey || !containerRef.current || widgetIdRef.current !== null) {
      return;
    }

    const scriptUrl = getScriptUrl(provider);
    const renderWidget = () => {
      const renderer = getGlobalRenderer(provider);
      if (!renderer || !containerRef.current || widgetIdRef.current !== null) {
        return;
      }
      widgetIdRef.current = renderer.render(containerRef.current, {
        sitekey: siteKey,
        callback: (token: string) => {
          onChange(token);
          setStatusMessage(`${providerLabel} 인증이 완료되었습니다.`);
        },
        "expired-callback": () => {
          onChange("");
          setStatusMessage(`${providerLabel} 인증이 만료되었습니다. 다시 인증해 주세요.`);
        },
        "error-callback": () => {
          onChange("");
          setStatusMessage(`${providerLabel} 인증 중 오류가 발생했습니다.`);
        },
      });
    };

    const existingScript = document.querySelector<HTMLScriptElement>(
      `script[data-ticket-war-captcha="${provider}"]`
    );
    if (existingScript) {
      renderWidget();
      existingScript.addEventListener("load", renderWidget, { once: true });
      return () => {
        existingScript.removeEventListener("load", renderWidget);
      };
    }

    const script = document.createElement("script");
    script.src = scriptUrl;
    script.async = true;
    script.defer = true;
    script.dataset.ticketWarCaptcha = provider;
    script.addEventListener("load", renderWidget, { once: true });
    document.head.appendChild(script);

    return () => {
      script.removeEventListener("load", renderWidget);
    };
  }, [hasSiteKey, onChange, providerLabel]);

  if (!captchaEnabled) {
    return null;
  }

  if (!hasSiteKey) {
    return (
      <div className="mt-2 max-w-lg">
        <p className="rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
          CAPTCHA가 활성화되어 있지만 site key가 설정되지 않았습니다. 운영 설정을 확인해 주세요.
        </p>
      </div>
    );
  }

  return (
    <div className="mt-2 max-w-lg">
      <p className="mb-1 text-xs font-medium text-ink-700">{providerLabel} 인증</p>
      <div ref={containerRef} className="min-h-20" />
      {statusMessage ? <p className="mt-1 text-xs text-ink-700">{statusMessage}</p> : null}
    </div>
  );
}
