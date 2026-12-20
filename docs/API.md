# 승인 워크플로우 API 문서

앞부분에는 개요와 핵심 규칙을, 뒷부분에는 요청·응답과 데이터 구조를 적었습니다.

## 1. 먼저 말할 내용

### 이 API가 하는 일

사용자가 승인 요청을 올리면, 미리 지정한 결재선 순서대로 승인하거나 반려하는 REST API입니다. 요청자는 진행 중인 문서를 취소할 수 있고, 요청자와 결재선에 있는 사람은 문서와 처리 이력을 조회할 수 있습니다.

현재 범위는 순차 결재입니다. 조직·금액 기준 결재선, 대결, 합의, 참조, 위임은 포함하지 않습니다.

기술 구성은 Spring Boot 3.5, MyBatis, JWT입니다. 로컬은 H2 인메모리 DB, 운영 프로파일은 MySQL 또는 MariaDB를 사용합니다.

### 설계 요약

요청은 세 계층을 지납니다.

```text
HTTP 요청
  → JwtAuthFilter: 접근 토큰에서 사용자 id 확인
  → Controller: 입력 검증, HTTP 상태 코드
  → Service: 결재 규칙, 트랜잭션
  → MyBatis Mapper: SQL 실행
  → DB
```

인증과 결재 규칙을 분리했습니다. 필터는 “누구인지”만 확인하고, 서비스는 “이 사람이 이 문서를 볼 수 있는지, 지금 승인할 수 있는지”를 판단합니다.

### 인증

| 토큰 | 수명 | 역할 |
| --- | --- | --- |
| 접근 토큰 | 30분 | 승인 API 호출. `Authorization: Bearer <accessToken>` |
| 재발급 토큰 | 14일 | 접근 토큰을 다시 받을 때만 사용. DB에는 SHA-256 해시만 저장 |

로그인에 성공하면 두 토큰을 함께 줍니다. 재발급에 성공하면 이전 재발급 토큰은 폐기하고 새 토큰을 줍니다. 로그아웃하면 해당 재발급 토큰을 폐기합니다.

비밀번호는 요청 본문으로 받고, DB에는 BCrypt 해시만 저장합니다. 운영에서는 이 요청을 HTTPS로 받아야 합니다.

### 결재 흐름

```text
생성 → pending, 현재 승인자 = 결재선 첫 번째 사람
  → 현재 승인자가 approved
       → 다음 승인자가 있으면 pending 유지, 현재 승인자를 다음 사람으로 변경
       → 마지막 승인자가면 approved
  → 현재 승인자가 rejected → rejected
  → 요청자가 취소 → cancelled
```

요청자는 자기 문서를 승인할 수 없습니다. 결재선은 1명 이상 5명 이하이고, 같은 사람을 두 번 넣을 수 없습니다. 결재선에 넣는 id는 활성 사용자여야 합니다.

### 엔드포인트

