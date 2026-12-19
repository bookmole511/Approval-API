# API 테스트 시나리오

로컬 서버(`http://localhost:8080`, `local` 프로파일)를 기준으로 합니다. 승인 API는 `Authorization: Bearer <accessToken>`이 필요합니다. 토큰은 `POST /api/v1/auth/login`으로 받습니다. 로컬 사용자 비밀번호는 모두 `password`입니다.

자동 검증은 프로젝트 루트에서 실행합니다.

```bash
./scripts/verify-api.sh
```

서버가 꺼져 있으면 스크립트가 로컬 툴체인으로 앱을 띄운 뒤, 끝나면 그 프로세스만 종료합니다. 이미 떠 있는 서버는 그대로 둡니다.

## 시나리오

| ID | 시나리오 | 요청 | 기대 결과 |
| --- | --- | --- | --- |
| S01 | 로그인 | `POST /api/v1/auth/login` `{"loginId":"requester-001","password":"password"}` | 200, `data.accessToken` 존재. 틀린 비밀번호는 401 |
| S02 | 인증 없이 목록 조회 | `GET /api/v1/approvals` | 401, `error.code=UNAUTHORIZED` |
| S03 | 승인 요청 생성 | 요청자 토큰으로 `POST /api/v1/approvals`, 결재선 `kim`, `lee` | 201, `pending`, 현재 승인자 `kim`, 결재선 2명 |
| S04 | 빈 상태 필터 | 요청자 토큰으로 `GET /api/v1/approvals?status=` | 200, 방금 만든 문서가 목록에 있음 |
| S05 | 요청자 상세 조회 | 요청자 토큰으로 `GET /api/v1/approvals/{id}` | 200, 같은 id |
| S06 | 결재선 사용자 상세 조회 | `kim` 토큰으로 상세 조회 | 200 |
| S07 | 외부 사용자 상세 조회 | 결재선에 없는 사용자 토큰으로 상세 조회 | 403, `FORBIDDEN` |
| S08 | 요청자 본인 승인 | 요청자 토큰으로 `PATCH .../status` `approved` | 403, `FORBIDDEN` |
| S09 | 1차 승인 | `kim` 토큰으로 `approved`, 의견 `1차 확인` | 200, 상태는 다시 `pending`, 현재 승인자 `lee` |
| S10 | 2차 승인 | `lee` 토큰으로 `approved`, 의견 `2차 확인` | 200, 상태 `approved` |
| S11 | 결재 이력 | 요청자 토큰으로 `GET .../history` | 200, 이력 3건, 의견 `1차 확인`과 `2차 확인`이 모두 남음 |
| S12 | 반려 | 새 문서를 만들고 현재 승인자가 `rejected` | 200, 상태 `rejected` |
| S13 | 요청자 취소 | 새 문서를 요청자가 `DELETE` | 200 |
| S14 | 다른 사용자 취소 | 승인자가 요청자 문서를 `DELETE` | 403, `FORBIDDEN` |
| S15 | 입력 검증 | 제목 공백, 금액 음수 | 400, `VALIDATION_ERROR`, `details`에 `title`과 `amount` |
| S16 | 페이지 경계 | `GET /api/v1/approvals?page=0` | 400, `VALIDATION_ERROR` |
| S17 | 자기 자신을 결재선에 포함 | 요청자 id를 `approvers`에 넣어 생성 | 400, `VALIDATION_ERROR` |
| S18 | 중복 승인자 | `approvers`에 같은 id를 두 번 넣어 생성 | 400, `VALIDATION_ERROR` |

## 수동 확인 예시

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"loginId":"requester-001","password":"password"}' | python3 -c 'import json,sys; print(json.load(sys.stdin)["data"]["accessToken"])')

curl -s -X POST http://localhost:8080/api/v1/approvals \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"title":"출장비","type":"expense","amount":120000,"approvers":["kim","lee"]}'
```
