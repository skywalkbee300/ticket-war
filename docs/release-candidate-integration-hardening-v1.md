# 릴리즈 후보 통합 검증 패키지 v1

## 목적

대기열, 좌석 Hold, 결제, 티켓 발권/검표, 환불/취소, 관리자 운영, 정산, 보안/트래픽 방어 기능이 큰 단위로 구현된 상태에서 릴리즈 후보 수준의 통합 검증 기준을 정리한다.

이번 문서는 신규 도메인 기능을 추가하기 위한 설계서가 아니라, 현재 모놀리식 애플리케이션을 실제 서비스 흐름처럼 실행하고 점검하기 위한 기준 문서다.

## 이번 이슈의 범위

**포함**

- 사용자 핵심 플로우 통합 점검
- 관리자 핵심 플로우 통합 점검
- 로컬 실행 환경과 시뮬레이션 seed 점검
- CI 품질 게이트와 커버리지 회귀 방어 점검
- MSA 분리 전 도메인 경계와 후속 리스크 점검
- populated 데이터 기반 MSA DB 전환 리허설
- 실제 브라우저 기반 사용자/관리자 핵심 흐름 검증
- 릴리즈 후보 판정 기준 문서화
- 자동 preflight 스크립트 추가

**제외**

- 신규 사용자 도메인 기능 추가
- 외부 PG/알림/인프라 계약 변경
- 대규모 부하 테스트 인프라 구축
- 실제 MSA 분리
- 운영 배포 자동화 전체 구현

## 빠른 실행

릴리즈 후보 문서, 환경 예시, 시뮬레이션 스크립트, API 계약, MSA 준비 문서가 최소 기준을 유지하는지 확인한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1
```

로컬 백엔드가 실행 중이면 API smoke check까지 함께 실행할 수 있다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1 -RunSmoke
```

로컬에서 전체 품질 게이트를 한 번에 확인하려면 다음 명령을 사용한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-release-candidate.ps1 -RunFullQuality
```

MSA 전환 전에 확인해야 하는 릴리즈 안정화 기준은 `docs/release-hardening-before-msa-v1.md`를 기준으로 함께 점검한다.

## 사용자 핵심 플로우

릴리즈 후보에서는 아래 흐름이 끊기지 않아야 한다.

- 회원가입 또는 로그인
- 대기열 진입
- 좌석 선택방 입장
- 좌석 선택과 Batch Hold
- 결제 진입
- PG 콜백 또는 샌드박스 결제 결과 반영
- 예매 완료 화면
- 내 예매/내 티켓 확인
- 모바일 QR 표시
- 검표
- 취소/환불
- 취소표 offer 또는 알림 확인

### 사용자 체크리스트

- [ ] `sim-user@example.com`으로 로그인할 수 있다.
- [ ] 홈에서 경기 목록을 확인할 수 있다.
- [ ] 좌석 선택 화면 진입 시 대기열/입장 세션 안내가 깨지지 않는다.
- [ ] 좌석 선택, 선택 요약, 결제 진입 CTA가 정상 동작한다.
- [ ] 결제 완료 후 예매 완료 화면 또는 내 예매/내 티켓 이동이 자연스럽다.
- [ ] 내 티켓에서 모바일 QR이 상태별 정책에 맞게 표시된다.
- [ ] 환불/취소 상태가 내 예매와 티켓 상세에 일관되게 표시된다.
- [ ] 알림 페이지에서 결제/환불/경기 변경/취소표 관련 알림을 확인할 수 있다.

## 관리자 핵심 플로우

릴리즈 후보에서는 관리자 역할별 핵심 화면과 권한이 최소한의 운영 흐름을 지원해야 한다.

- 경기 생성/수정
- 좌석/좌석 템플릿 관리
- 가격/권종/쿠폰/멤버십 정책 관리
- 예매 오픈 캘린더 관리
- 공지/배너/긴급 안내 관리
- 관리자 승인 워크플로우
- CSV preview/apply 결과 확인
- 단체/현장/특수 예매 채널 관리
- 결제/환불/정산 리포트 확인
- 고객지원 문의 답변
- 실패 알림/재시도 확인
- 보안 차단/룰 확인
- 운영 감사로그 확인

### 관리자 체크리스트

- [ ] `sim-super@example.com`으로 전체 관리자 메뉴 접근을 확인한다.
- [ ] `sim-auditor@example.com`은 감사로그 조회 중심으로 접근이 제한된다.
- [ ] `sim-gate@example.com`은 검표 화면 접근 권한을 확인한다.
- [ ] `sim-payment@example.com`은 결제/환불/정산 관련 화면 접근을 확인한다.
- [ ] 권한 부족 화면이 403 UX로 표시된다.
- [ ] 운영 변경 작업에 감사로그가 남는다.

## 로컬 실행 환경

### 인프라 실행

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml up -d postgres redis
```

