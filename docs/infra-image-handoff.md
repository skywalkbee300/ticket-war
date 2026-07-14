# 인프라 이미지 전달 및 테스트 배포 가이드

이 문서는 개발자가 만든 Ticket War 이미지를 인프라 담당자가 레지스트리에 올리고 테스트 환경에서 검증할 때 사용하는 인수인계 계약입니다.

## 먼저 합의할 기준

이 저장소는 프론트엔드와 백엔드가 한 컨테이너에 들어가는 구조가 아닙니다. Dockerfile 하나는 서비스 하나의 이미지를 만듭니다. 전체 시스템 실행 단위는 `docker-compose.yml`이며, 로컬 소스 빌드 정의는 `docker-compose.local.yml`에 있습니다.

따라서 Dockerfile만 메신저로 전달하지 않습니다. 인프라 담당자는 같은 Git 커밋을 checkout하거나, 개발자가 CI에서 빌드해 레지스트리에 올린 이미지 주소와 digest를 받아야 합니다.

## 공식 단일 실행점

인프라 담당자의 공식 기준은 다음 조합입니다.

- 실행 정의: `docker-compose.yml`
- 환경 계약: `compose.ecr.env.example`
- 실제 환경 파일: `compose.ecr.env`(Git 커밋 금지)
- 실행 도구: `scripts/infra/stack.ps1`

이 단일 실행점은 하나의 컨테이너가 아닙니다. 각 서비스는 별도의 이미지, 프로세스, healthcheck와 재시작 주기를 유지합니다. 특정 서비스가 종료돼도 `--abort-on-container-exit`를 사용하지 않는 한 다른 컨테이너를 함께 종료하지 않습니다.

최초 준비와 전체 실행:

```powershell
Copy-Item compose.ecr.env.example compose.ecr.env
# compose.ecr.env의 이미지 주소와 secret을 테스트 환경 값으로 변경
.\scripts\infra\stack.ps1 up
```

스크립트의 `up` 동작은 Compose 설정 검증, 이미지·secret preflight, 이미지 pull, 전체 서비스 기동, running/healthy 상태 확인을 순서대로 수행합니다. 예시 ECR 계정, `latest` 태그 또는 `change-*` 기본 secret이 남아 있으면 실제 실행 전에 실패합니다.

```powershell
.\scripts\infra\stack.ps1 config
.\scripts\infra\stack.ps1 check
.\scripts\infra\stack.ps1 ps
.\scripts\infra\stack.ps1 logs -Service payment-service
.\scripts\infra\stack.ps1 restart -Service payment-service
.\scripts\infra\stack.ps1 down
```

볼륨까지 삭제해야 하는 일회성 환경에서만 다음 명령을 사용합니다.

```powershell
.\scripts\infra\stack.ps1 down -RemoveVolumes
```

PowerShell이 없는 환경에서는 동일한 실행 정의를 Docker Compose로 직접 사용합니다.

```bash
docker compose --env-file compose.ecr.env -f docker-compose.yml config --quiet
docker compose --env-file compose.ecr.env -f docker-compose.yml pull
docker compose --env-file compose.ecr.env -f docker-compose.yml up -d
docker compose --env-file compose.ecr.env -f docker-compose.yml ps
```

운영 ECS 또는 Kubernetes 리소스는 이 저장소의 Compose를 그대로 배포하는 대신, 아래의 서비스별 이미지·포트·환경 변수·health 계약을 참고해 인프라 담당자가 독립 배포 단위로 구성합니다.

첫 업로드 테스트 대상으로는 `backend`를 권장합니다.

- Dockerfile: `backend/Dockerfile`
- 빌드 컨텍스트: `backend`
- 컨테이너 포트: `8080`
- health endpoint: `/api/v1/health`
- 필수 의존성: PostgreSQL, Redis
- 로컬 Compose 이미지 변수: `BACKEND_IMAGE`

## 1. 개발자가 먼저 검증할 절차

프로젝트 루트에서 실행합니다.

