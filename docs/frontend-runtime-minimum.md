# 프론트 런타임 최소 계약(인프라 전달용)

인프라 담당이 프론트를 정상 배포/연동하기 위해 꼭 필요한 정보만 정리합니다.

## 1) 빌드 시점 환경변수

- `VITE_API_BASE_URL`
  - 예: `https://api.example.com`
- `VITE_WS_BASE_URL`
  - 예: `wss://api.example.com/ws`

주의:
- 두 값은 **프론트 빌드 시점**에 주입됩니다.
- 잘못된 값으로 빌드하면 배포 후에도 런타임에서 자동 교정되지 않습니다.

## 2) 프론트 서비스 경로/포트

- 로컬 기본: `http://localhost:5173`
- 운영: ALB/도메인으로 노출된 프론트 주소

## 3) SPA 라우팅 요구사항

- Nginx에서 SPA fallback 필요
- 현재 설정: `try_files $uri $uri/ /index.html;`
  - 파일: `frontend/nginx/default.conf`

## 4) 인증/쿠키 전제조건

- 백엔드 `CORS_ALLOWED_ORIGINS`에 프론트 도메인 포함 필요
- HTTPS 운영 시 Refresh Token 쿠키 권장값:
  - `JWT_REFRESH_TOKEN_COOKIE_SECURE=true`
  - `JWT_REFRESH_TOKEN_COOKIE_SAME_SITE=None`

## 5) 프론트가 사용하는 백엔드 엔드포인트(요약)

- 인증: `/api/v1/auth/*`
- 경기/좌석 조회: `/api/v1/games/*`
- 실시간(STOMP): `/ws` (구독 경로 `/topic/games/{gameId}`)
