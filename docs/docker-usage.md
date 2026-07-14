# Docker 실행 가이드

`ticket-war`를 Docker 중심으로 실행하는 방법을 정리한 문서입니다.

이미지 빌드, 레지스트리 push, 인프라 담당자 인수인계가 목적이면 먼저 [인프라 이미지 전달 및 테스트 배포 가이드](infra-image-handoff.md)를 참고하세요.

인프라 담당자의 원격 이미지 통합 테스트는 `docker-compose.yml`과 `compose.ecr.env`를 공식 실행점으로 사용합니다. PowerShell 환경에서는 `.\scripts\infra\stack.ps1 up` 한 명령으로 설정 검증, 이미지 pull, 기동과 상태 확인을 수행할 수 있습니다.

## 개요

기본 서비스:
- `gateway` (로컬 단일 진입점): `http://localhost:18080`
- `frontend` (Nginx 정적 서빙): `http://localhost:5173`
- `backend` (Spring Boot): `http://localhost:8080`
- `notification-service` (Spring Boot): `http://localhost:18081`
- `reporting-service` (Spring Boot): `http://localhost:18082`
- `payment-service` (Spring Boot): `http://localhost:18083`
- `reservation-service` (Spring Boot): `http://localhost:18084`
- `ticket-service` (Spring Boot): `http://localhost:18085`
- `postgres`: `localhost:5432`
- `redis`: `localhost:6379`

MSA 서비스 포트 계약:
- `gateway`: `127.0.0.1:18080` (frontend/API/WebSocket/internal API 로컬 통합 진입점)
- `notification-service`: `18081` (독립 서비스 시작)
- `reporting-service`: `18082` (독립 서비스 시작)
- `payment-service`: `18083` (독립 서비스 시작)
- `reservation-service`: `18084` (독립 서비스 시작)
- `ticket-service`: `18085` (독립 서비스 시작)

Compose 파일 역할:
- `docker-compose.yml`: 공통 실행 정의(이미지 실행/인프라 포함)
- `docker-compose.local.yml`: 로컬 소스 빌드 오버레이(frontend/backend에 `build` 추가)
- `gateway/nginx.conf`: 로컬 gateway reverse proxy route 계약

MSA 로컬 실행 기준은 `docs/msa-local-docker-compose-v1.md`에 별도로 정리합니다.

## 환경변수 파일 역할

- `compose.local.env`: Docker 로컬 실행용 실제 파일
- `compose.local.env.example`: Docker 로컬 실행용 템플릿
- `compose.ecr.env`: 원격 이미지(ECR) + 로컬 인프라 실행용 실제 파일(로컬 생성, gitignore)
- `compose.ecr.env.example`: 원격 이미지(ECR) + 로컬 인프라 실행용 템플릿
- `backend/.env`: 백엔드 로컬 직접 실행용
- `frontend/.env`: 프론트 로컬 직접 실행용

주의:
- Docker 모드에서는 `DB_HOST=postgres`, `REDIS_HOST=redis` 사용
- 로컬 직접 실행에서는 `DB_HOST=localhost`, `REDIS_HOST=localhost` 사용
- Notification 내부 운영 API(`/internal/notifications/**`)는 `NOTIFICATION_INTERNAL_API_TOKEN`을 설정하면 `X-Internal-Service-Token` 헤더가 필요합니다. 로컬 개발에서는 비워둘 수 있지만 원격 이미지 실행에서는 값을 넣는 것을 권장합니다.
- Reporting 내부 운영 API(`/internal/reports/**`)는 `REPORTING_INTERNAL_API_TOKEN`을 설정하면 `X-Internal-Service-Token` 헤더가 필요합니다. 로컬 개발에서는 비워둘 수 있지만 원격 이미지 실행에서는 값을 넣는 것을 권장합니다.
- Payment 내부 운영 API(`/internal/payments/**`)는 `PAYMENT_INTERNAL_API_TOKEN`을 설정하면 `X-Internal-Service-Token` 헤더가 필요합니다. 로컬 개발에서는 비워둘 수 있지만 원격 이미지 실행에서는 값을 넣는 것을 권장합니다.
- Reservation 내부 운영 API(`/internal/reservations/**`)는 `RESERVATION_INTERNAL_API_TOKEN`을 설정하면 `X-Internal-Service-Token` 헤더가 필요합니다. 로컬 개발에서는 비워둘 수 있지만 원격 이미지 실행에서는 값을 넣는 것을 권장합니다.
- Ticket 내부 운영 API(`/internal/tickets/**`)는 `TICKET_INTERNAL_API_TOKEN`을 설정하면 `X-Internal-Service-Token` 헤더가 필요합니다. 로컬 개발에서는 비워둘 수 있지만 원격 이미지 실행에서는 값을 넣는 것을 권장합니다.
- Gateway는 기본적으로 `GATEWAY_BIND_ADDRESS=127.0.0.1`에만 바인딩합니다. `/internal/**` route도 포함하므로 로컬 외 환경에 노출하지 마세요.

## 사전 준비

1. Docker Desktop 실행
2. 프로젝트 루트에서 명령 실행
3. 필요 시 `.example` 파일을 복사해 실제 env 파일 생성

```bash
# Linux/macOS
cp compose.local.env.example compose.local.env
cp compose.ecr.env.example compose.ecr.env

# Windows PowerShell
Copy-Item compose.local.env.example compose.local.env
Copy-Item compose.ecr.env.example compose.ecr.env
```

