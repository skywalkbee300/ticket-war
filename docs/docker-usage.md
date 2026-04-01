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