```powershell
Copy-Item compose.local.env.example compose.local.env
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml config --quiet
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml build backend
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d postgres redis backend
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml ps backend
Invoke-WebRequest http://localhost:8080/api/v1/health
```

HTTP `200`과 healthy 상태를 확인한 뒤 로그를 보관합니다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml logs --no-color backend
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down
```

## 2. 이미지 빌드와 태그 규칙

`latest`만 사용하면 어떤 소스인지 추적하거나 롤백하기 어렵습니다. 커밋 SHA를 불변 태그로 사용하고, 필요하면 `test` 같은 가변 별칭을 추가합니다.

```powershell
$GitSha = (git rev-parse --short=12 HEAD).Trim()
$Registry = "<registry-host>/<project>"
$Image = "${Registry}/backend:${GitSha}"

docker build --pull -f backend/Dockerfile -t $Image backend
docker image inspect $Image
docker push $Image
```

로그인은 사용하는 레지스트리의 표준 방식(ECR, GHCR, Harbor 등)을 따릅니다. 비밀번호나 토큰을 명령 기록, env 예시 파일, Dockerfile에 저장하지 않습니다.

push 후 인프라 담당자에게 다음 값을 전달합니다.

- 전체 이미지 주소: `<registry>/<project>/backend:<git-sha>`
- 원본 Git 커밋 SHA
- `docker inspect --format='{{index .RepoDigests 0}}' <image>`로 확인한 digest
- 검증한 날짜와 health 결과
- 롤백 이미지 주소

## 3. 인프라 담당자의 pull 및 로컬 통합 검증

인프라 담당자는 저장소의 동일 커밋에서 env 템플릿을 복사하고, 원격 이미지만 지정합니다.

```powershell
Copy-Item compose.local.env.example compose.local.env
$env:BACKEND_IMAGE = "<registry-host>/<project>/backend:<git-sha>"

docker pull $env:BACKEND_IMAGE
docker compose --env-file compose.local.env -f docker-compose.yml up -d postgres redis backend
docker compose --env-file compose.local.env -f docker-compose.yml ps backend
Invoke-WebRequest http://localhost:8080/api/v1/health
docker compose --env-file compose.local.env -f docker-compose.yml logs --no-color backend
```

이 절차에서는 `docker-compose.local.yml`을 사용하지 않습니다. 해당 파일에는 로컬 소스를 다시 빌드하는 `build` 설정이 있기 때문입니다.

검증 후 정리합니다.

```powershell
docker compose --env-file compose.local.env -f docker-compose.yml down
Remove-Item Env:BACKEND_IMAGE
```

데이터 보존이 필요하지 않은 일회성 환경에서만 `down -v`를 사용합니다.

## 4. 다른 서비스의 이미지 계약

| 이미지 | Dockerfile | 빌드 컨텍스트 | 컨테이너 포트 | Health |
| --- | --- | --- | ---: | --- |
| backend | `backend/Dockerfile` | `backend` | 8080 | `/api/v1/health` |
| frontend | `frontend/Dockerfile` | `frontend` | 80 | `/` |
| notification | `notification-service/Dockerfile` | 저장소 루트 `.` | 18081 | `/api/v1/health` |
| reporting | `reporting-service/Dockerfile` | 저장소 루트 `.` | 18082 | `/api/v1/health` |
| payment | `payment-service/Dockerfile` | 저장소 루트 `.` | 18083 | `/api/v1/health` |
| reservation | `reservation-service/Dockerfile` | 저장소 루트 `.` | 18084 | `/api/v1/health` |
| ticket | `ticket-service/Dockerfile` | 저장소 루트 `.` | 18085 | `/api/v1/health` |

MSA Dockerfile은 서비스 디렉터리 자체가 아니라 저장소 루트를 빌드 컨텍스트로 사용합니다.

```powershell
docker build -f payment-service/Dockerfile -t <registry>/<project>/payment-service:<git-sha> .
```

프론트엔드의 API와 WebSocket 주소는 런타임 환경 변수가 아니라 이미지 빌드 시 정적 번들에 들어갑니다. 환경별 URL을 build argument로 명시해야 합니다.

```powershell
docker build -f frontend/Dockerfile -t <registry>/<project>/frontend:<git-sha> `
  --build-arg VITE_API_BASE_URL=https://test.example.com `
  --build-arg VITE_WS_BASE_URL=wss://test.example.com/ws `
  --build-arg VITE_API_TIMEOUT_MS=10000 `
  frontend
```

