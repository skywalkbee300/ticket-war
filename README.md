# ticket-war

## 프로젝트 문서

- `docs/domain-contract-v1.md`
- `CONTRIBUTING.md`

## 환경 변수 파일

- 백엔드: `backend/.env` (로컬), `backend/.env.example` (템플릿)
- 프론트엔드: `frontend/.env` (로컬), `frontend/.env.example` (템플릿)

## 로컬 PostgreSQL 실행 (Docker)

### 1) DB 시작

```bash
docker compose up -d
```

### 2) DB 상태 확인

```bash
docker compose ps
```

### 3) DB 종료

```bash
docker compose down
```

### 4) DB 볼륨 삭제(초기화)

```bash
docker compose down -v
```

### 기본 접속 정보

- 호스트: `localhost`
- 포트: `5432`
- 데이터베이스: `ticket_war`
- 사용자: `ticket_user`
- 비밀번호: `ticket_pass`

Spring 설정 예시:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/ticket_war
spring.datasource.username=ticket_user
spring.datasource.password=ticket_pass
spring.datasource.driver-class-name=org.postgresql.Driver
```

스키마 버전 파일:

- `db/migration/V1__init.sql`