| Method | Path | 인증 | 설명 |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/login` | 없음 | 로그인 |
| POST | `/api/v1/auth/refresh` | 없음 | 토큰 재발급 |
| POST | `/api/v1/auth/logout` | 접근 토큰 | 로그아웃 |
| POST | `/api/v1/approvals` | 접근 토큰 | 승인 요청 생성 |
| GET | `/api/v1/approvals` | 접근 토큰 | 목록 조회 |
| GET | `/api/v1/approvals/{id}` | 접근 토큰 | 상세 조회 |
| GET | `/api/v1/approvals/{id}/history` | 접근 토큰 | 이력 조회 |
| PATCH | `/api/v1/approvals/{id}/status` | 접근 토큰 | 승인 또는 반려 |
| DELETE | `/api/v1/approvals/{id}` | 접근 토큰 | 요청 취소 |

### 공통 응답

성공과 실패 모두 같은 JSON 형태를 사용합니다.

```json
{
  "success": true,
  "data": {},
  "message": "승인 요청이 생성되었습니다.",
  "error": null,
  "pagination": null
}
```

| HTTP | `error.code` | 의미 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 입력값이 규칙에 맞지 않음 |
| 401 | `UNAUTHORIZED` | 토큰이 없거나, 로그인 정보가 틀림 |
| 403 | `FORBIDDEN` | 로그인은 됐지만 이 문서에 대한 권한이 없음 |
| 404 | `NOT_FOUND` | 문서가 없음 |
| 409 | `CONFLICT` | 이미 처리된 문서라 상태를 바꿀 수 없음 |

생성 성공은 `201`, 나머지 성공은 `200`입니다.

### 구현 포인트

- 결재선은 `approval_approver`에 순서와 함께 저장합니다. 응답 객체에만 두면 다음 승인으로 넘어갈 수 없습니다.
- 승인·취소는 트랜잭션 안에서 행을 `FOR UPDATE`로 잠그고, `pending`인 행만 갱신합니다.
- 목록과 상세는 요청자이거나 결재선에 포함된 사용자만 볼 수 있습니다.
- 처리 이력은 `approval_history`에 따로 남겨, 이후 의견이 이전 의견을 덮어써도 과거 기록을 조회할 수 있습니다.
- SQL 값은 MyBatis `#{}`로 바인딩합니다.

---

## 2. 상세 내용

### 2.1 요청 처리 구조

`JwtAuthFilter`는 `/api/v1/auth/login`, `/api/v1/auth/refresh`, `/h2-console`을 제외한 요청에서 `Authorization` 헤더를 확인합니다. 토큰이 없거나 서명·만료 검증에 실패하면 컨트롤러까지 가지 않고 `401`을 반환합니다. 검증에 성공하면 토큰의 `sub`를 요청 속성에 넣고, 컨트롤러가 그 값을 현재 사용자로 사용합니다.

컨트롤러는 Jakarta Validation으로 본문과 쿼리 값을 검사합니다. 서비스는 도메인 예외를 던지고, `ApprovalExceptionHandler`가 그 예외를 HTTP 상태와 `ApiResponse`로 바꿉니다.

MyBatis는 `ApprovalMapper` 같은 인터페이스와 XML의 SQL을 연결합니다. 동적 조건은 `<where>`와 `<if>`로 만들고, 목록 조회와 개수 조회는 같은 `<sql id="searchCondition">`을 사용합니다.

### 2.2 인증 API

#### 로그인

`POST /api/v1/auth/login`

```json
{
  "loginId": "requester-001",
  "password": "password"
}
```

| 필드 | 규칙 |
| --- | --- |
| `loginId` | 필수, 최대 50자 |
| `password` | 필수, 최대 72자 |

성공 `200`:

```json
{
  "success": true,
  "data": {
    "tokenType": "Bearer",
    "accessToken": "<jwt>",
    "expiresIn": 1800,
    "refreshToken": "<refresh-token>",
    "userId": "requester-001"
  },
  "message": "로그인되었습니다.",
  "error": null,
  "pagination": null
}
```

사용자가 없거나, 상태가 `ACTIVE`가 아니거나, 비밀번호가 다르면 모두 `401`이고 메시지는 `아이디 또는 비밀번호가 올바르지 않습니다.`입니다. 계정 존재 여부를 응답으로 구분하지 않기 위해서입니다.

로컬 프로파일의 초기 계정은 `src/main/resources/data-local.sql`에 있습니다.

#### 토큰 재발급

`POST /api/v1/auth/refresh`

```json
{
  "refreshToken": "<refresh-token>"
}
```

성공하면 로그인과 같은 형태의 새 토큰을 반환합니다. 서버는 전달받은 재발급 토큰의 해시를 찾고, 만료되었거나 이미 폐기되었으면 `401`을 반환합니다. 성공 시 기존 재발급 토큰을 폐기합니다.

#### 로그아웃

`POST /api/v1/auth/logout`

헤더에 접근 토큰이 필요하고, 본문에는 폐기할 재발급 토큰을 넣습니다.

```json
{
  "refreshToken": "<refresh-token>"
}
```