테스트와 운영의 공개 URL이 다르면 프론트 이미지를 환경별로 따로 빌드하거나, 추후 런타임 설정 주입 구조로 변경해야 합니다.

## 5. 전체 원격 이미지 통합 테스트

모든 서비스 이미지를 레지스트리에 올린 뒤에는 `compose.ecr.env.example`을 복사해 각 `*_IMAGE` 값을 불변 태그로 바꿉니다. 파일 이름은 ECR이지만 Docker가 접근 가능한 다른 레지스트리 이미지도 사용할 수 있습니다.

```powershell
Copy-Item compose.ecr.env.example compose.ecr.env
docker compose --env-file compose.ecr.env -f docker-compose.yml config --quiet
docker compose --env-file compose.ecr.env -f docker-compose.yml pull
docker compose --env-file compose.ecr.env -f docker-compose.yml up -d
docker compose --env-file compose.ecr.env -f docker-compose.yml ps
Invoke-WebRequest http://localhost:18080/health
```

`compose.ecr.env`에는 실제 시크릿을 평문으로 장기 보관하지 않습니다. 공유 테스트 환경에서는 배포 플랫폼의 Secret/Parameter Store로 값을 주입합니다.

## 6. 테스트 환경 배포 전 체크리스트

- 이미지 태그가 `latest`가 아닌 Git SHA 또는 릴리스 버전인가
- 전달한 Git SHA와 이미지 빌드 소스가 같은가
- 레지스트리 push 후 digest를 기록했는가
- CPU 아키텍처와 배포 노드 아키텍처가 호환되는가
- DB/Redis/Kafka 주소에 컨테이너 내부의 `localhost`를 사용하지 않았는가
- 기본 비밀번호와 `change-this-*` 시크릿을 교체했는가
- 내부 서비스 토큰을 Secret Store로 주입했는가
- 외부에는 Gateway만 공개하고 내부 API/DB/Redis/Kafka 포트를 차단했는가
- readiness/health 검사에 해당 서비스의 health endpoint를 사용했는가
- DB migration 전 백업과 롤백 절차를 정했는가
- 이전 정상 이미지 주소를 즉시 롤백할 수 있는가

현재 Compose는 로컬 개발 기준입니다. 운영 배포에는 TLS, 외부 Secret 관리, 영속 볼륨/백업, 리소스 제한, 관측성, 다중 인스턴스, 네트워크 정책을 배포 플랫폼에서 별도로 정의해야 합니다.

## 인프라 담당자에게 보낼 요청문 예시

```text
Ticket War backend 이미지의 테스트 레지스트리 업로드와 기동 검증을 부탁드립니다.

- 소스: <repository-url>
- Git commit: <full-commit-sha>
- Dockerfile: backend/Dockerfile
- Build context: backend
- Target image: <registry>/<project>/backend:<short-commit-sha>
- Container port: 8080
- Health check: GET /api/v1/health (HTTP 200)
- Dependencies: PostgreSQL, Redis
- Runtime env contract: compose.local.env.example 및 docker-compose.yml의 backend 항목
- Test command/reference: docs/infra-image-handoff.md 3절
- Rollback image: <previous-known-good-image>

push가 끝나면 이미지 digest, 취약점 스캔 결과, 테스트 환경 URL과 health 결과를 공유 부탁드립니다.
실제 시크릿은 저장소나 메신저가 아니라 합의한 Secret Store로 전달하겠습니다.
```
