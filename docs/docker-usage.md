# Docker 실행 가이드

`ticket-war`를 Docker로 실행하는 방법입니다.

## 구성 서비스

- `frontend` (Nginx 정적 서빙): `http://localhost:5173`
- `backend` (Spring Boot): `http://localhost:8080`
- `postgres` (DB): `localhost:5432`
- `redis` (캐시/토큰 저장소): `localhost:6379`

## 1) 전체 실행

```bash
docker compose up -d --build
```

필요 시 CORS 허용 Origin을 환경변수로 지정할 수 있습니다.

```bash
# PowerShell 예시
$env:CORS_ALLOWED_ORIGINS="http://localhost:5173"
docker compose up -d --build
```

여러 Origin 허용이 필요하면 쉼표(`,`)로 구분해 설정합니다.

```bash
$env:CORS_ALLOWED_ORIGINS="http://localhost:5173,https://your-domain.com"
docker compose up -d --build
```

## 2) 상태/로그 확인

```bash
docker compose ps
docker compose logs -f backend
docker compose logs -f frontend
docker compose logs -f postgres
docker compose logs -f redis
```

## 3) 접속 확인

- 프론트: `http://localhost:5173`
- 백엔드 Swagger: `http://localhost:8080/swagger-ui/index.html`

## 4) 중지/재시작

중지(컨테이너 유지):

```bash
docker compose stop
```

재시작:

```bash
docker compose start
```

정리(컨테이너/네트워크 삭제):

```bash
docker compose down
```

완전 초기화(볼륨 포함):

```bash
docker compose down -v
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
