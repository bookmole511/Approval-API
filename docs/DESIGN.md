# 승인 워크플로우 API 설계

상세 명세: `docs/API.md`

## 목표

- 승인 요청 등록
- 결재선 순서대로 승인 / 반려
- 요청자 취소
- 관련 사용자만 조회

## 범위

이 API는 순차 결재의 기본 흐름만 다룹니다. 아래 제외 항목은 아직 구현하지 않았습니다.

포함

- 로그인, 재발급, 로그아웃
- 생성, 목록, 상세, 이력
- 승인, 반려, 취소
- 권한, 검증, 공통 응답

제외

- 회원가입, 비밀번호 변경, 관리자 권한
- 조직·금액 기준 결재선
- 대결, 합의, 참조, 위임
- 알림, 첨부, 화면

## 구조

```text
Client → Filter → Controller → Service → Mapper → DB
```

| 계층 | 역할 |
| --- | --- |
| Filter | 토큰 검증, 사용자 id |
| Controller | 입력, 상태 코드 |
| Service | 규칙, 권한, 트랜잭션 |
| Mapper | SQL |

- 요청자·처리자는 토큰에서 결정
- 인증과 결재 규칙은 분리

## 상태

```text
pending
  → 중간 승인 → pending (다음 승인자)
  → 최종 승인 → approved
  → 반려 → rejected
  → 취소 → cancelled
```

종료 상태: `approved`, `rejected`, `cancelled`

## 권한

| 동작 | 대상 |
| --- | --- |
| 생성 | 로그인 사용자. 본인은 결재선 제외 |
| 조회 | 요청자 또는 결재선 |
| 승인·반려 | 현재 승인자 |
| 취소 | 요청자, `pending`만 |

## 데이터

| 테이블 | 내용 |
| --- | --- |
| `app_user` | 계정, 비밀번호 해시 |
| `refresh_token` | 재발급 토큰 해시 |
| `approval` | 문서, 상태, 현재 승인자 |
| `approval_approver` | 결재선, 순서 |
| `approval_history` | 처리 이력 |

## 인증

| 토큰 | 수명 | 비고 |
| --- | --- | --- |
| 접근 | 30분 | JWT |
| 재발급 | 14일 | 서버에는 해시 |

- 재발급 시 기존 토큰 폐기
- 로그아웃 시 재발급 토큰 폐기
- 비밀번호는 BCrypt

## API

| Method | Path |
| --- | --- |
| POST | `/api/v1/auth/login` |
| POST | `/api/v1/auth/refresh` |
| POST | `/api/v1/auth/logout` |
| POST | `/api/v1/approvals` |
| GET | `/api/v1/approvals` |
| GET | `/api/v1/approvals/{id}` |
| GET | `/api/v1/approvals/{id}/history` |
| PATCH | `/api/v1/approvals/{id}/status` |
| DELETE | `/api/v1/approvals/{id}` |

| HTTP | 코드 |
| --- | --- |
| 400 | `VALIDATION_ERROR` |
| 401 | `UNAUTHORIZED` |
| 403 | `FORBIDDEN` |
| 404 | `NOT_FOUND` |
| 409 | `CONFLICT` |

## 처리

생성

1. 결재선 검증
2. 문서 + 결재선 저장
3. `created` 이력

승인·반려·취소

1. `FOR UPDATE`
2. 상태·권한 확인
3. `pending`만 갱신
4. 이력 기록

목록

- 요청자 또는 결재선
- 필터는 값이 있을 때만
- 목록과 건수는 같은 조건

## 결정

| 항목 | 선택 |
| --- | --- |
| SQL | MyBatis |
| 결재선 | 별도 테이블 |
| 이력 | 별도 테이블 |
| 토큰 | 접근 + 재발급 |
| 동시성 | 행 잠금 + `pending` 조건 |
| 사용자 | 토큰 |

## 환경

| 프로파일 | DB | 스키마 |
| --- | --- | --- |
| `local` | H2 | 시작 시 생성 |
| `prod` | MySQL / MariaDB | 사전 적용 |

## 이후

- 접근 토큰 즉시 폐기
- 조직·금액 결재선
- 대결, 합의, 참조
- 목록 조회 시 결재선 일괄 조회
- 스키마 변경 이력