## 실행 모드

### 1) 로컬 소스로 전체 실행 (개발 기본)

frontend/backend를 현재 소스로 빌드해서 컨테이너 실행합니다.

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

Compose 설정만 먼저 검증:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml config --quiet
```

상태/로그:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml ps
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml logs -f
```

중지/정리:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down
```

### 2) 인프라만 Docker 실행 (postgres, redis)

백엔드/프론트는 IDE/터미널에서 직접 띄우고, DB/Redis만 컨테이너로 사용하는 모드입니다.

```bash
docker compose --env-file compose.local.env -f docker-compose.yml up -d postgres redis
```

인프라 로그:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml logs -f postgres redis
```

인프라 중지:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml stop postgres redis
```

### 3) 원격 이미지(ECR) + 로컬 인프라 실행

`compose.ecr.env.example`을 복사해 실제 이미지 값을 넣고 실행합니다.
이 모드는 backend/frontend와 5개 MSA 서비스의 원격 이미지를 사용하고, PostgreSQL/Redis/Kafka는 로컬 Compose 컨테이너를 사용합니다.
외부 RDS/Redis를 붙이는 운영 유사 실행은 별도 override 또는 인프라 작업 범위로 분리합니다.

```bash
# Linux/macOS
cp compose.ecr.env.example compose.ecr.env

# Windows PowerShell
Copy-Item compose.ecr.env.example compose.ecr.env
```

```bash
docker compose --env-file compose.ecr.env -f docker-compose.yml up -d
```

상태/로그:

```bash
docker compose --env-file compose.ecr.env -f docker-compose.yml ps
docker compose --env-file compose.ecr.env -f docker-compose.yml logs -f
```

중지:

```bash
docker compose --env-file compose.ecr.env -f docker-compose.yml down
```

## Makefile 사용 (선택)

긴 명령어 대신 `Makefile` 타겟을 사용할 수 있습니다.

```bash
make up
make ps
make logs
make down
```

인프라만:

```bash
make infra-up
make infra-logs
make infra-down
```

ECR 이미지 + 로컬 인프라:

```bash
make ecr-up
make ecr-logs
make ecr-down
```

Windows에서 `make` 명령이 없다면 위의 `docker compose ...` 명령을 그대로 사용하세요.

Compose 설정과 MSA 로컬 실행 계약 검증:

```bash
make compose-config
make msa-local-check
```

MSA 서비스 품질과 Shared DB 소유권 계약 검증:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa/check-msa-service-quality.ps1
powershell -ExecutionPolicy Bypass -File scripts/msa/check-shared-db-ownership.ps1
```

컨테이너 실행 상태까지 검증:

```bash
make msa-local-running-check
```

PowerShell에서 직접 실행:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1
powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -CheckRunning
```

## 접속 확인

- 프론트: `http://localhost:5173`
- Gateway: `http://localhost:18080`
- Gateway Health: `http://localhost:18080/health`
- 백엔드 Swagger: `http://localhost:8080/swagger-ui/index.html`
- 백엔드 Health: `http://localhost:8080/api/v1/health`
- Notification Health: `http://localhost:18081/api/v1/health`
- Reporting Health: `http://localhost:18082/api/v1/health`
- Payment Health: `http://localhost:18083/api/v1/health`
- Reservation Health: `http://localhost:18084/api/v1/health`
- Ticket Health: `http://localhost:18085/api/v1/health`

## 볼륨/데이터 초기화

컨테이너만 정리:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down
```

볼륨까지 삭제(데이터 초기화):

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down -v
```

## 자주 만나는 이슈

### 1) 포트 충돌 (8080, 5173, 5432, 6379)

증상:
- `bind: Only one usage of each socket address ...`

해결:
1. 해당 포트 사용 중인 프로세스 종료
2. 또는 `docker-compose.yml` 포트 매핑 변경

### 2) Docker 데몬 미실행

증상:
- `failed to connect to the docker API ... dockerDesktopLinuxEngine`

해결:
1. Docker Desktop 실행
2. 잠시 후 명령 재시도

### 3) CORS 오류

원인:
1. `CORS_ALLOWED_ORIGINS` 값과 실제 프론트 Origin 불일치
2. 프론트 URL/백엔드 URL 설정 불일치

해결:
1. `compose.local.env` 또는 `compose.ecr.env`의 `CORS_ALLOWED_ORIGINS` 수정
2. 프론트 `VITE_API_BASE_URL`, `VITE_WS_BASE_URL` 재확인
3. 컨테이너 재기동

### 4) DB 접속 실패

원인:
1. Docker 모드인데 `DB_HOST=localhost`로 설정
2. 로컬 직접 실행인데 `DB_HOST=postgres`로 설정

해결:
1. Docker 모드: `DB_HOST=postgres`
2. 로컬 직접 실행: `DB_HOST=localhost`

## 운영 검증/시뮬레이션 데이터

로컬에서 예매 완료, 환불, 티켓 선물, 취소표 offer, 특수 예매 채널, 감사로그를 한 번에 확인하려면 다음 문서를 참고합니다.

- `docs/ops-validation-simulation-v1.md`

빠른 실행 예시는 다음과 같습니다.

```powershell
.\scripts\ops-simulation\seed-local-simulation.ps1
.\scripts\ops-simulation\smoke-check.ps1
```
