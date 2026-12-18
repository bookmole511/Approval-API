# 승인 워크플로우 API (Spring Boot + MyBatis)

실무에서 사용하는 수준의 승인 워크플로우 API 예시입니다.  
코보시스 등 Spring Boot + MyBatis 기반 포지션 지원용으로 구성하였습니다.

## 기술 스택
- Spring Boot 3.3
- MyBatis
- H2 Database (개발용, 실제는 MariaDB/MySQL로 교체 가능)
- Lombok
- Jakarta Validation
- JWT 의존성 포함 (실제 필터 구현 시 활용)

## 실행 방법
```bash
mvn spring-boot:run
```

## 주요 엔드포인트
| Method | Endpoint | 설명 |
|--------|----------|------|
| POST | /api/v1/approvals | 승인 요청 생성 |
| GET | /api/v1/approvals | 목록 조회 (페이지네이션, 필터) |
| GET | /api/v1/approvals/{id} | 상세 조회 |
| PATCH | /api/v1/approvals/{id}/status | 승인/반려 처리 |
| DELETE | /api/v1/approvals/{id} | 요청 취소 |

## 실무 포인트
- MyBatis Mapper XML 기반 쿼리
- @Transactional 적용
- 표준 ApiResponse 형식
- 입력값 Validation
- 다단계 승인 로직 기본 구현
