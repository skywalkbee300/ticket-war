# Production integration readiness v1

The repository contains executable integration boundaries for live payment checkout, SMTP email,
and hCaptcha/reCAPTCHA. Real credentials are deliberately not committed.

## Validate deployment configuration

Create a private env file from `ops/production-integrations.env.example`, replace every placeholder,
and run:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-production-integrations.ps1 -EnvFile C:\secure\ticket-war-production.env
```

The check rejects sandbox payment, non-HTTPS checkout URLs, incomplete SMTP authentication/TLS
settings, a frontend/backend CAPTCHA flag mismatch, and a CAPTCHA provider/verification URL mismatch.
The backend also rejects unsafe checkout configuration whenever the `prod` profile is active, even
if `local` or `test` is accidentally enabled at the same time.

## Manual evidence still required

- Complete one low-value payment and refund with the contracted PG sandbox or production test mode.
- Confirm the provider webhook signature and replay rejection in provider logs.
- Deliver one email to each supported mailbox family and inspect spam/bounce handling.
- Complete and expire one CAPTCHA challenge from the public production origin.

Store screenshots, provider transaction IDs, timestamps, and trace IDs in the release evidence;
never store credentials or full customer data.
