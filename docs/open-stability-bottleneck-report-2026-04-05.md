# 오픈 안정성 병목 분석 리포트 v1 (2026-04-05)

## 1. 실행 메타

- 실행 일시: 2026-04-05 20:24 ~ 20:29 (KST)
- 실행자: son
- 대상 환경: local (Windows + localhost:8080)
- 배포 버전/커밋: `chore/81-open-stability-validation-v1` 작업 트리
- 테스트 게임 ID: `1`
- 테스트 구간(오픈 전/중/후): 오픈 전 부하 시뮬레이션

## 2. 시나리오 요약

| 시나리오 | 실행 명령 | VU/Rate | Duration | Pass/Fail |
| --- | --- | --- | --- | --- |
| Queue token 발급 | `k6 run loadtest/k6/scenarios/queue-token-rate-limit.js` | 20 rps (CAR), preVUs 30 | 2m | Pass |
| Seat hold 경쟁 | `k6 run loadtest/k6/scenarios/seat-hold-contention.js` | max 30 VUs | 3m (ramp 포함) | Fail |
| Payment entry flow | `k6 run loadtest/k6/scenarios/payment-entry-flow.js` | 15 VUs | 2m | Pass (관찰 필요) |

## 3. 핵심 결과

| 지표 | 목표 | 결과 | 판정 |
| --- | --- | --- | --- |
| `http_req_failed` | `< 5%` | Queue 3.58%, Hold 20.13%, Payment 9.17% | Fail |
| Queue p95 | `<= 700ms` | 6.87ms | Pass |
| Hold/Payment p95 | `<= 1200ms` | Hold 29.30ms / Payment 18.54ms | Pass |
| Queue 성공률 | `>= 70%` | 96.33% | Pass |
| Payment cleanup 성공률 | `>= 90%` | 100% | Pass |

보조 관측:

- Hold 성공률: 42.53%
- Hold 충돌률(409): 28.95%
- Hold 시나리오에서 Queue 발급 단계 차단 횟수: 30,814
- Payment entry 409 횟수: 13,444

## 4. 병목 Top3

### Bottleneck #1 - Hold 경로 실패율 과다

- 증상: Hold 시나리오 `http_req_failed=20.13%`
- 관측 근거: `seat-hold-contention-summary.json`
- 추정 원인: 좌석 경쟁 구간에서 Queue 차단/409 충돌이 합쳐져 실패율 증가
- 사용자 영향: 좌석 선점 단계에서 재시도 증가, 체감 품질 저하

### Bottleneck #2 - Queue 발급 단계 차단 누적

- 증상: Hold 시나리오 중 Queue 발급 차단 `30,814`건
- 관측 근거: `hold_queue_issue_blocked_count`
- 추정 원인: `max-concurrent-per-game` + issue rate limit 조합이 오픈 트래픽에 비해 보수적
- 사용자 영향: 좌석 선점 요청 전 단계에서 대량 차단, 진입률 저하

### Bottleneck #3 - Payment entry 충돌량 큼

- 증상: Payment entry 시나리오에서 409 `13,444`건, 성공률 67.65%
- 관측 근거: `payment_entry_409_count`, `payment_entry_success_rate`
- 추정 원인: 동일 좌석 풀 경쟁 + 선점 상태 지속 시간 영향
- 사용자 영향: 결제 진입까지 도달하는 비율 하락, 재시도 UX 의존 증가

## 5. 개선 액션 아이템

| 우선순위 | 액션 | 담당자 | ETA | 상태 |
| --- | --- | --- | --- | --- |
| P0 | 오픈 프로파일용 트래픽 가드 한도 재튜닝 (`queue-token-issue-rate-limit`, `max-concurrent-per-game`) | Backend | 2일 | Todo |
| P0 | 보호 API 상태코드(2xx/4xx/5xx) 분리 지표 추가 및 대시보드 반영 | Backend | 2일 | Todo |
| P1 | Hold/Payment 409 응답에 재시도 힌트(`Retry-After` 또는 에러 메타) 표준화 | Backend | 3일 | Todo |
| P1 | 좌석 경쟁 시나리오 재실행 시 좌석 풀/유저 수 파라미터 세분화 | Backend | 1일 | Todo |

## 6. 재검증 계획

- 재실행 일정: P0 적용 후 24시간 이내
- 재실행 조건:
  - 트래픽 가드 튜닝 반영
  - 상태코드 분리 지표 수집 가능
  - 동일 GAME_ID 기준으로 3개 시나리오 재실행
- 추적할 추가 지표:
  - 5xx 비율(보호 API별)
  - 429 비율(Queue/Hold/Payment 분리)
  - 409 비율(Seat hold/payment entry 분리)

## 7. 첨부

- k6 summary export 경로:
  - `loadtest/results/queue-token-summary.json`
  - `loadtest/results/seat-hold-contention-summary.json`
  - `loadtest/results/payment-entry-flow-summary.json`
- 대시보드 캡처 링크: (추가 예정)
- 로그/트레이스 링크: (추가 예정)

