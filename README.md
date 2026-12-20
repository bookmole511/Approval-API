# 승인 워크플로우 API (Spring Boot + MyBatis)

Spring Boot와 MyBatis로 구현한 승인 워크플로우 API입니다.

## 기술 스택
- Java Temurin 21.0.13.1 LTS (`.toolchain/jdk`)
- Maven 3.10.3 (`.toolchain/maven`)
- Spring Boot 3.5.16
- MyBatis starter 3.0.5
- H2 Database (로컬 프로파일, 인메모리)
- MySQL/MariaDB (운영 프로파일)
- Lombok
- Jakarta Validation
- JWT

## 실행 방법

이 프로젝트는 `~/dev/springboot-mybatis-study/.toolchain`의 로컬 JDK와 Maven을 심볼릭 링크로 사용합니다. 전역 Java/Maven은 바꾸지 않습니다.

기본 프로파일은 `local`입니다. H2 인메모리 DB와 개발용 JWT 비밀을 사용합니다.

```bash
cd ~/dev/approval-workflow-api-springboot
export JAVA_HOME="$PWD/.toolchain/jdk"
export MAVEN_HOME="$PWD/.toolchain/maven"
export PATH="$JAVA_HOME/bin:$MAVEN_HOME/bin:$PATH"
mvn spring-boot:run
```

운영은 `prod` 프로파일과 환경 변수를 사용합니다. 스키마는 `src/main/resources/schema.sql`을 DB에 먼저 적용합니다.

```bash
export SPRING_PROFILES_ACTIVE=prod
export JWT_SECRET='32바이트 이상 비밀값'
export DB_URL='jdbc:mysql://localhost:3306/approval'
export DB_USERNAME='approval'
export DB_PASSWORD='비밀번호'
mvn spring-boot:run
```

로컬 사용자 `requester-001`, `kim`, `lee`, `outsider`의 비밀번호는 `password`입니다. 승인 API를 호출하려면 먼저 로그인합니다.

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"loginId":"requester-001","password":"password"}'
```

이후 요청에는 `Authorization: Bearer <accessToken>`을 붙입니다. 접근 토큰이 만료되면 `POST /api/v1/auth/refresh`로 다시 받고, 로그아웃은 `POST /api/v1/auth/logout`입니다.

API 시나리오와 자동 검증:

```bash
./scripts/verify-api.sh
```

시나리오 목록은 `docs/api-test-scenarios.md`에 있습니다. 설계는 `docs/DESIGN.md`, API 명세는 `docs/API.md`에 있습니다.

## 주요 엔드포인트
| Method | Endpoint | 설명 |
|--------|----------|------|
| POST | /api/v1/auth/login | 로그인 후 접근 토큰과 재발급 토큰 발급 |
| POST | /api/v1/auth/refresh | 접근 토큰 재발급 |
| POST | /api/v1/auth/logout | 재발급 토큰 폐기 |
| POST | /api/v1/approvals | 승인 요청 생성 |
| GET | /api/v1/approvals | 목록 조회 (페이지네이션, 필터) |
| GET | /api/v1/approvals/{id} | 상세 조회 |
| GET | /api/v1/approvals/{id}/history | 결재 이력 조회 |
| PATCH | /api/v1/approvals/{id}/status | 승인/반려 처리 |
| DELETE | /api/v1/approvals/{id} | 요청 취소 |

## 설계 포인트
- MyBatis Mapper XML 기반 쿼리
- @Transactional 적용
- 표준 ApiResponse 형식
- 입력값 Validation
- 다단계 승인 로직 기본 구현
- JWT로 현재 사용자 식별
