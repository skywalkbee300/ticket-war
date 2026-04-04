# Coverage Roadmap

이 문서는 CI 커버리지 게이트를 최종 목표(전체 60%)까지 단계적으로 상향하기 위한 운영 기준입니다.

## 기준

- 대상: `backend` JaCoCo line coverage, `frontend` Vitest line/stmts coverage
- 회귀 방지: PR마다 base 브랜치 대비 line coverage 하락 시 차단
- 제외 경로: `config`, `migrations`

## 단계 상향 계획

1. Phase 1 (현재)
- Backend line: 22%
- Frontend line/stmts: 8%
- Frontend functions/branches: 30% / 40%

2. Phase 2
- Backend line: 30%
- Frontend line/stmts: 15%
- 조건: 최근 5개 PR 연속 커버리지 회귀 0건, 테스트 실패 재시도 없이 green

3. Phase 3
- Backend line: 40%
- Frontend line/stmts: 25%
- 조건: 핵심 도메인(`reservation`, `payment`, `auth`) 서비스 테스트 최소 1개 이상 추가 완료

4. Phase 4 (최종)
- Backend line: 60%
- Frontend line/stmts: 40% 이상(이후 목표 60% 상향 검토)
- 조건: 핵심 사용자 흐름 E2E 스모크 + 단위/서비스 테스트 안정화

## 운영 원칙

- 새 기능 PR은 기능 코드와 테스트를 함께 제출한다.
- 임계값 상향은 한 번에 크게 올리지 않고, 단계 기준 충족 후 소폭 상향한다.
- 커버리지 수치뿐 아니라 핵심 도메인 시나리오 커버(hold/결제/인증)를 우선한다.