### 백엔드 실행

```powershell
cd backend
.\gradlew.bat bootRun --args="--spring.profiles.active=local"
```

### 프론트엔드 실행

```powershell
cd frontend
npm install
npm run dev
```

### 시뮬레이션 데이터 주입

```powershell
powershell -ExecutionPolicy Bypass -File scripts/ops-simulation/seed-local-simulation.ps1
```

`psql`이 없거나 Docker의 Postgres를 강제로 사용하려면 다음처럼 실행한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/ops-simulation/seed-local-simulation.ps1 -PreferDocker
```

9개 가상 구장 대량 좌석 seed가 migration에 유지되는지는 아래 명령으로 확인한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-virtual-stadium-seat-seed.ps1
```

실제 DB에 반영된 36,756개 가상 좌석의 수량과 키 정합성은 아래 명령으로 확인한다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/release-candidate/check-virtual-stadium-operational-data.ps1
```

### API smoke check

```powershell
powershell -ExecutionPolicy Bypass -File scripts/ops-simulation/smoke-check.ps1
```

## CI 품질 게이트

PR 기준으로 아래 항목이 통과해야 한다.

| 영역 | 기준 |
| --- | --- |
| Backend format | `./gradlew spotlessCheck --no-daemon` |
| Backend static analysis | `./gradlew spotbugsMain --no-daemon` |
| Backend test/coverage | `./gradlew test jacocoTestCoverageVerification -PjacocoMinLineCoverage=0.22 --no-daemon` |
| Frontend lint | `npm run lint` |
| Frontend typecheck | `npm run typecheck` |
| Frontend coverage | `npm run test:coverage` |
| Frontend build | `npm run build` |
| Browser release E2E | `npm run test:browser-e2e` |
| API contract | `scripts/spec/check-api-dto-sync.ps1` |
| MSA readiness | `scripts/spec/check-msa-readiness.ps1` |
| Secret scan | `gitleaks detect --no-git --redact` |

커버리지 회귀 방어 정책은 기준 브랜치보다 라인 커버리지가 낮아지면 실패하도록 유지한다.

## 릴리즈 후보 판정

아래 조건을 만족하면 릴리즈 후보로 볼 수 있다.

- [ ] 사용자 핵심 플로우가 로컬 시뮬레이션 데이터로 재현된다.
- [ ] 관리자 핵심 플로우가 역할별 계정으로 접근 가능하다.
- [ ] 프론트엔드 lint, typecheck, test coverage, build가 통과한다.
- [ ] 백엔드 spotless, spotbugs, test coverage가 통과한다.
- [ ] gitleaks가 통과한다.
- [ ] API DTO sync check가 통과한다.
- [ ] MSA readiness check가 통과한다.
- [ ] `.env.example`과 compose env example에 필요한 런타임 키가 반영되어 있다.
- [ ] 알려진 제한사항이 PR 또는 문서에 남아 있다.
- [ ] populated MSA DB 전환 리허설과 실제 브라우저 E2E 증빙이 남아 있다.

## 알려진 제한사항

- 실제 운영 PG 계약/키와 SMTP 계정은 저장소 밖에서 주입하고 provider 콘솔 증빙을 별도로 남긴다.
- 실제 SMS/카카오/푸시는 provider 계약 전까지 선택 기능이며, 이메일을 기본 실발송 채널로 검증한다.
- WAF/API Gateway/CloudFront 같은 인프라 계층 방어는 이 저장소의 코드 검증 범위 밖이다.
- MSA 서비스/Kafka/gateway/격리 DB 경계는 구현되어 있으며 운영 배포 전 populated backfill 리허설을 통과해야 한다.
- 대규모 부하 검증은 `loadtest/k6` 시나리오로 별도 실행한다.

## MSA 운영 전환 점검

MSA로 넘어가기 전에 다음 항목을 다시 확인한다.

- Reservation, Payment, Ticket, Notification, Pricing, Membership, Reporting 경계가 유지되는지 확인한다.
- Payment에서 Ticket/Reservation/Notification으로 이어지는 직접 호출 지점을 우선적으로 줄인다.
- Notification outbox/inbox와 dedupe key 정책이 실제 재처리에서도 흔들리지 않아야 한다.
- Reporting projection은 원장을 수정하지 않고 독립 DB에서 재구성 가능해야 한다.
- 이벤트 계약은 `docs/msa-event-contracts-v1.json`과 `docs/msa-readiness-v1.md`를 함께 갱신한다.

최종 승인 항목과 사람의 확인이 필요한 외부 연동 증빙은
`docs/release-candidate-final-signoff-v1.md`를 기준으로 관리한다.
