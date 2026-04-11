# 오픈 안정성 검증 v1

## 목적

- 예매 오픈 시간대의 급격한 트래픽에서 서비스가 목표 품질을 만족하는지 사전에 검증합니다.
- 병목을 수치화하여 개선 우선순위를 빠르게 결정합니다.

## 범위

- Queue token 발급 API
- 좌석 선점(Hold) API
- 결제 진입 API
- 관련 인프라 지표(애플리케이션, DB, Redis, LB)

## SLO 초안 (오픈 시간대 기준)

| 항목 | 목표 | 관측 단위 |
| --- | --- | --- |
| 보호 API 가용성(2xx+409+429 제외 5xx 비율) | `>= 99.5%` | 5분 |
| Queue token 발급 p95 지연 | `<= 700ms` | 5분 |
| Hold/Payment 진입 p95 지연 | `<= 1200ms` | 5분 |
| 보호 API 총 실패율(`http_req_failed`) | `< 5%` | 5분 |
| Queue token 성공률 | `>= 70%` | 시나리오 전체 |
| 결제 진입 후 cleanup 성공률 | `>= 90%` | 시나리오 전체 |

`409`, `429`은 도메인/방어 정책 결과로 별도 모니터링하되, 인프라 장애와 분리해서 해석합니다.

## 알람 룰 v1

### Critical (즉시 대응)

- 5분 평균 `5xx` 비율 `>= 2%` (2회 연속)
- p95 지연이 5분 이상 `>= 2s`
- Queue token API 타임아웃 급증 + Redis 연결 오류 동시 발생

### Warning (관찰/튜닝)

- `429` 비율 급증(기준선 대비 2배 이상, 10분 지속)
- Hold 성공률 급락(`hold_success_rate < 10%`, 10분)
- Payment cleanup 성공률 하락(`payment_cleanup_success_rate < 90%`, 10분)

## 대시보드 패널 권장 구성

1. 보호 API RPS / p95 / p99 / 5xx
2. Queue token 발급 성공률 / 429 비율
3. Hold 성공/충돌(409)/429 추이
4. Payment entry 성공률 / cleanup 성공률
5. JVM CPU / Heap / GC pause
6. DB connection pool 사용률 / 느린 쿼리
7. Redis CPU / 메모리 / 명령 지연

## 검증 실행 순서

1. 테스트 환경 확인
   - 대상 브랜치 배포
   - 테스트 경기 데이터 준비(`GAME_ID`)
   - 트래픽 가드 설정 확인(`app.traffic.enabled`)
2. k6 시나리오 실행
   - `queue-token-rate-limit.js`
   - `seat-hold-contention.js`
   - `payment-entry-flow.js`
3. 결과 저장
   - `--summary-export` JSON 파일 저장
   - 지표 스냅샷(대시보드 캡처) 보관
4. 병목 리포트 작성
   - [병목 분석 리포트 템플릿](./open-stability-bottleneck-report-template.md) 사용

## 완료 조건 (v1)

- 3개 시나리오 모두 최소 1회 이상 수행 완료
- SLO 기준 충족 여부를 리포트에 명시
- 병목 Top3와 개선 액션(owner/date) 등록
- 다음 오픈 전에 재검증 일정 확정

## 운영 설정 선행 체크 (v1)

- 오픈 검증 전 [오픈 운영 체크리스트 v1](./open-operations-checklist-v1.md)의 시크릿/트래픽/배포 항목을 선행 점검합니다.
- AWS ElastiCache TLS 환경에서는 `REDIS_SSL_ENABLED=true`로 실행합니다.
