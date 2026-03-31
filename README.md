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

## 백엔드 실행 프로필

설정 파일:
- 공통: `backend/src/main/resources/application.yml`
- 로컬: `backend/src/main/resources/application-local.yml`
- 운영: `backend/src/main/resources/application-prod.yml`

### local 프로필 실행

```bash
cd backend
.\gradlew.bat bootRun --args="--spring.profiles.active=local"
```

### prod 프로필 실행

```bash
cd backend
$env:DB_URL="jdbc:postgresql://<HOST>:5432/<DB>"
$env:DB_USERNAME="<USER>"
$env:DB_PASSWORD="<PASSWORD>"
.\gradlew.bat bootRun --args="--spring.profiles.active=prod"
```

## 스키마 버전 파일

- `db/migration/V1__init.sql`
- `backend/src/main/resources/db/migration/V1__init.sql`
