# Release candidate final sign-off v1

This checklist separates executable repository evidence from checks that require contracted external
services or a production-like environment. A release is not approved merely because CI is green.

## Automated evidence

- [ ] `check-release-candidate.ps1 -RunFullQuality` passes.
- [ ] `check-msa-service-quality.ps1 -RunGradle` passes for all five services.
- [ ] `rehearse-populated-cutover.ps1` passes twice-idempotent backfill and gateway smoke.
- [ ] `check-virtual-stadium-operational-data.ps1` validates 36,756 seats.
- [ ] Playwright desktop/mobile release smoke passes with `PLAYWRIGHT_RUN_BOOKING=true`.
- [ ] production integration env passes `check-production-integrations.ps1`.
- [ ] secret scanning and API/MSA contract checks pass in CI.

## Human verification

- [ ] A contracted PG test payment and refund are visible in both provider and internal ledgers.
- [ ] Duplicate/delayed webhook delivery does not duplicate reservation confirmation or ticket issue.
- [ ] SMTP delivery, bounce handling, and sender-domain authentication are confirmed.
- [ ] CAPTCHA succeeds and expires on the public origin when risk-based enforcement is enabled.
- [ ] Desktop and two representative mobile viewport booking flows are visually reviewed.
- [ ] Administrator roles are sampled for allowed and forbidden operations.
- [ ] Backup restore and service rollback are rehearsed against a production-like snapshot.

## Sign-off record

Record release commit, environment, executor, start/end timestamps, result, provider transaction IDs,
trace IDs, rollback decision, and evidence links. Redact tokens, credentials, payment data, phone
numbers, email local-parts, and customer names.

Any failed human verification blocks release or must have an explicitly approved rollback-safe
exception with an owner and expiry date.
