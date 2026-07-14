# Ticket War

실시간 야구장 좌석 예매를 다루는 웹 애플리케이션입니다. React 프론트엔드, Spring Boot 백엔드, 도메인별 MSA 서비스, Nginx 게이트웨이와 로컬 인프라(PostgreSQL, Redis, Kafka)를 Docker Compose로 함께 실행할 수 있습니다.

## 현재 구성

| 구성 요소 | 역할 | 로컬 포트 |
| --- | --- | ---: |
| `gateway` | 프론트/API/WebSocket 통합 진입점 | `18080` |
| `frontend` | React 정적 웹 | `5173` |
| `backend` | 기존 통합 API 및 사용자 디렉터리 | `8080` |
| `notification-service` | 알림 | `18081` |
| `reporting-service` | 운영 리포트/조회 | `18082` |
| `payment-service` | 결제 | `18083` |
| `reservation-service` | 좌석 선점/예매 | `18084` |
| `ticket-service` | 티켓 | `18085` |
| `postgres`, `redis`, `kafka` | 로컬 공용 인프라 | `5432`, `6379`, `9092` |

현재 로컬 기준 진입점은 `http://localhost:18080`입니다. 개별 서비스 포트는 진단과 개발 편의를 위한 것이며, 외부 공개 경로로 간주하지 않습니다.

## 가장 빠른 실행

필수 도구는 Git과 Docker Desktop(Docker Compose v2 포함)입니다.

```powershell
Copy-Item compose.local.env.example compose.local.env
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml config --quiet
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml ps
```

기동 후 다음 주소를 확인합니다.

- 애플리케이션: `http://localhost:18080`
- Gateway health: `http://localhost:18080/health`
- Backend health: `http://localhost:8080/api/v1/health`
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`

로그와 종료 명령은 다음과 같습니다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml logs -f
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down
```

데이터까지 초기화할 때만 마지막 명령에 `-v`를 추가합니다. 이 옵션은 PostgreSQL과 Redis 볼륨을 삭제합니다.

## 필요한 부분만 실행

DB와 Redis만 Docker로 실행하고 애플리케이션은 IDE에서 실행할 수 있습니다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml up -d postgres redis
```

백엔드 직접 실행:

```powershell
Set-Location backend
Copy-Item .env.example .env
.\gradlew.bat bootRun --args="--spring.profiles.active=local"
```

프론트엔드 직접 실행:

```powershell
Set-Location frontend
Copy-Item .env.example .env
npm ci
npm run dev
```

## 인프라 테스트 및 이미지 전달

인프라 담당자의 원격 이미지 통합 테스트는 `docker-compose.yml`을 기준으로 합니다.

이미지 설정, 환경 변수, 실행, healthcheck와 롤백 방법은 [인프라 이미지 전달 및 테스트 배포 가이드](docs/infra-image-handoff.md)를 참고하세요. 로컬 Docker 실행과 문제 해결은 [Docker 실행 가이드](docs/docker-usage.md)에 정리되어 있습니다.

## 환경 파일 원칙

| 파일 | 용도 | Git 커밋 |
| --- | --- | --- |
| `compose.local.env.example` | 로컬 Compose 템플릿 | 가능 |
| `compose.local.env` | 로컬 Compose 실제 값 | 금지 |
| `compose.ecr.env.example` | 원격 이미지 실행 템플릿 | 가능 |
| `compose.ecr.env` | 원격 이미지와 실제 설정 | 금지 |
| `backend/.env`, `frontend/.env` | 애플리케이션 직접 실행 | 금지 |

`.example`의 기본 비밀번호와 `change-this-*` 값은 개발 편의용입니다. 공유 테스트 또는 운영 환경에서는 Secret Manager 등으로 별도 주입하고 저장소나 이미지에 포함하지 않습니다.

## 품질 검증

PR CI는 백엔드/프론트엔드 검사, MSA 서비스 테스트와 Docker 빌드, API·운영 계약 검사, 시크릿 스캔을 수행합니다. 로컬의 대표 명령은 다음과 같습니다.

```powershell
.\backend\gradlew.bat -p backend spotlessCheck spotbugsMain test jacocoTestCoverageVerification
Set-Location frontend
npm ci
npm run lint
npm run typecheck
npm run test:coverage
npm run build
```

Compose 및 MSA 로컬 계약 확인:

```powershell
docker compose --env-file compose.local.env.example -f docker-compose.yml -f docker-compose.local.yml config --quiet
powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1 -EnvFile compose.local.env.example
```

## 주요 문서

- [인프라 이미지 전달 및 테스트 배포](docs/infra-image-handoff.md)
- [Docker 실행 및 문제 해결](docs/docker-usage.md)
- [MSA 로컬 Compose 구성](docs/msa-local-docker-compose-v1.md)
- [도메인/API 계약](docs/domain-contract-v1.md)
- [프론트엔드 런타임 최소 계약](docs/frontend-runtime-minimum.md)
- [운영 체크리스트](docs/open-operations-checklist-v1.md)
- [수동 복구 Runbook](docs/ops-manual-recovery-v1.md)
- [기여 가이드](CONTRIBUTING.md)
