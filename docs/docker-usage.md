# Docker 실행 가이드

`ticket-war`를 Docker로 실행하는 방법입니다.

## 구성 서비스

- `frontend` (Nginx 정적 서빙): `http://localhost:5173`
- `backend` (Spring Boot): `http://localhost:8080`
- `postgres` (DB): `localhost:5432`
- `redis` (캐시/토큰 저장소): `localhost:6379`

## 1) 전체 실행

### 로컬 빌드 실행(개발 권장)

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

`compose.local.env`에 로컬 환경변수를 정의해두면 매번 PowerShell 환경변수를 입력할 필요가 없습니다.

```bash
# 파일 편집 후 실행
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

여러 Origin 허용이 필요하면 `compose.local.env`의 `CORS_ALLOWED_ORIGINS`를 쉼표(`,`)로 구분해 수정합니다.

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
```

### 이미지 실행(ECR/원격 이미지)

```bash
# 템플릿 복사
cp compose.ecr.env.example compose.ecr.env

# compose.ecr.env 값 수정 후 실행
docker compose --env-file compose.ecr.env -f docker-compose.yml up -d
```

## 2) 상태/로그 확인

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml ps
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml logs -f

# ECR 모드에서 확인할 때
docker compose --env-file compose.ecr.env -f docker-compose.yml ps
docker compose --env-file compose.ecr.env -f docker-compose.yml logs -f
```

## 3) 접속 확인

- 프론트: `http://localhost:5173`
- 백엔드 Swagger: `http://localhost:8080/swagger-ui/index.html`

## 4) 중지/재시작

중지(컨테이너 유지):

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml stop
```

재시작:

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml start
```

정리(컨테이너/네트워크 삭제):

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down
```

완전 초기화(볼륨 포함):

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml down -v
```

## 자주 만나는 이슈

### 8080 포트 충돌

에러 예시:

`bind: Only one usage of each socket address ...`

원인:
- 로컬에서 이미 8080 포트를 사용 중인 프로세스가 있음

해결:
- 로컬 백엔드(또는 8080 사용 프로세스) 종료 후 재실행
- 또는 `docker-compose.yml`에서 backend 포트를 변경

### Docker 데몬 미실행

에러 예시:

`failed to connect to the docker API ... dockerDesktopLinuxEngine`

해결:
- Docker Desktop 실행 후 다시 시도

### 프론트에서 API 호출 실패(CORS)

원인:
- 백엔드 CORS 미설정
- 허용 Origin과 실제 프론트 Origin 불일치

해결:
- 백엔드에서 `allowCredentials(true)` + 명시 Origin 설정
- 필요 시 `CORS_ALLOWED_ORIGINS` 환경변수 재설정 후 컨테이너 재기동
