# FSD 최소 규칙 (1장)

## 1) 레이어별 책임
- `app`: 전역 설정(라우터, provider, 진입점 설정)
  예: `app/router`, `app/providers`
- `pages`: 라우트 단위 화면 조립
  예: `LoginPage`, `SeatMapPage`
- `widgets`: 여러 feature/entity를 묶은 독립 UI 블록
  예: `AuthPanel`, `SeatSidebar`
- `features`: 사용자 행동 단위 기능
  예: `auth/login`, `seat/hold-seat`
- `entities`: 도메인 모델과 최소 UI
  예: `user`, `seat`, `game`
- `shared`: 전역 재사용 코드(api/lib/ui/config/types)

## 2) import 방향 규칙 (한 줄)
- `app -> pages -> widgets -> features -> entities -> shared`
- 아래 레이어는 위 레이어를 import 금지.

## 3) 새 도메인 추가 체크리스트 (seat 예시)
- [ ] `entities/seat`에 도메인 타입/기본 UI를 둔다.
- [ ] 사용자 액션은 `features/seat-*`로 분리한다.
- [ ] 화면 조합은 `pages/seat` 또는 `widgets`에 둔다.
- [ ] `shared`에는 도메인 의존 코드(Seat 전용)를 넣지 않는다.
- [ ] PR에 “왜 이 레이어에 두었는지” 한 줄 근거를 남긴다.

