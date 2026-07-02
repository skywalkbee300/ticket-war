# 품질 안정화/E2E 패키지 v2

## 목표

기능이 많아진 상태에서 회귀 버그와 CI 흔들림을 줄이기 위해 시간 의존 테스트, 핵심 예매 플로우, 기본 접근성 점검을 분리 운영한다.

## 테스트 실행 범위

**PR 기본 CI**

- 백엔드 포맷/정적분석/전체 테스트/커버리지
- 프론트 lint/typecheck/전체 단위 테스트/커버리지/build
- API DTO sync 체크
- secret scan

**수동/야간 Quality Stability**

- 백엔드 시간 의존/동시성 핵심 스모크 테스트
- 프론트 핵심 예매 흐름 E2E 스모크
- 프론트 기본 접근성 스모크

## 로컬 실행

**백엔드 집중 테스트**

```powershell
cd backend
.\gradlew test --tests "*PaymentCheckoutServiceTest" --tests "*QueueTokenServiceTest" --tests "*TrafficRateLimitServiceTest" --no-daemon
```

**프론트 E2E 스모크**

```powershell
cd frontend
npm run test:e2e
```

**프론트 접근성 스모크**

```powershell
cd frontend
npm run test:a11y
```

## 현재 자동 점검 기준

**시간 의존성**

- 결제 checkout 토큰 TTL은 고정 `Clock` 기준으로 검증한다.
- 결제 웹훅 timestamp 허용 범위는 고정 `Clock` 기준으로 검증한다.
- 대기열 토큰 TTL/승격/만료는 고정 `Clock` 기준으로 검증한다.
- Rate limit minute bucket은 고정 `Clock` 기준으로 검증한다.

**E2E 스모크**

- 좌석 선택방 입장 후 좌석 2석을 선택하고 Batch Hold를 확정한다.
- 이미 Hold 중인 좌석을 결제 진입으로 넘기고 좌석 선택방 slot 반환을 확인한다.

**접근성 스모크**

- 좌석 버튼이 실제 `button`이고 접근 가능한 이름을 가진다.
- 주요 결제 완료 CTA가 접근 가능한 이름을 가진다.
- 버튼/링크/폼 컨트롤/dialog에 기본 accessible name 누락이 없는지 확인한다.

## 후속 개선 후보

- Playwright 기반 실제 브라우저 E2E 도입
- axe-core 도입 후 WCAG rule 기반 점검 확대
- 좌석맵 keyboard 방향키 탐색 지원
- 결제/환불/티켓 선물/관리자 플로우의 브라우저 E2E 확대
