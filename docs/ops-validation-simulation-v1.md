# 운영 검증/시뮬레이션 패키지 v1

## 목적

로컬 환경에서 예매 운영 시나리오를 빠르게 재현하기 위한 데이터와 검증 절차를 제공합니다.

이 패키지는 Flyway 마이그레이션이 아니라 수동 실행 스크립트입니다. 운영/개발 DB 전체를 초기화하지 않고 `sim_` 접두사 데이터와 `Simulation Bears` 경기 데이터만 삭제 후 재생성합니다.

## 구성 파일

- `scripts/ops-simulation/seed-local-simulation.sql`: 로컬 시뮬레이션 데이터 SQL
- `scripts/ops-simulation/seed-local-simulation.ps1`: Windows PowerShell 실행 래퍼
- `scripts/ops-simulation/smoke-check.ps1`: 백엔드 API 기본 검증 스크립트
- `docs/ops-validation-simulation-v1.md`: 실행/검증 문서

## 빠른 실행

**1. 로컬 인프라 실행**

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml up -d postgres redis
```

**2. 백엔드 실행**

로컬 IDE 또는 Gradle로 백엔드를 `local` 프로필로 실행합니다.

```powershell
cd backend
.\gradlew bootRun
```

**3. 시뮬레이션 데이터 주입**

```powershell
cd C:\Users\son\Desktop\project\ticket-war
.\scripts\ops-simulation\seed-local-simulation.ps1
```

`psql`이 설치되어 있지 않으면 스크립트가 Docker compose의 `postgres` 서비스로 우회합니다.
이때 `compose.local.env`가 없으면 `compose.local.env.example`을 사용합니다.
Docker 우회를 강제하려면 다음처럼 실행합니다.

```powershell
.\scripts\ops-simulation\seed-local-simulation.ps1 -PreferDocker
```

**4. smoke check 실행**

```powershell
.\scripts\ops-simulation\smoke-check.ps1
```

백엔드 URL이 다르면 다음처럼 지정합니다.

```powershell
.\scripts\ops-simulation\smoke-check.ps1 -BaseUrl "http://localhost:8080"
```

## 시뮬레이션 계정

모든 계정의 로컬 전용 비밀번호는 `password`입니다.

| 이메일 | 역할 | 확인 용도 |
| --- | --- | --- |
| `sim-user@example.com` | USER | 일반 예매, 다중 좌석, 환불, 선물 발신, 특수 발권 티켓 확인 |
| `sim-browser@example.com` | USER | 실제 브라우저 좌석 선택/결제/티켓 E2E 전용 |
| `sim-gift-recipient@example.com` | USER | 선물 받은 티켓 확인 |
| `sim-resale-user@example.com` | USER | 취소표 대기/offer 확인 |
| `sim-ops@example.com` | OPS_ADMIN | 강제 해제/운영 조치 시나리오 |
| `sim-policy@example.com` | POLICY_ADMIN | 정책 변경 감사로그 확인 |
| `sim-game@example.com` | GAME_ADMIN | 경기 운영 관리 권한 확인 |
| `sim-seat@example.com` | SEAT_ADMIN | 좌석/템플릿 관리 감사로그 확인 |
| `sim-payment@example.com` | PAYMENT_ADMIN | 결제/환불 운영 권한 확인 |
| `sim-box@example.com` | BOX_OFFICE_ADMIN | 현장 발권 권한 확인 |
| `sim-gate@example.com` | GATE_ADMIN | 검표 권한 확인 |
| `sim-auditor@example.com` | AUDITOR | 운영 감사로그 조회 확인 |
| `sim-super@example.com` | SUPER_ADMIN | 전체 관리자 권한 확인 |

## 생성되는 주요 데이터

| 시나리오 | 데이터 |
| --- | --- |
| 일반 온라인 예매 완료 | `sim_tk_online_1`, `sim_pay_online_1` |
| 다중 좌석 예매 완료 | `sim_tk_multi_1`, `sim_tk_multi_2` |
| 취소/환불 완료 | `sim_tk_refund_1`, `sim_pay_refund_1` |
| 시즌권 발급 | `sim_tk_season_1` |
| 초대권 발급 | `sim_tk_invitation_1` |
| 현장 발권 | `sim_tk_box_1` |
| 단체 예매 발권 | `sim_tk_group_1` |
| 선물 대기 | `sim_tk_gift_pending_1` |
| 선물 수락 완료 | `sim_tk_gift_accepted_1` |
| 검표 완료 | `sim_tk_checkin_1` |
| 운영 보류 좌석 | `SIM-A C-1`, `ADMIN_HELD` |
| 취소표 offer | `sim-resale-user@example.com` 기준 OFFERED 상태 |
| 알림 | 결제 성공, 환불 완료, 경기 변경, 티켓 선물, 취소표 offer |
| 감사로그 | 강제 해제, 정책 변경, 좌석 템플릿 생성 시나리오 |

## 화면 검증 체크리스트

- [ ] `sim-user@example.com` 로그인 후 내 예매에서 온라인/다중 좌석/환불 완료 항목이 보인다.
- [ ] `sim-user@example.com` 로그인 후 내 티켓에서 시즌권/초대권/현장 발권/단체 예매 티켓이 구분되어 보인다.
- [ ] `sim-gift-recipient@example.com` 로그인 후 선물 대기 또는 수락 티켓 상태를 확인할 수 있다.
- [ ] `sim-resale-user@example.com` 로그인 후 취소표 offer 또는 관련 알림을 확인할 수 있다.
- [ ] `sim-auditor@example.com` 로그인 후 운영 감사로그에서 `sim-trace-*` 로그를 확인할 수 있다.
- [ ] `sim-gate@example.com` 계정으로 검표 화면 접근 권한을 확인할 수 있다.
- [ ] `Simulation Bears` 경기 좌석에서 `ADMIN_HELD`, `BOOKED`, `AVAILABLE` 상태가 섞여 보인다.

## API smoke checklist

- [ ] `/api/v1/health` 응답이 정상이다.
- [ ] `/api/v1/games`에 `Simulation Bears` 경기가 포함된다.
- [ ] `/api/v1/auth/login`으로 `sim-user@example.com` 로그인이 가능하다.
- [ ] `/api/v1/tickets`에서 `sim_tk_*` 티켓이 반환된다.
- [ ] `/api/v1/bookings`에서 예매/환불/특수 채널 히스토리가 반환된다.
- [ ] `/api/v1/notifications`에서 시뮬레이션 알림이 반환된다.
- [ ] `/api/v1/admin/audit-logs`에서 `sim-trace-*` 감사로그가 반환된다.

## 문제 해결

**Docker Desktop이 꺼져 있는 경우**

`open //./pipe/dockerDesktopLinuxEngine` 오류가 발생하면 Docker Desktop을 먼저 실행합니다.

**psql이 없는 경우**

`seed-local-simulation.ps1`은 Docker compose fallback을 지원합니다. 이미 Docker compose로 Postgres를 실행 중이라면 `-PreferDocker` 옵션을 사용해도 됩니다.

**계정 로그인이 실패하는 경우**

seed 스크립트를 다시 실행합니다. 기존 `sim-%@example.com` 계정은 삭제 후 재생성됩니다.

**데이터가 너무 많아진 경우**

이 스크립트는 시뮬레이션 데이터만 정리합니다. 로컬 DB 전체를 초기화하려면 Docker 볼륨 삭제가 필요합니다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml down -v
```

## 주의사항

- 이 데이터는 로컬 개발/검증 전용입니다.
- seed 계정 비밀번호와 BCrypt 해시는 운영 환경에서 절대 사용하지 않습니다.
- 운영 DB 또는 공유 개발 DB에서는 실행하지 않는 것을 권장합니다.