재발급 토큰이 현재 사용자 소유가 아니면 `401`입니다. 로그아웃 이후에도 이미 발급된 접근 토큰은 만료 전까지 유효합니다. 그래서 접근 토큰 수명을 30분으로 짧게 두었습니다.

### 2.3 승인 API

모든 승인 API는 `Authorization: Bearer <accessToken>`이 필요합니다.

#### 승인 요청 생성

`POST /api/v1/approvals`

```json
{
  "title": "출장비",
  "description": "부산 출장 교통비",
  "type": "expense",
  "amount": 120000,
  "approvers": ["kim", "lee"]
}
```

| 필드 | 규칙 |
| --- | --- |
| `title` | 필수, 최대 200자 |
| `description` | 선택, 최대 2000자 |
| `type` | 필수, 최대 50자 |
| `amount` | 선택, 0 이상 |
| `approvers` | 필수, 1~5명. 각 항목은 공백이 아니어야 하고 최대 36자 |

추가로 서비스에서 검사합니다.

- 요청자 본인이 결재선에 있으면 `400`
- 같은 승인자가 두 번 있으면 `400`
- 결재선 id가 활성 사용자가 아니면 `400`

성공 `201`. `requesterId`는 요청 본문이 아니라 접근 토큰의 사용자입니다. 생성 직후 상태는 `pending`, `currentApprover`는 `approvers`의 첫 번째 사람입니다.

#### 목록 조회

`GET /api/v1/approvals`

| 쿼리 | 기본값 | 설명 |
| --- | --- | --- |
| `status` | 없음 | 상태 필터. 빈 문자열이면 조건을 넣지 않음 |
| `type` | 없음 | 유형 필터. 빈 문자열이면 조건을 넣지 않음 |
| `requesterId` | 없음 | 요청자 필터. 빈 문자열이면 조건을 넣지 않음 |
| `page` | 1 | 1 이상 |
| `limit` | 20 | 1 이상 100 이하 |

목록에는 현재 사용자가 요청자이거나 결재선에 포함된 문서만 나옵니다. 아직 차례가 오지 않은 승인자도 문서를 볼 수 있고, 이미 승인한 사람도 목록에서 빠지지 않습니다. 정렬은 `createdAt` 내림차순입니다.

성공 `200`의 `data`는 승인 요청 배열이고, `pagination`에 `page`, `limit`, `total`, `totalPages`가 들어갑니다.

#### 상세 조회

`GET /api/v1/approvals/{id}`

문서가 없으면 `404`, 요청자도 결재선 사용자도 아니면 `403`입니다.

승인 요청 필드:

| 필드 | 설명 |
| --- | --- |
| `id` | UUID |
| `title`, `description`, `type`, `amount` | 요청 내용 |
| `status` | `pending`, `approved`, `rejected`, `cancelled` |
| `requesterId` | 요청자 |
| `approvers` | 결재선 순서 |
| `currentApprover` | 현재 처리할 승인자 |
| `comment` | 가장 최근 승인 또는 반려 의견 |
| `createdAt`, `updatedAt` | 생성·수정 시각 |

#### 이력 조회

`GET /api/v1/approvals/{id}/history`

상세 조회와 같은 열람 권한을 사용합니다. 이력은 생성 시각 순입니다.

| 필드 | 설명 |
| --- | --- |
| `id` | 이력 id |
| `approvalId` | 문서 id |
| `actorId` | 처리한 사용자 |
| `action` | `created`, `approved`, `rejected`, `cancelled` |
| `comment` | 그때 남긴 의견. 없으면 `null` |
| `createdAt` | 처리 시각 |

문서의 `comment`는 최근 의견만 보여 주고, 이전 의견은 이력에 남습니다.

#### 승인 또는 반려

`PATCH /api/v1/approvals/{id}/status`

```json
{
  "status": "approved",
  "comment": "확인했습니다."
}
```

| 필드 | 규칙 |
| --- | --- |
| `status` | 필수, `approved` 또는 `rejected` |
| `comment` | 선택, 최대 1000자 |

처리 조건:

- 문서가 없으면 `404`
- 상태가 `pending`이 아니면 `409`
- 요청자 본인이면 `403`
- 현재 승인자가 아니면 `403`

`approved`이고 뒤에 승인자가 남아 있으면 상태는 다시 `pending`이 되고, `currentApprover`가 다음 사람으로 바뀝니다. 마지막 승인자가 승인하면 `approved`가 됩니다. `rejected`이면 남은 결재선과 관계없이 `rejected`로 끝납니다.

#### 취소

`DELETE /api/v1/approvals/{id}`

요청자만 취소할 수 있고, `pending`인 문서만 취소할 수 있습니다. 성공하면 상태는 `cancelled`가 되고 이력에 `cancelled`가 추가됩니다.

### 2.4 오류 응답 예시

검증 실패 `400`:

```json
{
  "success": false,
  "data": null,
  "message": null,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "요청 값이 올바르지 않습니다.",
    "details": [
      { "field": "title", "message": "must not be blank" },
      { "field": "amount", "message": "must be greater than or equal to 0" }
    ]
  },
  "pagination": null
}
```

권한 없음 `403`:

```json
{
  "success": false,
  "data": null,
  "message": null,
  "error": {
    "code": "FORBIDDEN",
    "message": "현재 승인 권한이 없습니다.",
    "details": null
  },
  "pagination": null
}
```

### 2.5 데이터 모델

| 테이블 | 역할 |
| --- | --- |
| `app_user` | 로그인 계정. 비밀번호 해시와 활성 상태 |
| `refresh_token` | 재발급 토큰 해시, 만료, 폐기 시각 |
| `approval` | 승인 요청 본문과 현재 상태 |
| `approval_approver` | 문서별 결재선과 순서 |
| `approval_history` | 생성, 승인, 반려, 취소 이력 |

`approval`과 `approval_approver`, `approval_history`는 외래 키로 연결됩니다. 결재선을 별도 테이블로 둔 이유는 승인자 수가 문서마다 다르고, 순서를 보존해야 하기 때문입니다.

### 2.6 동시 처리

같은 문서를 두 승인자가 동시에 처리하면, 둘 다 `pending`을 읽고 둘 다 저장할 수 있습니다. 이를 막기 위해 승인·취소 트랜잭션에서 해당 행을 `SELECT ... FOR UPDATE`로 잠급니다. 갱신 SQL에도 `AND status = 'pending'`을 넣어, 잠금 이후에도 이미 바뀐 행은 수정되지 않게 했습니다. 갱신 건수가 0이면 `409`를 반환합니다.

### 2.7 호출 예시

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"loginId":"requester-001","password":"password"}'

curl -s -X POST http://localhost:8080/api/v1/approvals \
  -H "Authorization: Bearer <accessToken>" \
  -H 'Content-Type: application/json' \
  -d '{"title":"출장비","type":"expense","amount":120000,"approvers":["kim","lee"]}'
```

전체 시나리오 검증은 프로젝트 루트에서 `./scripts/verify-api.sh`로 실행합니다.

### 2.8 현재 범위와 한계

이 API는 순차 결재의 기본 흐름을 구현한 상태입니다. 현재 범위에 포함되지 않은 항목은 아래와 같습니다.

- 결재선은 요청자가 직접 지정합니다. 부서, 직급, 금액에 따라 결재선을 자동으로 정하지 않습니다.
- 대결, 합의, 참조, 열람 권한 위임은 없습니다.
- 접근 토큰은 로그아웃 후에도 만료 전까지 유효합니다. 즉시 무효화하려면 서버에 폐기 목록이 필요합니다.
- 목록 조회는 문서마다 결재선을 추가로 조회합니다. 데이터가 많아지면 한 번에 가져오는 방식으로 바꿔야 합니다.
- 회원가입, 비밀번호 변경, 역할 기반 관리자 권한은 없습니다.
- 운영 배포 시 스키마는 애플리케이션이 자동 생성하지 않습니다. `prod` 프로파일에서는 `schema.sql`을 DB에 먼저 적용해야 합니다.
