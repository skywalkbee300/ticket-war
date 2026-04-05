# k6 오픈 안정성 검증 가이드 v1

## 목적

- 예매 오픈 시점 트래픽에서 핵심 API가 얼마나 버티는지 빠르게 확인합니다.
- 병목 구간(Queue 발급, 좌석 선점, 결제 진입)을 수치로 남겨 개선 우선순위를 잡습니다.

## 사전 준비

1. 백엔드/DB/Redis 실행
2. `app.traffic.enabled=true` 권장
3. 테스트 대상 경기 데이터(`GAME_ID`) 존재 확인
4. `k6` 설치

## 환경 변수 준비

`.env` 파일은 자동 로딩되지 않으므로, 실행 전에 직접 export 합니다.

PowerShell 예시:

```powershell
Get-Content loadtest/k6/.env.example |
  Where-Object { $_ -and -not $_.StartsWith('#') } |
  ForEach-Object {
    $parts = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($parts[0], $parts[1], 'Process')
  }
```

## 시나리오

### 1) Queue Token 발급/레이트리밋 검증

```bash
k6 run loadtest/k6/scenarios/queue-token-rate-limit.js \
  --summary-export loadtest/results/queue-token-summary.json
```

### 2) Seat Hold 경쟁 시나리오

```bash
k6 run loadtest/k6/scenarios/seat-hold-contention.js \
  --summary-export loadtest/results/seat-hold-contention-summary.json
```

### 3) 결제 진입 + 실패 보상(cleanup) 시나리오

```bash
k6 run loadtest/k6/scenarios/payment-entry-flow.js \
  --summary-export loadtest/results/payment-entry-flow-summary.json
```

## 결과 해석 기본

- `http_req_duration` p95/p99
- `http_req_failed` 비율
- `queue_token_success_rate`
- `hold_success_rate`
- `payment_entry_success_rate`
- `payment_cleanup_success_rate`

세부 판정 기준과 알람 룰은 [오픈 안정성 검증 v1](../../docs/open-stability-validation-v1.md)을 따릅니다.

## 주의사항

- 이 시나리오는 테스트용 계정을 자동 생성합니다.
- 테스트 중 `READY/FAILED` 결제 데이터가 누적될 수 있습니다.
- 운영/스테이징에 실행할 때는 반드시 별도 리소스 및 계정 네임스페이스를 사용하세요.
