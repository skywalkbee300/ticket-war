# ticket-war

실시간 야구장 좌석 예매 시스템 프로젝트입니다.

## 문서

- [도메인/API 초안](docs/domain-contract-v1.md)
- [Docker 실행 가이드](docs/docker-usage.md)
- [기여 가이드](CONTRIBUTING.md)

## 환경 변수 파일

- 백엔드: `backend/.env`, `backend/.env.example`
- 프론트엔드: `frontend/.env`, `frontend/.env.example`

## 로컬 실행

### 1) Docker로 전체 실행 (권장)

```bash
docker compose --env-file compose.local.env -f docker-compose.yml -f docker-compose.local.yml up -d --build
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
