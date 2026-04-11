# 오픈 운영 체크리스트 v1

## 목적

오픈 직전/당일에 필수 운영 항목을 한 번에 점검하기 위한 체크리스트입니다.

## 1) 시크릿/보안 설정

- [ ] 운영 프로파일(`prod`)에서 placeholder 시크릿(`change-this*`) 미사용
- [ ] `JWT_SECRET` 길이 32자 이상
- [ ] `TRAFFIC_QUEUE_TOKEN_SECRET`, `PAYMENT_WEBHOOK_SECRET`, `PAYMENT_CHECKOUT_TOKEN_SECRET`, `TICKET_QR_SECRET` 설정 완료
- [ ] `CORS_ALLOWED_ORIGINS`에 `*` 미포함
- [ ] 민감정보(토큰/시크릿/비밀번호)가 로그에 노출되지 않도록 마스킹 동작 확인

## 2) Redis/RDS 연결

- [ ] Redis 호스트/포트 확인
- [ ] AWS ElastiCache 사용 시 `REDIS_SSL_ENABLED=true` 설정
- [ ] DB 연결 정보/보안 그룹/접속 권한 확인

## 3) 트래픽 가드 운영값

- [ ] `TRAFFIC_GUARD_ENABLED=true` (오픈 환경)
- [ ] `TRAFFIC_MAX_CONCURRENT_PER_GAME` 확정
- [ ] `TRAFFIC_RATE_LIMIT_PER_MINUTE_BY_IP`, `TRAFFIC_RATE_LIMIT_PER_MINUTE_BY_USER` 확정
- [ ] `TRAFFIC_QUEUE_TOKEN_ISSUE_RATE_LIMIT_PER_MINUTE_BY_IP`, `...BY_USER` 확정
- [ ] CAPTCHA 사용 시 `TRAFFIC_CAPTCHA_ENABLED=true`, `TRAFFIC_CAPTCHA_SECRET` 설정

## 4) 예매/결제 운영값

- [ ] `RESERVATION_HOLD_SECONDS`, `RESERVATION_MAX_HOLD_PER_USER`, `RESERVATION_MAX_TICKETS_PER_USER_PER_GAME` 검토
- [ ] `RESERVATION_OPEN_MINUTES_BEFORE_GAME`, `RESERVATION_CLOSE_MINUTES_BEFORE_GAME`, `RESERVATION_CANCELLATION_DEADLINE_MINUTES_BEFORE_GAME` 검토
- [ ] `RESERVATION_CHECKOUT_GRACE_SECONDS`, `RESERVATION_BATCH_HOLD_LOCK_SECONDS` 확정
- [ ] `RESERVATION_EXPIRE_SCAN_MS`, `RESERVATION_EXPIRE_BATCH_SIZE` 확정

## 5) 배포/롤백 준비

- [ ] 배포 전 체크(`lint`, `test`, `coverage`, `spotless`, `spotbugs`) 통과
- [ ] 배포 기준 태그/커밋 기록
- [ ] 즉시 롤백 가능한 이전 버전 이미지/아티팩트 준비
- [ ] 장애 공지 템플릿과 온콜 담당자 확인

## 6) 복구 리허설

- [ ] 최신 스냅샷 존재 확인
- [ ] 최근 1회 이상 복구 리허설 결과/소요 시간(RTO) 기록
- [ ] Runbook 링크 및 담당자 최신화
