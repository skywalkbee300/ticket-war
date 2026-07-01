# API DTO Sync Checklist

API 응답/요청 DTO를 변경할 때 백엔드, OpenAPI, 프론트 타입이 서로 어긋나지 않도록 확인하는 기준입니다.

## 변경 전 확인

- 변경 대상 DTO가 사용자 화면, 관리자 화면, 외부 콜백 중 어디에서 쓰이는지 확인합니다.
- 결제, 환불, 티켓, 운영 리포트처럼 금액/권한/상태 전이에 영향을 주는 DTO는 관련 테스트를 먼저 찾습니다.
- 비밀번호, 토큰, 시크릿, 서명값, QR 원문 같은 민감 필드가 응답 DTO에 포함되지 않는지 확인합니다.

## 백엔드 변경 기준

- DTO 필드를 추가/변경/삭제하면 해당 controller docs 인터페이스의 응답 schema도 최신 상태인지 확인합니다.
- enum 값을 추가하면 프론트 타입과 화면 문구 매핑에 같은 값이 반영되어야 합니다.
- 관리자 전용 API는 허용 역할과 차단 역할 테스트를 같이 갱신합니다.
- validation 에러가 민감 값을 노출하지 않는지 확인합니다.

## 프론트 변경 기준

- `frontend/src/features/**/model/types.ts` 타입을 API DTO와 맞춥니다.
- API client 테스트에서 새 필드, enum, query parameter 직렬화를 확인합니다.
- 사용자에게 노출되는 에러 코드는 공통 메시지 매핑을 먼저 확인합니다.
- 응답 필드가 optional인지 required인지 화면 fallback과 함께 정리합니다.

## PR 체크

- 백엔드 테스트 또는 컨트롤러 단위 테스트가 변경 범위를 덮는지 확인합니다.
- 프론트 타입 체크와 관련 API 테스트가 통과하는지 확인합니다.
- OpenAPI 문서 누락이 있으면 PR 본문에 후속 작업으로 남기지 말고 같은 PR에서 보정합니다.

## 자동 점검

주요 API 계약은 `docs/api-contract-map.json`에 백엔드 DTO, 프론트 타입, 프론트 API client 대응표로 관리합니다.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/spec/check-api-dto-sync.ps1
```

- 새 핵심 API DTO를 추가하면 `docs/api-contract-map.json`에 대응 항목을 추가합니다.
- 스크립트는 백엔드 DTO 식별자, 프론트 타입 식별자, API client 타입 참조가 모두 존재하는지 확인합니다.
- 완전한 필드 단위 자동 비교는 아니므로, 금액/상태/권한 관련 필드는 테스트와 리뷰에서 한 번 더 확인합니다.
