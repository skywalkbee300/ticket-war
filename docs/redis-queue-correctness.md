# Redis 대기열 동시성 검증

## 처리 기준

- 입장 정원 확인과 active/waiting 등록은 Lua 한 번으로 처리한다.
- 같은 사용자/경기의 동시 요청은 기존 유효 세션을 재사용한다.
- 대기자가 있으면 신규 요청이 빈자리를 먼저 차지하지 않는다.
- 승격은 FIFO이며 한 번에 최대 256개 head만 검사한다. 유실되거나 만료된 head는 제거한다.
- active 정렬 집합은 만료 시각을 score로 사용한다. waiting sequence에도 TTL을 둔다.
- 바인딩이 유실된 세션을 교체할 때 기존 슬롯도 제거한다.
- 검증/발급 중 Redis 장애는 입장 허용으로 우회하지 않고 `QUEUE_UNAVAILABLE`(503)로 처리한다.
- 트래픽 보호 필터의 Redis 연결 장애도 동일 오류로 처리한다.

## 세션 해제 계약

`DELETE /api/v1/queue/session?gameId={id}`에 선택적으로 `X-Queue-Session`을 전달한다.
좌석 창의 종료/결제 진입 해제는 해당 창이 발급받은 토큰을 전달한다. 서버는 사용자 포인터가
그 토큰일 때만 삭제한다. 이전 창에서 늦게 도착한 해제가 새 세션을 삭제하지 않는다.
명시적 재입장처럼 현재 세션을 초기화하는 기존 호출은 헤더 없는 계약을 유지한다.

## 실제 Redis 테스트

로컬 Redis가 실행 중일 때 저장소 루트의 PowerShell에서 실행한다.

```powershell
$env:RUN_REDIS_QUEUE_TESTS = 'true'
$env:QUEUE_TEST_REDIS_HOST = '127.0.0.1'
$env:QUEUE_TEST_REDIS_PORT = '6379'
./backend/gradlew.bat -p backend test --tests '*QueueRedisIntegrationTest' --rerun-tasks --no-daemon
Remove-Item Env:RUN_REDIS_QUEUE_TESTS
```

기본 테스트에서는 외부 Redis 의존 테스트를 건너뛴다. 검증 시 JUnit XML의 `skipped="0"`을 확인한다.
테스트는 임의의 테스트 경기 ID를 사용하며 해당 ID의 키만 정리한다. `FLUSHDB`는 사용하지 않는다.

검증 항목: 40개 동시 요청의 정원 유지, 동일 사용자 중복 발급 방지, FIFO 승격,
지연 해제의 새 세션 보호, 갱신 시 만료 연장 방지, 유실된 대기 head 처리, 유실된 바인딩 교체.

## 유지된 정책과 제한

- 토큰 만료는 최초 발급 시점 기준이다. 새로고침이나 승격으로 연장하지 않는다.
  현재는 대기 시간도 토큰 TTL에 포함된다. 입장 후 별도 10분을 제공하는 정책은 이번 변경에 포함하지 않는다.
- 대규모 만료 대기열은 요청별 제한된 head 정리로 점진적으로 제거된다.
- 현재 키 계약은 standalone Redis 기준이다. Redis Cluster는 다중 키 Lua의 hash-slot을 맞추는
  키 마이그레이션이 선행되어야 하며, 이 변경만으로 Cluster 지원이 되는 것은 아니다.
- Redis 데이터가 유실되면 기존 토큰은 재입장이 필요하다. 예약/결제의 영속 데이터는 삭제하지 않는다.
