# ticket-war

실시간 야구장 좌석 예매 시스템 프로젝트입니다.

## 문서

- [도메인/API 초안](docs/domain-contract-v1.md)
- [트래픽 방어 정책 v1](docs/traffic-defense-v1.md)
- [예매 오픈 정책 v1](docs/booking-policy-v1.md)
- [오픈 안정성 검증 v1](docs/open-stability-validation-v1.md)
- [오픈 안정성 병목 분석 리포트 템플릿](docs/open-stability-bottleneck-report-template.md)
- [운영 수동복구 Runbook v1](docs/ops-manual-recovery-v1.md)
- [오픈 운영 체크리스트 v1](docs/open-operations-checklist-v1.md)
- [보안/운영 거버넌스 v1](docs/security-ops-governance-v1.md)
- [k6 오픈 안정성 검증 가이드](loadtest/k6/README.md)
- [Docker 실행 가이드](docs/docker-usage.md)
- [MSA 로컬 실행 / Docker Compose 정리 v1](docs/msa-local-docker-compose-v1.md)
- [MSA 데이터/라우팅/보안 운영 완성 v1](docs/msa-data-routing-security-ops-v1.md)
- [프론트 런타임 최소 계약](docs/frontend-runtime-minimum.md)
- [커버리지 상향 로드맵](docs/coverage-roadmap.md)
- [릴리즈 후보 통합 검증 v1](docs/release-candidate-integration-hardening-v1.md)
- [기여 가이드](CONTRIBUTING.md)

## CI 품질 게이트

- 백엔드: `spotlessCheck`, `spotbugsMain`, `test`, `jacocoTestCoverageVerification`
- 프론트엔드: `lint`, `typecheck`, `test:coverage`, `build`
- 릴리즈 후보 점검: 문서/환경 예시/API 계약/MSA 준비 기준 preflight
- 보안: `gitleaks` 시크릿 스캔
- 커버리지 단계 상향: 최종 목표는 전체 60%이며 현재 게이트는 백엔드 라인 22%, 프론트 라인/구문 8%(함수 30%, 분기 40%)입니다.
- 커버리지 감소 금지: PR 기준 브랜치 대비 라인 커버리지가 낮아지면 머지를 차단합니다.
- 제외 경로: `config`, `migrations` 계층은 커버리지 계산에서 제외합니다.

## 환경 변수 파일

- Docker Compose 로컬 실행용: `compose.local.env`, `compose.local.env.example`
- 백엔드 로컬 실행용: `backend/.env`, `backend/.env.example`
- 프론트엔드 로컬 실행용: `frontend/.env`, `frontend/.env.example`
- 원격 이미지(ECR) + 로컬 인프라 실행용: `compose.ecr.env`(로컬 생성), `compose.ecr.env.example`

### 파일 역할

1. `compose.local.env`
- `docker compose`로 컨테이너를 띄울 때 사용하는 기준 파일입니다.
- 이 모드에서는 `DB_HOST=postgres`, `REDIS_HOST=redis`처럼 컨테이너 서비스명을 사용합니다.
- 최초 생성 시 `compose.local.env.example`을 복사해 사용합니다.

2. `backend/.env`
- IntelliJ/터미널에서 백엔드를 직접 실행할 때 사용합니다.
- 이 모드에서는 `DB_HOST=localhost`, `REDIS_HOST=localhost`를 사용합니다.
- `backend/src/main/resources/application.yml`에서 `optional:file:.env[.properties]`를 import하도록 설정되어 있습니다.

3. `frontend/.env`
- Vite 개발 서버(`npm run dev`) 실행 시 사용합니다.

## 로컬 실행

### Makefile 사용 (선택)

긴 명령어 대신 `make` 타겟으로 실행할 수 있습니다.

```bash
make up
make ps
make logs
make down
```

인프라(DB/Redis)만 실행:

```bash
make infra-up
make infra-logs
make infra-down
```

Compose 설정과 MSA 로컬 실행 계약 검증:

```bash
make compose-config
make msa-local-check
```

실행 중인 컨테이너 상태까지 확인:

```bash
make msa-local-running-check
```

원격 이미지(ECR) + 로컬 인프라 실행:

```bash
make ecr-up
make ecr-logs
make ecr-down
```

Windows에서 `make` 명령이 없다면 기존 `docker compose ...` 명령을 그대로 사용하면 됩니다.

### 1) Docker로 전체 실행 (권장)

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

Compose 설정만 검증:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml config --quiet
```

MSA 로컬 실행 계약 검증:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/msa-local/check-compose-local.ps1
```

### 2) 상태 확인

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml ps
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml logs -f
```

### 3) 중지

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down
```

### 4) 인프라(DB/Redis)만 Docker로 실행

```bash
docker compose --env-file compose.local.env -f docker-compose.yml up -d postgres redis
```

중지:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml stop postgres redis
```

## 백엔드 직접 실행 (선택)

```bash
cd backend
.\gradlew.bat bootRun --args="--spring.profiles.active=local"
```

## 프론트엔드 직접 실행 (선택)

```bash
cd frontend
npm install
npm run dev
```

## 원격 이미지(ECR) + 로컬 인프라 실행

`compose.ecr.env.example`을 `compose.ecr.env`로 복사해 실제 이미지 값을 입력한 뒤 실행합니다.
이 모드는 ECR 등 원격 이미지로 backend/frontend를 실행하되, PostgreSQL/Redis는 이 Compose 파일의 로컬 컨테이너를 사용합니다.
외부 RDS/Redis를 붙이는 운영 유사 실행은 별도 override 또는 인프라 작업 범위로 분리합니다.

```bash
docker compose --env-file compose.ecr.env -f docker-compose.yml up -d
```
